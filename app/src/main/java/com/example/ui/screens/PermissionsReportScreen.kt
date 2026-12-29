package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.WindowSizePreset
import com.example.system.CapabilityLevel
import com.example.system.DeviceReport
import com.example.system.FreeformLauncher
import com.example.system.PermissionHelper
import com.example.system.PermissionStatus
import com.example.ui.components.LuxuryCard
import com.example.ui.components.LuxuryGoldCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CardStroke
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RecordingRed
import com.example.ui.theme.RecordingRedContainer
import com.example.ui.theme.WarmIvory
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PermissionsReportScreen(
    permissions: PermissionStatus,
    deviceReport: DeviceReport,
    splitHelperReady: Boolean,
    onOpenSplitHelperSettings: () -> Unit,
    onRequestNotificationRuntime: () -> Unit,
    onRefreshStatus: () -> Unit,
    onTestLaunchApp: (packageName: String, label: String, preset: WindowSizePreset) -> Unit
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "الصلاحيات المطلوبة حسب الحاجة",
                subtitle = "لا نطلب Accessibility أو صلاحيات نظام خطيرة أو إجبارية غير ضرورية",
                trailing = {
                    IconButton(
                        onClick = onRefreshStatus,
                        modifier = Modifier.testTag("refresh_permissions_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "تحديث الحالة",
                            tint = BrightGold
                        )
                    }
                }
            )
        }

        // Standalone Offline Split-Screen Helper Card (ZERO Shizuku, ZERO Wi-Fi, ZERO PC!)
        item {
            LuxuryGoldCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "مساعد تقسيم الشاشة المدمج (بدون نت أو برامج خارجية)",
                        style = MaterialTheme.typography.titleSmall,
                        color = BrightGold,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill(
                        text = if (splitHelperReady) "مفعّل وجاهز ✓" else "يحتاج تفعيل",
                        accentColor = if (splitHelperReady) EmeraldBright else WarningAmber,
                        containerColor = if (splitHelperReady) EmeraldContainer else WarningAmberContainer
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (splitHelperReady) {
                        "جاهز 100% ويعمل بالبيانات أو الواي فاي أو بدون إنترنت! افتح ماين كرافت واضغط على تيك توك أو ChatGPT من الشريط العائم ليفتح التطبيقان معًا في شاشة واحدة."
                    } else {
                        "لا تحتاج لتنزيل أي تطبيق إضافي أو واي فاي:\n" +
                            "1) اضغط «فتح إمكانية الوصول» بالأسفل وفعّل «M FLOATING - مساعد تقسيم الشاشة» (لا يقرأ أي محتوى من شاشتك).\n" +
                            "2) لو ظهر لك «إعداد مقيّد / Restricted setting»: اضغط «معلومات التطبيق» ← الثلاث نقاط أعلى الشاشة ← السماح بالإعدادات المقيّدة ← ثم ارجع وفعّله.\n" +
                            "3) اختياري مهم لماين كرافت: افتح خيارات المطور وفعّل «فرض قابلية تغيير حجم الأنشطة»."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmIvory.copy(alpha = 0.9f)
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onOpenSplitHelperSettings,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_split_helper_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (splitHelperReady) EmeraldAccent else ChampagneGold,
                            contentColor = ObsidianBlack
                        )
                    ) {
                        Text(
                            text = if (splitHelperReady) "إدارة مساعد التقسيم" else "فتح إمكانية الوصول",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            PermissionHelper.openSafe(context, PermissionHelper.appDetailsIntent(context))
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_app_details_restricted_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BrightGold)
                    ) {
                        Text("معلومات التطبيق (للإعدادات المقيّدة)", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = {
                            PermissionHelper.openSafe(context, PermissionHelper.developerOptionsIntent())
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("split_dev_options_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = EmeraldBright)
                    ) {
                        Text("خيارات المطور", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Overlay Permission (Core)
        item {
            PermissionRowCard(
                title = "الظهور فوق التطبيقات الأخرى (SYSTEM_ALERT_WINDOW)",
                description = "مطلوبة لإظهار زر M FLOATING الصغير واللوحة العائمة فوق Minecraft والتطبيقات المختارة.",
                granted = permissions.overlayGranted,
                isOptional = false,
                icon = Icons.Rounded.Layers,
                actionLabel = if (permissions.overlayGranted) "فتح الإعدادات" else "تفعيل الآن",
                testTag = "perm_overlay_button",
                onAction = {
                    PermissionHelper.openSafe(context, PermissionHelper.overlaySettingsIntent(context))
                }
            )
        }

        // Notifications Permission (Android 13+)
        item {
            PermissionRowCard(
                title = "الإشعارات (POST_NOTIFICATIONS)",
                description = "لعرض إشعار الخدمة الأمامية وإيقاف التسجيل أو إظهار اللوحة بسهولة على Android 16.",
                granted = permissions.notificationsGranted,
                isOptional = false,
                icon = Icons.Rounded.Notifications,
                actionLabel = if (permissions.notificationsGranted) "إعدادات" else "منح الإذن",
                testTag = "perm_notifications_button",
                onAction = {
                    if (permissions.notificationsGranted) {
                        PermissionHelper.openSafe(context, PermissionHelper.notificationSettingsIntent(context))
                    } else {
                        onRequestNotificationRuntime()
                    }
                }
            )
        }

        // Usage Access (Optional but needed for per-app trigger filtering)
        item {
            PermissionRowCard(
                title = "الوصول لبيانات الاستخدام (Usage Access)",
                description = "اختياري لكنه مهم حتى يظهر الزر فقط داخل تطبيقات قائمة الظهور (مثل Minecraft) ويختفي في غيرها.",
                granted = permissions.usageStatsGranted,
                isOptional = true,
                icon = Icons.Rounded.Visibility,
                actionLabel = if (permissions.usageStatsGranted) "مراجعة" else "تفعيل",
                testTag = "perm_usage_button",
                onAction = {
                    PermissionHelper.openSafe(context, PermissionHelper.usageAccessSettingsIntent())
                }
            )
        }

        // Device Admin (Optional for safe Screen Lock only)
        item {
            PermissionRowCard(
                title = "قفل الشاشة الآمن (Device Administrator)",
                description = "اختياري بالكامل؛ يطلب صلاحية force-lock فقط لتنفيذ اختصار قفل الشاشة عند ضغطك عليه.",
                granted = permissions.deviceAdminActive,
                isOptional = true,
                icon = Icons.Rounded.Lock,
                actionLabel = if (permissions.deviceAdminActive) "مفعّل" else "موافقة وتفعيل",
                testTag = "perm_device_admin_button",
                onAction = {
                    PermissionHelper.openSafe(context, PermissionHelper.deviceAdminRequestIntent(context))
                }
            )
        }

        // Battery Optimization (HyperOS 3 stability)
        item {
            PermissionRowCard(
                title = "ثبات الخدمة أثناء الألعاب (موفّر البطارية)",
                description = "على Xiaomi Redmi 13 / HyperOS 3 يُنصح باستثناء التطبيق من إيقاف الخلفية لتجنب إغلاق الزر أثناء اللعب.",
                granted = permissions.batteryOptimizationIgnored,
                isOptional = true,
                icon = Icons.Rounded.BatteryChargingFull,
                actionLabel = "إعدادات البطارية",
                testTag = "perm_battery_button",
                onAction = {
                    PermissionHelper.openSafe(context, PermissionHelper.batteryOptimizationIntent(context))
                }
            )
        }

        // MediaProjection note
        item {
            LuxuryCard(
                borderColor = EmeraldAccent.copy(alpha = 0.3f),
                contentPadding = 14.dp
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VideoCall,
                        contentDescription = null,
                        tint = EmeraldBright,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "تسجيل الشاشة عبر MediaProjection الرسمية",
                            style = MaterialTheme.typography.titleSmall,
                            color = WarmIvory
                        )
                        Text(
                            text = "يُطلب إذن التسجيل مباشرة من النظام في كل مرة تضغط فيها على «تسجيل»، وتُحفظ المقاطع داخل Movies/M_FLOATING بدون طلب صلاحيات تخزين واسعة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Device Diagnostics & Real HyperOS 3 / Android 16 Report
        item {
            Spacer(modifier = Modifier.height(6.dp))
            SectionHeader(
                title = "تقرير التوافق والقيود الفعلي للجهاز",
                subtitle = "فحص مباشر من Android SDK دون ادّعاء ميزات غير مدعومة"
            )
        }

        item {
            LuxuryGoldCard {
                Text(
                    text = "${deviceReport.manufacturer.uppercase()} ${deviceReport.model}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = BrightGold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Android ${deviceReport.androidVersion} (API ${deviceReport.sdkInt}) • ${deviceReport.buildDisplay}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill(
                        text = if (deviceReport.hasFreeformFeature) "ميزة Freeform متاحة" else "Freeform غير معلنة",
                        accentColor = if (deviceReport.hasFreeformFeature) EmeraldBright else WarningAmber,
                        containerColor = if (deviceReport.hasFreeformFeature) EmeraldContainer else WarningAmberContainer
                    )
                    StatusPill(
                        text = if (deviceReport.freeformDevOptionEnabled) "خيار المطور: مفعّل" else "خيار المطور: متوقف",
                        accentColor = if (deviceReport.freeformDevOptionEnabled) EmeraldBright else WarningAmber,
                        containerColor = if (deviceReport.freeformDevOptionEnabled) EmeraldContainer else WarningAmberContainer
                    )
                    StatusPill(
                        text = if (deviceReport.hasPipFeature) "PiP مدعوم" else "PiP غير متاح",
                        accentColor = BrightGold,
                        containerColor = GoldContainer
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            PermissionHelper.openSafe(context, PermissionHelper.developerOptionsIntent())
                        },
                        modifier = Modifier.testTag("open_developer_options_button"),
                        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BrightGold),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeveloperMode,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("خيارات المطور (النوافذ الحرة)")
                    }
                    OutlinedButton(
                        onClick = {
                            FreeformLauncher.openHyperOsFloatingSettings(context)
                        },
                        modifier = Modifier.testTag("open_hyperos_sidebar_button"),
                        border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = EmeraldBright),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("شريط HyperOS / Game Turbo")
                    }
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(
                                ClipData.newPlainText(
                                    "ADB Freeform",
                                    FreeformLauncher.ADB_FREEFORM_COMMAND
                                )
                            )
                            Toast.makeText(
                                context,
                                "تم نسخ أمر ADB لتفعيل النوافذ الحرة",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        modifier = Modifier.testTag("copy_adb_freeform_button"),
                        border = BorderStroke(1.dp, CardStroke),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = WarmIvory),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("نسخ أمر ADB لتفعيل Freeform")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "لتفعيل النوافذ الحرة الحقيقية على Redmi 13: افتح خيارات المطور وفعّل «تمكين النوافذ الحرة» + «فرض قابلية تغيير حجم الأنشطة» ثم أعد تشغيل الهاتف، أو استخدم شريط Game Turbo / النوافذ العائمة الرسمي في HyperOS 3.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Honest Capability Matrix
        items(deviceReport.capabilities, key = { it.id }) { cap ->
            val (accent, container) = when (cap.level) {
                CapabilityLevel.SUPPORTED -> EmeraldBright to EmeraldContainer
                CapabilityLevel.CONDITIONAL -> WarningAmber to WarningAmberContainer
                CapabilityLevel.RESTRICTED -> RecordingRed to RecordingRedContainer
            }
            LuxuryCard(
                borderColor = accent.copy(alpha = 0.35f),
                contentPadding = 14.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = cap.titleAr,
                        style = MaterialTheme.typography.titleSmall,
                        color = WarmIvory,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill(text = cap.level.labelAr, accentColor = accent, containerColor = container)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = cap.detailAr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Target Apps Live Native Test (Minecraft, TikTok, Chrome)
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionHeader(
                title = "اختبار التطبيقات الأصلية على جهازك",
                subtitle = "اختبر التشغيل الحقيقي مع مقاسات ربع / نصف / ¾ / كامل"
            )
        }

        items(deviceReport.targetApps, key = { it.labelAr }) { target ->
            LuxuryCard(contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(target.labelAr, style = MaterialTheme.typography.titleSmall, color = WarmIvory)
                        Text(
                            text = if (target.isInstalled) {
                                "${target.installedPackage} • API ${target.targetSdk}"
                            } else {
                                "غير مثبّت على هذا الجهاز حاليًا"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        text = if (target.isInstalled) "مثبّت" else "غير موجود",
                        accentColor = if (target.isInstalled) EmeraldBright else WarningAmber,
                        containerColor = if (target.isInstalled) EmeraldContainer else WarningAmberContainer
                    )
                }

                if (target.isInstalled && target.installedPackage != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            WindowSizePreset.QUARTER,
                            WindowSizePreset.HALF,
                            WindowSizePreset.THREE_QUARTERS,
                            WindowSizePreset.FULL
                        ).forEach { preset ->
                            OutlinedButton(
                                onClick = {
                                    onTestLaunchApp(target.installedPackage, target.labelAr, preset)
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.45f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = ElevatedCard,
                                    contentColor = BrightGold
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("test_${target.labelAr}_${preset.name}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(preset.labelAr, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRowCard(
    title: String,
    description: String,
    granted: Boolean,
    isOptional: Boolean,
    icon: ImageVector,
    actionLabel: String,
    testTag: String,
    onAction: () -> Unit
) {
    LuxuryCard(
        borderColor = if (granted) EmeraldAccent.copy(alpha = 0.45f) else CardStroke,
        contentPadding = 14.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
                contentDescription = null,
                tint = if (granted) EmeraldBright else ChampagneGold,
                modifier = Modifier.size(26.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = WarmIvory
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatusPill(
                        text = when {
                            granted -> "مفعّل"
                            isOptional -> "اختياري"
                            else -> "مطلوب"
                        },
                        accentColor = when {
                            granted -> EmeraldBright
                            isOptional -> BrightGold
                            else -> WarningAmber
                        },
                        containerColor = when {
                            granted -> EmeraldContainer
                            isOptional -> GoldContainer
                            else -> WarningAmberContainer
                        }
                    )
                    Button(
                        onClick = onAction,
                        modifier = Modifier.testTag(testTag),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (granted) ElevatedCard else ChampagneGold,
                            contentColor = if (granted) WarmIvory else ObsidianBlack
                        )
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
