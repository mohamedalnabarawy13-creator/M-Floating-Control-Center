package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppListType
import com.example.system.PermissionStatus
import com.example.ui.components.LuxuryCard
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.WarmIvory

@Composable
fun OnboardingOverlay(
    permissions: PermissionStatus,
    triggerCount: Int,
    panelCount: Int,
    onGoPermissions: () -> Unit,
    onGoList: (AppListType) -> Unit,
    onComplete: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A0D12), Color(0xFF091410), ObsidianBlack)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "M FLOATING",
                    style = MaterialTheme.typography.displaySmall,
                    color = BrightGold
                )
                TextButton(
                    onClick = onComplete,
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text("تخطي الآن", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Text(
                text = "مرحبًا بك في مركز النوافذ العائمة والتحكم الذكي",
                style = MaterialTheme.typography.headlineSmall,
                color = WarmIvory
            )
            Text(
                text = "إعداد سريع من 3 خطوات بسيطة لبدء استخدام الزر العائم فوق Minecraft وتطبيقاتك المفضلة بأمان كامل ودون إعلانات أو خدمات سحابية.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OnboardingStepCard(
                stepNumber = "1",
                title = "منح الصلاحيات الأساسية",
                description = "الظهور فوق التطبيقات الأخرى والإشعارات (وUsage Access اختياريًا لإظهار الزر فقط في التطبيقات المحددة).",
                done = permissions.overlayGranted,
                icon = Icons.Rounded.Shield,
                actionLabel = if (permissions.overlayGranted) "مكتمل" else "فتح الصلاحيات",
                testTag = "onboarding_step_permissions",
                onClick = onGoPermissions
            )

            OnboardingStepCard(
                stepNumber = "2",
                title = "اختيار تطبيقات الظهور",
                description = "القائمة الأولى: حدّد التطبيقات التي تريد ظهور زر M FLOATING فوقها (مثل Minecraft). المحددة حاليًا: $triggerCount",
                done = triggerCount > 0,
                icon = Icons.Rounded.TouchApp,
                actionLabel = "اختيار التطبيقات",
                testTag = "onboarding_step_trigger_list",
                onClick = { onGoList(AppListType.TRIGGER) }
            )

            OnboardingStepCard(
                stepNumber = "3",
                title = "اختيار تطبيقات اللوحة",
                description = "القائمة الثانية (مستقلة تمامًا): حدّد التطبيقات التي ستظهر داخل اللوحة عند فتحها (مثل TikTok وChrome). المحددة حاليًا: $panelCount",
                done = panelCount > 0,
                icon = Icons.Rounded.Apps,
                actionLabel = "اختيار التطبيقات",
                testTag = "onboarding_step_panel_list",
                onClick = { onGoList(AppListType.PANEL) }
            )

            LuxuryCard(
                borderColor = EmeraldAccent.copy(alpha = 0.3f),
                contentPadding = 14.dp
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = EmeraldBright
                    )
                    Text(
                        text = "تشغيل التطبيقات يتم بالنسخ الأصلية المثبتة على هاتفك فقط (لا نستخدم WebView). وتُحفظ اختياراتك تلقائيًا على الجهاز.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = onComplete,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("onboarding_finish_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ChampagneGold,
                    contentColor = ObsidianBlack
                )
            ) {
                Text(
                    text = "بدء استخدام M FLOATING",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun OnboardingStepCard(
    stepNumber: String,
    title: String,
    description: String,
    done: Boolean,
    icon: ImageVector,
    actionLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    LuxuryCard(
        borderColor = if (done) EmeraldAccent.copy(alpha = 0.55f) else ChampagneGold.copy(alpha = 0.35f),
        contentPadding = 16.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (done) EmeraldAccent else ChampagneGold),
                contentAlignment = Alignment.Center
            ) {
                if (done) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "مكتمل",
                        tint = ObsidianBlack,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = stepNumber,
                        style = MaterialTheme.typography.titleSmall,
                        color = ObsidianBlack,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (done) EmeraldBright else BrightGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = WarmIvory
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onClick,
                    modifier = Modifier.testTag(testTag),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (done) EmeraldAccent.copy(alpha = 0.6f) else ChampagneGold.copy(alpha = 0.6f)
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (done) EmeraldBright else BrightGold
                    )
                ) {
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(actionLabel, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
