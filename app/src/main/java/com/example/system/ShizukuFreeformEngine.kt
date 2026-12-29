package com.example.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

enum class ShizukuStatus(val labelAr: String) {
    NOT_INSTALLED("غير مثبّت"),
    NOT_RUNNING("غير شغّال"),
    PERMISSION_REQUIRED("يحتاج إذن"),
    READY("جاهز للعمل فوق الألعاب")
}

data class ShizukuLaunchOutcome(
    val success: Boolean,
    val taskId: Int? = null,
    val resized: Boolean = false,
    val rawOutput: String = "",
    val messageAr: String = ""
)

/**
 * Real zero-root, no-PC Freeform window engine powered by Shizuku (shell UID 2000).
 * This is the exact official mechanism used on Xiaomi Redmi 13 / HyperOS 3 / Android 16
 * to launch real native apps (TikTok, ChatGPT, Chrome, etc.) in true movable/resizable
 * floating windows directly over Minecraft without exiting or reloading the game.
 */
object ShizukuFreeformEngine {

    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val SHIZUKU_PLAY_URL = "https://play.google.com/store/apps/details?id=$SHIZUKU_PACKAGE"
    const val SHIZUKU_RELEASES_URL = "https://github.com/RikkaApps/Shizuku/releases/latest"
    private const val REQUEST_CODE_SHIZUKU = 4107

    private val SAFE_COMPONENT_REGEX = Regex("^[a-zA-Z0-9_./\\$]+$")
    private val SAFE_PACKAGE_REGEX = Regex("^[a-zA-Z0-9_.]+$")

    private var appContext: Context? = null
    private var listenersRegistered = false

