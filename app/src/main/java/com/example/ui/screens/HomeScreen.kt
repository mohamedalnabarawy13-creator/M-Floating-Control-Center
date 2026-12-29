package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Minimize
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppListType
import com.example.data.InstalledAppInfo
import com.example.data.MFloatingConfig
import com.example.data.RuntimeState
import com.example.recording.ScreenRecordService
import com.example.system.DeviceReport
import com.example.system.PermissionStatus
import com.example.system.ShizukuStatus
import com.example.ui.components.AppIconImage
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

@Composable
fun HomeScreen(
    config: MFloatingConfig,
    runtime: RuntimeState,
    permissions: PermissionStatus,
    deviceReport: DeviceReport,
    shizukuStatus: ShizukuStatus,
    installedApps: List<InstalledAppInfo>,
    onToggleService: () -> Unit,
    onOpenPanel: () -> Unit,
    onShizukuAction: () -> Unit,
    onToggleRecording: () -> Unit,
    onLockScreen: () -> Unit,
    onOpenList: (AppListType) -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenOnboarding: () -> Unit,
    onLaunchApp: (String, String) -> Unit,
    onRemoveSession: (String) -> Unit,
    onMinimizeAllSessions: () -> Unit,
    onClearAllSessions: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Luxury Hero Control Card
        item {
            LuxuryGoldCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "M FLOATING",
                            style = MaterialTheme.typography.displaySmall,
                            color = BrightGold
                        )
                        Text(
                            text = "نظام النوافذ العائمة ومركز التحكم",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        text = if (runtime.isOverlayServiceRunning) "نشط الآن" else "متوقف",
                        accentColor = if (runtime.isOverlayServiceRunning) EmeraldBright else WarningAmber,
                        containerColor = if (runtime.isOverlayServiceRunning) EmeraldContainer else WarningAmberContainer
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        text = "Android ${deviceReport.androidVersion}",
                        accentColor = BrightGold,
                        containerColor = GoldContainer
                    )
                    StatusPill(
                        text = if (shizukuStatus == ShizukuStatus.READY) "النوافذ الحرة: جاهزة ✓" else "Shizuku: ${shizukuStatus.labelAr}",
                        accentColor = if (shizukuStatus == ShizukuStatus.READY) EmeraldBright else WarningAmber,
                        containerColor = if (shizukuStatus == ShizukuStatus.READY) EmeraldContainer else WarningAmberContainer
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onToggleService,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("toggle_overlay_service_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (runtime.isOverlayServiceRunning) RecordingRed else ChampagneGold,
                            contentColor = if (runtime.isOverlayServiceRunning) WarmIvory else ObsidianBlack
                        )
                    ) {
                        Icon(
                            imageVector = if (runtime.isOverlayServiceRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (runtime.isOverlayServiceRunning) "إيقاف الزر" else "تشغيل الزر",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenPanel,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_floating_panel_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = EmeraldBright)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "فتح اللوحة",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        // Permission alert banner if core overlay permission missing
        if (!permissions.overlayGranted) {
            item {
                LuxuryCard(
                    borderColor = WarningAmber.copy(alpha = 0.6f),
                    containerColor = WarningAmberContainer
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = WarningAmber,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "مطلوب تفعيل صلاحية الظهور فوق التطبيقات",
                                style = MaterialTheme.typography.titleSmall,
                                color = WarmIvory
                            )
                            Text(
                                text = "لتشغيل الزر العائم فوق Minecraft والتطبيقات المحددة.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onOpenPermissions,
                            modifier = Modifier.testTag("go_permissions_banner_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WarningAmber,
                                contentColor = ObsidianBlack
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("إعداد", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Shizuku readiness banner (the key fix for opening TikTok/ChatGPT over Minecraft on Redmi 13!)
        if (shizukuStatus != ShizukuStatus.READY) {
            item {
                LuxuryCard(
                    borderColor = ChampagneGold.copy(alpha = 0.55f),
                    containerColor = GoldContainer
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = BrightGold,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "عشان تيك توك و ChatGPT يفتحوا فوق ماين كرافت",
                                style = MaterialTheme.typography.titleSmall,
                                color = WarmIvory
                            )
                            Text(
                                text = when (shizukuStatus) {
                                    ShizukuStatus.PERMISSION_REQUIRED -> "اضغط موافقة على إذن Shizuku ليشتغل الوضع العائم فورًا."
                                    ShizukuStatus.NOT_RUNNING -> "افتح تطبيق Shizuku وشغّله عبر التصحيح اللاسلكي (بدون كمبيوتر)."
                                    else -> "ثبّت Shizuku عشان ما تخرجش من ماين كرافت عند فتح أي تطبيق."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = WarmIvory.copy(alpha = 0.85f)
                            )
                        }
                        Button(
                            onClick = onShizukuAction,
                            modifier = Modifier.testTag("home_shizuku_banner_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChampagneGold,
                                contentColor = ObsidianBlack
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = when (shizukuStatus) {
                                    ShizukuStatus.PERMISSION_REQUIRED -> "إذن"
                                    ShizukuStatus.NOT_RUNNING -> "تشغيل"
                                    else -> "تثبيت"
                                },
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        // Quick Tools Grid (Recording / Lock / Setup Guide / Permissions)
        item {
            SectionHeader(
                title = "أدوات التحكم السريعة",
                subtitle = if (runtime.isRecording) {
                    "جاري التسجيل الآن • ${ScreenRecordService.formatDuration(runtime.recordingDurationSeconds)}"
                } else {
                    runtime.recordingStatusMessage
                }
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickToolCard(
                    title = if (runtime.isRecording) "إيقاف التسجيل" else "تسجيل الشاشة",
                    subtitle = if (runtime.isRecording) {
                        ScreenRecordService.formatDuration(runtime.recordingDurationSeconds)
                    } else {
                        "MediaProjection"
                    },
                    icon = if (runtime.isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                    accent = if (runtime.isRecording) RecordingRed else EmeraldAccent,
                    container = if (runtime.isRecording) RecordingRedContainer else ElevatedCard,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_record_card"),
                    onClick = onToggleRecording
                )

                QuickToolCard(
                    title = "قفل الشاشة",
                    subtitle = if (permissions.deviceAdminActive) "جاهز وآمن" else "يتطلب تفعيل",
                    icon = Icons.Rounded.Lock,
                    accent = ChampagneGold,
                    container = ElevatedCard,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_lock_card"),
                    onClick = onLockScreen
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickToolCard(
                    title = "معالج الإعداد",
                    subtitle = "إعداد القوائم والصلاحيات",
                    icon = Icons.Rounded.Tune,
                    accent = BrightGold,
                    container = ElevatedCard,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_onboarding_card"),
                    onClick = onOpenOnboarding
                )

                QuickToolCard(
                    title = "تقرير Redmi 13",
                    subtitle = if (deviceReport.freeformDevOptionEnabled) "النوافذ الحرة مفعّلة" else "فحص القيود والتوافق",
                    icon = Icons.Rounded.VerifiedUser,
                    accent = EmeraldBright,
                    container = ElevatedCard,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_diagnostics_card"),
                    onClick = onOpenPermissions
                )
            }
        }

        // Two Independent Lists Summary
        item {
            SectionHeader(
                title = "القائمتان المستقلتان",
                subtitle = "كل قائمة محفوظة تلقائيًا وتُدار بشكل مستقل تمامًا"
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ListSummaryCard(
                    listType = AppListType.TRIGGER,
                    count = config.triggerApps.size,
                    accent = ChampagneGold,
                    icon = Icons.Rounded.TouchApp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("summary_trigger_list_card"),
                    onClick = { onOpenList(AppListType.TRIGGER) }
                )
                ListSummaryCard(
                    listType = AppListType.PANEL,
                    count = config.panelApps.size,
                    accent = EmeraldAccent,
                    icon = Icons.Rounded.Apps,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("summary_panel_list_card"),
                    onClick = { onOpenList(AppListType.PANEL) }
                )
            }
        }

        // Quick Native App Launcher Strip from List 2 (Panel Apps)
        item {
            val panelAppInfos = config.panelApps.mapNotNull { pkg ->
                installedApps.firstOrNull { it.packageName == pkg }
            }
            if (panelAppInfos.isNotEmpty()) {
                SectionHeader(
                    title = "تشغيل سريع من تطبيقات اللوحة",
                    subtitle = "مقاس الإطلاق الحالي: ${config.defaultWindowPreset.labelAr}"
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(panelAppInfos, key = { it.packageName }) { app ->
                        Surface(
                            modifier = Modifier
                                .width(84.dp)
                                .clickable { onLaunchApp(app.packageName, app.label) }
                                .testTag("quick_launch_${app.packageName}"),
                            shape = RoundedCornerShape(16.dp),
                            color = ElevatedCard,
                            border = BorderStroke(1.dp, CardStroke)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                AppIconImage(
                                    drawable = app.icon,
                                    contentDescription = app.label,
                                    size = 42.dp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmIvory,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Active / Recent Launched Sessions
        if (runtime.activeSessions.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "النوافذ المشغّلة مؤخرًا (${runtime.activeSessions.size})",
                    subtitle = "إدارة سريعة لتصغير أو إغلاق قائمة النوافذ",
                    trailing = {
                        Row {
                            IconButton(onClick = onMinimizeAllSessions) {
                                Icon(
                                    imageVector = Icons.Rounded.Minimize,
                                    contentDescription = "تصغير الكل",
                                    tint = BrightGold
                                )
                            }
                            IconButton(onClick = onClearAllSessions) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "إغلاق الكل",
                                    tint = RecordingRed
                                )
                            }
                        }
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    runtime.activeSessions.forEach { session ->
                        LuxuryCard(contentPadding = 12.dp) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = session.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = WarmIvory
                                    )
                                    Text(
                                        text = "${session.preset.labelAr} (${session.widthPercent}% × ${session.heightPercent}%)" +
                                            if (session.isMinimized) " • مصغّرة" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onLaunchApp(session.packageName, session.label) }
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = "إعادة الفتح",
                                        tint = EmeraldBright
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveSession(session.packageName) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "إزالة",
                                        tint = RecordingRed
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Last launch note if any
        if (!runtime.lastLaunchFeedback.isNullOrBlank()) {
            item {
                LuxuryCard(
                    borderColor = EmeraldAccent.copy(alpha = 0.35f),
                    contentPadding = 12.dp
                ) {
                    Text(
                        text = runtime.lastLaunchFeedback,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Privacy / Zero-cloud footer pill
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "يعمل محليًا بالكامل • بدون إعلانات • بدون خدمات سحابية",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun QuickToolCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    container: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = container,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = WarmIvory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ListSummaryCard(
    listType: AppListType,
    count: Int,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = ElevatedCard,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = listType.labelAr,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.headlineSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = listType.labelAr,
                style = MaterialTheme.typography.titleSmall,
                color = WarmIvory
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (count == 0) "اضغط للاختيار" else "تعديل أو ترتيب",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
