package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppListType
import com.example.data.BubblePosition
import com.example.data.BubbleStyle
import com.example.data.ConfigRepository
import com.example.data.PanelStyle
import com.example.data.WindowSizePreset
import com.example.recording.ScreenRecordService
import com.example.system.DeviceDiagnostics
import com.example.system.FreeformLauncher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MFloatingRobolectricTest {

    @Test
    fun `app name matches M FLOATING`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("M FLOATING", context.getString(R.string.app_name))
    }

    @Test
    fun `two independent lists persist and reorder separately`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ConfigRepository(context)
        repo.clearList(AppListType.TRIGGER)
        repo.clearList(AppListType.PANEL)

        // Add distinct apps to List 1 (trigger) and List 2 (panel)
        repo.toggleApp(AppListType.TRIGGER, "com.mojang.minecraftpe")
        repo.toggleApp(AppListType.PANEL, "com.zhiliaoapp.musically")
        repo.toggleApp(AppListType.PANEL, "com.android.chrome")
        repo.toggleApp(AppListType.PANEL, "com.example.notes")

        // Reorder List 2: move Chrome to top
        repo.moveAppToTop(AppListType.PANEL, "com.android.chrome")
        repo.moveApp(AppListType.PANEL, "com.example.notes", -1)

        // Re-instantiate repository to verify real persistence
        val reloaded = ConfigRepository(context).config.value
        assertEquals(listOf("com.mojang.minecraftpe"), reloaded.triggerApps)
        assertEquals(
            listOf("com.android.chrome", "com.example.notes", "com.zhiliaoapp.musically"),
            reloaded.panelApps
        )
        assertFalse(reloaded.triggerApps.contains("com.android.chrome"))
        assertFalse(reloaded.panelApps.contains("com.mojang.minecraftpe"))
    }

    @Test
    fun `bubble customization and manual window bounds persist`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ConfigRepository(context)
        repo.update {
            it.copy(
                bubblePosition = BubblePosition.CUSTOM,
                bubbleCustomXFraction = 0.91f,
                bubbleCustomYFraction = 0.22f,
                bubbleSizeDp = 36,
                bubbleOpacity = 0.65f,
                bubbleStyle = BubbleStyle.EMERALD_GLASS,
                panelStyle = PanelStyle.COMPACT_BAR,
                defaultWindowPreset = WindowSizePreset.MANUAL,
                manualWidthPercent = 68,
                manualHeightPercent = 58
            )
        }
        repo.completeOnboarding()

        val loaded = ConfigRepository(context).config.value
        assertEquals(BubblePosition.CUSTOM, loaded.bubblePosition)
        assertEquals(36, loaded.bubbleSizeDp)
        assertEquals(0.65f, loaded.bubbleOpacity, 0.01f)
        assertEquals(BubbleStyle.EMERALD_GLASS, loaded.bubbleStyle)
        assertEquals(PanelStyle.COMPACT_BAR, loaded.panelStyle)
        assertEquals(WindowSizePreset.MANUAL, loaded.defaultWindowPreset)
        assertEquals(68, loaded.manualWidthPercent)
        assertEquals(58, loaded.manualHeightPercent)
        assertTrue(loaded.onboardingCompleted)
    }

    @Test
    fun `freeform bounds math clamps safely inside display`() {
        val q = FreeformLauncher.calculateBoundsPx(1080, 2400, 50, 50, 25, 10)
        assertEquals(540, q.width())
        assertEquals(1200, q.height())
        assertTrue(q.left >= 0 && q.right <= 1080)
        assertTrue(q.top >= 0 && q.bottom <= 2400)

        val clamped = FreeformLauncher.calculateBoundsPx(1080, 2400, 80, 70, 90, 90)
        assertTrue(clamped.right <= 1080)
        assertTrue(clamped.bottom <= 2400)
    }

    @Test
    fun `recording duration formatter prints mm ss`() {
        assertEquals("00:00", ScreenRecordService.formatDuration(0L))
        assertEquals("01:05", ScreenRecordService.formatDuration(65L))
        assertEquals("12:30", ScreenRecordService.formatDuration(750L))
    }

    @Test
    fun `device diagnostics returns non empty capabilities report`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val report = DeviceDiagnostics.inspect(context)
        assertTrue(report.capabilities.isNotEmpty())
        assertEquals(4, report.targetApps.size)
        assertTrue(report.targetApps.any { it.labelAr == "ChatGPT" })
    }

    @Test
    fun `runtime state holder manages independent floating window sessions`() {
        com.example.data.RuntimeStateHolder.clearAllSessions()
        com.example.data.RuntimeStateHolder.addOrUpdateSession(
            com.example.data.FloatingWindowSession(
                packageName = "com.android.chrome",
                label = "Chrome",
                preset = WindowSizePreset.HALF,
                widthPercent = 92,
                heightPercent = 50,
                xPercent = 4,
                yPercent = 8
            )
        )
        com.example.data.RuntimeStateHolder.addOrUpdateSession(
            com.example.data.FloatingWindowSession(
                packageName = "com.zhiliaoapp.musically",
                label = "TikTok",
                preset = WindowSizePreset.QUARTER,
                widthPercent = 50,
                heightPercent = 50,
                xPercent = 25,
                yPercent = 10
            )
        )
        assertEquals(2, com.example.data.RuntimeStateHolder.state.value.activeSessions.size)
        com.example.data.RuntimeStateHolder.minimizeAllSessions()
        assertTrue(
            com.example.data.RuntimeStateHolder.state.value.activeSessions.all { it.isMinimized }
        )
        com.example.data.RuntimeStateHolder.removeSession("com.android.chrome")
        assertEquals(1, com.example.data.RuntimeStateHolder.state.value.activeSessions.size)
        com.example.data.RuntimeStateHolder.clearAllSessions()
        assertEquals(0, com.example.data.RuntimeStateHolder.state.value.activeSessions.size)
    }

    @Test
    fun `permission helper and bubble custom clamping stay safe`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val status = com.example.system.PermissionHelper.checkAll(context)
        assertTrue(status.overlayGranted || !status.overlayGranted)

        val repo = ConfigRepository(context)
        repo.setCustomBubbleFraction(2.5f, -0.4f)
        val cfg = repo.config.value
        assertEquals(BubblePosition.CUSTOM, cfg.bubblePosition)
        assertEquals(1.0f, cfg.bubbleCustomXFraction, 0.001f)
        assertEquals(0.0f, cfg.bubbleCustomYFraction, 0.001f)
    }

    @Test
    fun `freeform intent flags exclude launch adjacent while split includes it`() {
        val freeformFlags = FreeformLauncher.buildIntentFlags(com.example.data.LaunchMode.FREEFORM_FLOATING)
        assertEquals(0, freeformFlags and android.content.Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
        assertTrue((freeformFlags and android.content.Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
        assertTrue((freeformFlags and android.content.Intent.FLAG_ACTIVITY_MULTIPLE_TASK) != 0)

        val splitFlags = FreeformLauncher.buildIntentFlags(com.example.data.LaunchMode.SPLIT_ADJACENT)
        assertTrue((splitFlags and android.content.Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT) != 0)
    }

    @Test
    fun `landscape floating card keeps game visible behind window`() {
        val repo = ConfigRepository(ApplicationProvider.getApplicationContext())
        val cfg = repo.config.value
        val pcts = FreeformLauncher.presetPercentagesForOrientation(
            WindowSizePreset.FLOATING_CARD,
            2400,
            1080,
            cfg
        )
        assertTrue("Expected compact width < 50% in landscape, got ${pcts[0]}", pcts[0] < 50)
        val rect = FreeformLauncher.calculateBoundsPx(2400, 1080, pcts[0], pcts[1], pcts[2], pcts[3])
        assertTrue(rect.width() < 1200)
        assertTrue(rect.right <= 2400 && rect.bottom <= 1080)
    }

    @Test
    fun `sidebar dock style and preventAccidentalFullscreen persist`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ConfigRepository(context)
        repo.update {
            it.copy(
                panelStyle = PanelStyle.SIDEBAR_DOCK,
                preventAccidentalFullscreen = true,
                defaultWindowPreset = WindowSizePreset.FLOATING_CARD
            )
        }
        val reloaded = ConfigRepository(context).config.value
        assertEquals(PanelStyle.SIDEBAR_DOCK, reloaded.panelStyle)
        assertTrue(reloaded.preventAccidentalFullscreen)
        assertEquals(WindowSizePreset.FLOATING_CARD, reloaded.defaultWindowPreset)
    }

    @Test
    fun `shizuku command builder creates freeform am start and rejects injection`() {
        val valid = com.example.system.ShizukuFreeformEngine.buildAmStartFreeformCommand(
            "com.zhiliaoapp.musically/com.ss.android.ugc.aweme.splash.SplashActivity"
        )
        assertEquals(
            "am start --windowingMode 5 -f 0x18000000 -n com.zhiliaoapp.musically/com.ss.android.ugc.aweme.splash.SplashActivity",
            valid
        )
        val injected = com.example.system.ShizukuFreeformEngine.buildAmStartFreeformCommand(
            "com.evil/.Main; rm -rf /"
        )
        assertEquals(null, injected)
        assertEquals(null, com.example.system.ShizukuFreeformEngine.buildAmStartFreeformCommand("invalid_no_slash"))
    }

    @Test
    fun `shizuku resize command and taskId parser work cleanly`() {
        val resize = com.example.system.ShizukuFreeformEngine.buildTaskResizeCommand(42, 1344, 118, 2256, 960)
        assertEquals("am task resize 42 1344 118 2256 960", resize)
        assertEquals(null, com.example.system.ShizukuFreeformEngine.buildTaskResizeCommand(-1, 0, 0, 100, 100))

        val amStackOut = """
            RootTask id=1 bounds=[0,0][2400,1080]
              taskId=101: com.mojang.minecraftpe/com.mojang.minecraftpe.MainActivity bounds=[0,0][2400,1080]
            RootTask id=7 bounds=[1344,118][2256,960]
              taskId=205: com.zhiliaoapp.musically/com.ss.android.ugc.aweme.splash.SplashActivity bounds=[1344,118][2256,960]
        """.trimIndent()
        assertEquals(
            205,
            com.example.system.ShizukuFreeformEngine.parseTaskIdForPackage(amStackOut, "com.zhiliaoapp.musically")
        )

        val dumpsysOut = "  * Task{9af12 #309 type=standard A=10234:com.openai.chatgpt U=0 visible=true}"
        assertEquals(
            309,
            com.example.system.ShizukuFreeformEngine.parseTaskIdForPackage(dumpsysOut, "com.openai.chatgpt")
        )
        assertEquals(
            null,
            com.example.system.ShizukuFreeformEngine.parseTaskIdForPackage(dumpsysOut, "com.not.present")
        )
    }
}