    private val _status = MutableStateFlow(ShizukuStatus.NOT_INSTALLED)
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        refreshStatus()
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, _ ->
            if (requestCode == REQUEST_CODE_SHIZUKU) {
                refreshStatus()
            }
        }

    fun init(context: Context) {
        appContext = context.applicationContext
        if (!listenersRegistered) {
            runCatching {
                Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
                Shizuku.addBinderDeadListener(binderDeadListener)
                Shizuku.addRequestPermissionResultListener(permissionResultListener)
                listenersRegistered = true
            }
        }
        refreshStatus()
    }

    fun isShizukuInstalled(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
        true
    }.getOrDefault(false)

    fun isReady(): Boolean = _status.value == ShizukuStatus.READY

    fun refreshStatus(context: Context? = appContext): ShizukuStatus {
        val ctx = context ?: appContext
        val newStatus = if (ctx == null) {
            ShizukuStatus.NOT_INSTALLED
        } else if (!isShizukuInstalled(ctx)) {
            ShizukuStatus.NOT_INSTALLED
        } else {
            val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
            if (!alive) {
                ShizukuStatus.NOT_RUNNING
            } else {
                val preV11 = runCatching { Shizuku.isPreV11() }.getOrDefault(true)
                val granted = if (preV11) {
                    false
                } else {
                    runCatching {
                        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
                    }.getOrDefault(false)
                }
                if (granted) ShizukuStatus.READY else ShizukuStatus.PERMISSION_REQUIRED
            }
        }
        _status.value = newStatus
        return newStatus
    }

    fun requestPermission(): Boolean {
        refreshStatus()
        if (_status.value == ShizukuStatus.READY) return true
        if (_status.value != ShizukuStatus.PERMISSION_REQUIRED) return false
        return runCatching {
            Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
            true
        }.getOrDefault(false)
    }

    fun openShizukuOrDownload(context: Context) {
        val launch = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val opened = runCatching {
                context.startActivity(launch)
                true
            }.getOrDefault(false)
            if (opened) return
        }
        val storeIntent = Intent(Intent.ACTION_VIEW, Uri.parse(SHIZUKU_PLAY_URL)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openedStore = runCatching {
            context.startActivity(storeIntent)
            true
        }.getOrDefault(false)
        if (!openedStore) {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(SHIZUKU_RELEASES_URL)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        }
    }

    /**
     * Pure command builder (validated against shell injection) for unit tests and runtime.
     * 0x18000000 = FLAG_ACTIVITY_NEW_TASK (0x10000000) | FLAG_ACTIVITY_MULTIPLE_TASK (0x08000000).
     */
    fun buildAmStartFreeformCommand(componentFlatName: String): String? {
        val trimmed = componentFlatName.trim()
        if (!SAFE_COMPONENT_REGEX.matches(trimmed) || !trimmed.contains('/')) return null
        return "am start --windowingMode 5 -f 0x18000000 -n $trimmed"
    }

    /**
     * Pure command builder to resize an existing freeform task window to exact screen bounds.
     */
    fun buildTaskResizeCommand(taskId: Int, left: Int, top: Int, right: Int, bottom: Int): String? {
        if (taskId <= 0 || right <= left || bottom <= top) return null
        return "am task resize $taskId $left $top $right $bottom"
    }

    /**
     * Pure parser that extracts the most relevant taskId for a given package from `am stack list`
     * or `dumpsys activity activities` output.
     */
    fun parseTaskIdForPackage(output: String, packageName: String): Int? {
        if (output.isBlank() || !SAFE_PACKAGE_REGEX.matches(packageName)) return null
        val escapedPkg = Regex.escape(packageName)

        // Format 1: "taskId=1234: com.zhiliaoapp.musically/..."
        val amStackRegex = Regex("""taskId=(\d+)\s*:\s*$escapedPkg/""")
        val stackMatches = amStackRegex.findAll(output).mapNotNull { it.groupValues[1].toIntOrNull() }.toList()
        if (stackMatches.isNotEmpty()) return stackMatches.last()

        // Format 2: "Task{... #1234 ... A=...:com.zhiliaoapp.musically ...}"
        val lineTaskRegex = Regex("""#(\d+)\b.*$escapedPkg""")
        val lineMatches = output.lineSequence()
            .mapNotNull { line -> lineTaskRegex.find(line)?.groupValues?.getOrNull(1)?.toIntOrNull() }
            .toList()
        if (lineMatches.isNotEmpty()) return lineMatches.last()

        return null
    }

    /**
     * Executes a shell command through Shizuku.newProcess() (shell UID 2000).
     */
    fun executeShell(command: String, timeoutMs: Long = 4500L): Pair<Int, String> {
        if (refreshStatus() != ShizukuStatus.READY) {
            return -1 to "Shizuku غير جاهز أو لم يُمنح الإذن"
        }
        return runCatching {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            method.isAccessible = true
            val proc = method.invoke(null, arrayOf("sh", "-c", command), null, null) as? Process
                ?: return@runCatching -1 to "تعذر إنشاء عملية Shizuku"

            val output = StringBuilder()
            val readerThread = Thread {
                runCatching {
                    BufferedReader(InputStreamReader(proc.inputStream)).use { br ->
                        var line: String?
                        while (br.readLine().also { line = it } != null) {
                            output.append(line).append('\n')
                        }
                    }
                }
            }
            val errBuf = StringBuilder()
            val errThread = Thread {
                runCatching {
                    BufferedReader(InputStreamReader(proc.errorStream)).use { br ->
                        var line: String?
                        while (br.readLine().also { line = it } != null) {
                            errBuf.append(line).append('\n')
                        }
                    }
                }
            }
            readerThread.start()
            errThread.start()

            val finished = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                proc.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            } else {
                proc.waitFor()
                true
            }
            if (!finished) {
                proc.destroy()
                return@runCatching -2 to "انتهت مهلة تنفيذ أمر Shizuku"
            }
            readerThread.join(500)
            errThread.join(500)
            val exitCode = proc.exitValue()
            val combined = buildString {
                if (output.isNotBlank()) append(output.toString().trim())
                if (errBuf.isNotBlank()) {
                    if (isNotEmpty()) append('\n')
                    append(errBuf.toString().trim())
                }
            }
            exitCode to combined
        }.getOrElse { ex ->
            -1 to (ex.localizedMessage ?: "خطأ في Shizuku")
        }
    }

    /**
     * Enables Android/HyperOS global Freeform & resizable flags automatically without a PC.
     */
    suspend fun enableFreeformSystemFlags(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (refreshStatus() != ShizukuStatus.READY) {
            return@withContext false to "شغّل Shizuku وامنحه الإذن أولًا."
        }
        val cmd =
            "settings put global enable_freeform_support 1 && " +
                "settings put global force_resizable_activities 1 && " +
                "settings put secure force_resizable_activities 1"
        val (code, out) = executeShell(cmd)
        if (code == 0) {
            true to "تم تفعيل إعدادات النوافذ الحرة في النظام بنجاح ✓ يُفضّل إعادة تشغيل الهاتف مرة واحدة لو لم تصغُر النوافذ فورًا."
        } else {
            false to "تعذر تعديل إعدادات النظام: $out"
        }
    }

    /**
     * Launches a real installed app inside a true Freeform floating window above Minecraft.
     */
    suspend fun launchInFreeform(
        context: Context,
        packageName: String,
        label: String,
        bounds: Rect
    ): ShizukuLaunchOutcome = withContext(Dispatchers.IO) {
        if (!SAFE_PACKAGE_REGEX.matches(packageName)) {
            return@withContext ShizukuLaunchOutcome(
                success = false,
                messageAr = "اسم حزمة غير صالح: $packageName"
            )
        }
        if (refreshStatus(context) != ShizukuStatus.READY) {
            return@withContext ShizukuLaunchOutcome(
                success = false,
                messageAr = "Shizuku غير جاهز حاليًا."
            )
        }

        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return@withContext ShizukuLaunchOutcome(
                success = false,
                messageAr = "تعذر العثور على شاشة تشغيل $label"
            )
        val component = launchIntent.component?.flattenToShortString()
            ?: return@withContext ShizukuLaunchOutcome(
                success = false,
                messageAr = "تعذر تحديد مكون التشغيل للتطبيق $label"
            )

        // Ensure freeform compatibility flag for stubborn apps (best-effort; ignore exit error on older ROMs)
        executeShell("settings put global enable_freeform_support 1")

        val startCmd = buildAmStartFreeformCommand(component)
            ?: return@withContext ShizukuLaunchOutcome(
                success = false,
                messageAr = "تعذر تجهيز أمر التشغيل للتطبيق $label"
            )

        val (exitCode, output) = executeShell(startCmd)
        val failed = exitCode != 0 || output.contains("Error:", ignoreCase = true) ||
            output.contains("Exception", ignoreCase = true)
        if (failed) {
            return@withContext ShizukuLaunchOutcome(
                success = false,
                rawOutput = output,
                messageAr = "لم يقبل النظام فتح $label كنافذة حرة: $output"
            )
        }

        // Give HyperOS WindowManager a brief moment to register the new task, then apply exact bounds
        delay(380L)
        var taskId: Int? = null
        var resized = false
        val (_, stackOut) = executeShell("am stack list")
        taskId = parseTaskIdForPackage(stackOut, packageName)
        if (taskId == null) {
            val (_, recentsOut) = executeShell("dumpsys activity activities | grep -E 'Task\\{|taskId='")
            taskId = parseTaskIdForPackage(recentsOut, packageName)
        }
        if (taskId != null) {
            val resizeCmd = buildTaskResizeCommand(taskId, bounds.left, bounds.top, bounds.right, bounds.bottom)
            if (resizeCmd != null) {
                val (rCode, _) = executeShell(resizeCmd)
                if (rCode == 0) {
                    resized = true
                } else {
                    val (rCode2, _) = executeShell(
                        "cmd activity task resize $taskId ${bounds.left} ${bounds.top} ${bounds.right} ${bounds.bottom}"
                    )
                    resized = rCode2 == 0
                }
            }
        }

        ShizukuLaunchOutcome(
            success = true,
            taskId = taskId,
            resized = resized,
            rawOutput = output,
            messageAr = if (resized) {
                "تم فتح $label كنافذة عائمة حرة فوق اللعبة ✓"
            } else {
                "تم فتح $label بوضع النافذة الحرة عبر Shizuku ✓"
            }
        )
    }

    suspend fun closeTask(taskId: Int): Boolean = withContext(Dispatchers.IO) {
        if (taskId <= 0 || refreshStatus() != ShizukuStatus.READY) return@withContext false
        val (code, _) = executeShell("am task remove $taskId")
        code == 0
    }

    suspend fun resizeTask(taskId: Int, bounds: Rect): Boolean = withContext(Dispatchers.IO) {
        if (refreshStatus() != ShizukuStatus.READY) return@withContext false
        val cmd = buildTaskResizeCommand(taskId, bounds.left, bounds.top, bounds.right, bounds.bottom)
            ?: return@withContext false
        val (code, _) = executeShell(cmd)
        code == 0
    }
}
