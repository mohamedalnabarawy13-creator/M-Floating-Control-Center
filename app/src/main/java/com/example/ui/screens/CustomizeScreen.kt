package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.BubblePosition
import com.example.data.BubbleStyle
import com.example.data.LaunchMode
import com.example.data.MFloatingConfig
import com.example.data.PanelStyle
import com.example.data.WindowSizePreset
import com.example.ui.components.FloatingBubblePreviewBadge
import com.example.ui.components.LuxuryCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CardStroke
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SlateCard
import com.example.ui.theme.WarmIvory
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomizeScreen(
    config: MFloatingConfig,
    isRecording: Boolean,
    onUpdateConfig: ((MFloatingConfig) -> MFloatingConfig) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Live Interactive Preview Frame (Bubble position + Minecraft safe zone + Window Bounds)
        item {
            SectionHeader(
                title = "معاينة حية للزر ومقاس النافذة",
                subtitle = "صُمّم الحجم الافتراضي ليكون صغيرًا جدًا ولا يغطي أزرار Minecraft"
            )
            Spacer(modifier = Modifier.height(8.dp))

            LuxuryCard(
                borderColor = ChampagneGold.copy(alpha = 0.45f),
                containerColor = ObsidianBlack,
                contentPadding = 12.dp
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF0E141B), Color(0xFF0A1613))
                            )
                        )
                        .border(1.dp, CardStroke, RoundedCornerShape(14.dp))
                ) {
                    val boxW = maxWidth
                    val boxH = maxHeight

                    // Subtle bottom hint zone representing Minecraft touch controls
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(48.dp)
                            .background(Color(0x22FFFFFF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "منطقة أزرار اللعب (Minecraft) — يُفضّل إبقاء الزر بعيدًا عنها",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Active launch window preset rectangle preview
                    val activeW = if (config.defaultWindowPreset == WindowSizePreset.MANUAL) {
                        config.manualWidthPercent
                    } else {
                        config.defaultWindowPreset.widthPercent
                    }
                    val activeH = if (config.defaultWindowPreset == WindowSizePreset.MANUAL) {
                        config.manualHeightPercent
                    } else {
                        config.defaultWindowPreset.heightPercent
                    }
                    val activeX = if (config.defaultWindowPreset == WindowSizePreset.MANUAL) {
                        config.manualXPercent
                    } else {
                        config.defaultWindowPreset.xPercent
                    }
                    val activeY = if (config.defaultWindowPreset == WindowSizePreset.MANUAL) {
                        config.manualYPercent
                    } else {
                        config.defaultWindowPreset.yPercent
                    }

                    val winW = boxW * (activeW / 100f)
                    val winH = boxH * (activeH / 100f)
                    val winX = (boxW * (activeX / 100f)).coerceIn(0.dp, (boxW - winW).coerceAtLeast(0.dp))
                    val winY = (boxH * (activeY / 100f)).coerceIn(0.dp, (boxH - winH).coerceAtLeast(0.dp))

                    Box(
                        modifier = Modifier
                            .offset(x = winX, y = winY)
                            .size(width = winW, height = winH)
                            .clip(RoundedCornerShape(10.dp))
                            .background(EmeraldAccent.copy(alpha = 0.14f))
                            .border(1.5.dp, EmeraldAccent.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${config.defaultWindowPreset.labelAr} ($activeW%×$activeH%)",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldBright
                        )
                    }

                    // Floating bubble preview positioned according to user setting
                    val bubbleAlignment = when (config.bubblePosition) {
                        BubblePosition.TOP_RIGHT -> Alignment.TopStart // In RTL, Start = Right
                        BubblePosition.TOP_LEFT -> Alignment.TopEnd    // In RTL, End = Left
                        BubblePosition.CENTER_RIGHT -> Alignment.CenterStart
                        BubblePosition.CENTER_LEFT -> Alignment.CenterEnd
                        BubblePosition.CUSTOM -> Alignment.TopStart
                    }

                    if (config.bubblePosition == BubblePosition.CUSTOM) {
                        val bSize = (config.bubbleSizeDp * 0.85f).dp
                        val cx = ((boxW - bSize) * config.bubbleCustomXFraction).coerceIn(4.dp, (boxW - bSize - 4.dp).coerceAtLeast(4.dp))
                        val cy = ((boxH - bSize) * config.bubbleCustomYFraction).coerceIn(4.dp, (boxH - bSize - 4.dp).coerceAtLeast(4.dp))
                        FloatingBubblePreviewBadge(
                            style = config.bubbleStyle,
                            sizeDp = (config.bubbleSizeDp * 0.85f).roundToInt(),
                            opacity = config.bubbleOpacity,
                            isRecording = isRecording,
                            modifier = Modifier
                                .align(AbsoluteAlignment.TopLeft)
                                .offset(x = cx, y = cy)
                        )
                    } else {
                        FloatingBubblePreviewBadge(
                            style = config.bubbleStyle,
                            sizeDp = (config.bubbleSizeDp * 0.85f).roundToInt(),
                            opacity = config.bubbleOpacity,
                            isRecording = isRecording,
                            modifier = Modifier
                                .align(bubbleAlignment)
                                .padding(10.dp)
                        )
                    }
                }
            }
        }

        // Bubble Position Presets
        item {
            LuxuryCard {
                Text(
                    text = "موضع الزر العائم",
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmIvory
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BubblePosition.entries.forEach { pos ->
                        val selected = config.bubblePosition == pos
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateConfig { it.copy(bubblePosition = pos) } },
                            label = { Text(pos.labelAr) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChampagneGold,
                                selectedLabelColor = ObsidianBlack
                            ),
                            modifier = Modifier.testTag("pos_chip_${pos.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Size slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("حجم الزر", style = MaterialTheme.typography.titleSmall, color = WarmIvory)
                    Text("${config.bubbleSizeDp} dp", style = MaterialTheme.typography.labelLarge, color = BrightGold)
                }
                Slider(
                    value = config.bubbleSizeDp.toFloat(),
                    onValueChange = { v -> onUpdateConfig { it.copy(bubbleSizeDp = v.roundToInt()) } },
                    valueRange = 32f..64f,
                    colors = SliderDefaults.colors(
                        thumbColor = ChampagneGold,
                        activeTrackColor = ChampagneGold
                    ),
                    modifier = Modifier.testTag("bubble_size_slider")
                )

                // Opacity slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("شفافية الزر", style = MaterialTheme.typography.titleSmall, color = WarmIvory)
                    Text("${(config.bubbleOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge, color = EmeraldBright)
                }
                Slider(
                    value = config.bubbleOpacity,
                    onValueChange = { v -> onUpdateConfig { it.copy(bubbleOpacity = v) } },
                    valueRange = 0.30f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = EmeraldAccent,
                        activeTrackColor = EmeraldAccent
                    ),
                    modifier = Modifier.testTag("bubble_opacity_slider")
                )
            }
        }

        // Bubble Style & Panel Style
        item {
            LuxuryCard {
                Text(
                    text = "شكل الزر العائم",
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmIvory
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BubbleStyle.entries.forEach { style ->
                        val selected = config.bubbleStyle == style
                        Surface(
                            modifier = Modifier
                                .clickable { onUpdateConfig { it.copy(bubbleStyle = style) } }
                                .testTag("bubble_style_${style.name.lowercase()}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) GoldContainer else ElevatedCard,
                            border = BorderStroke(
                                1.dp,
                                if (selected) ChampagneGold else CardStroke
                            )
                        ) {
                            Text(
                                text = style.labelAr,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) BrightGold else WarmIvory,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "نمط لوحة التحكم العائمة",
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmIvory
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PanelStyle.entries.forEach { style ->
                        val selected = config.panelStyle == style
                        Surface(
                            modifier = Modifier
                                .clickable { onUpdateConfig { it.copy(panelStyle = style) } }
                                .testTag("panel_style_${style.name.lowercase()}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) EmeraldContainer else ElevatedCard,
                            border = BorderStroke(
                                1.dp,
                                if (selected) EmeraldAccent else CardStroke
                            )
                        ) {
                            Text(
                                text = style.labelAr,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) EmeraldBright else WarmIvory,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Launch Mode Selector (Standalone Offline Split-Screen vs Freeform)
        item {
            LuxuryCard {
                Text(
                    text = "طريقة فتح التطبيقات بجانب اللعبة",
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmIvory
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "تقسيم الشاشة المدمج يعمل بالبيانات والواي فاي وحتى بدون إنترنت ودون تنزيل أي تطبيق آخر.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(LaunchMode.SPLIT_ADJACENT, LaunchMode.FREEFORM_FLOATING).forEach { mode ->
                        val selected = config.preferredLaunchMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateConfig { it.copy(preferredLaunchMode = mode) } },
                            label = {
                                Text(
                                    if (mode == LaunchMode.SPLIT_ADJACENT) {
                                        "تقسيم الشاشة (مستحسن بدون نت)"
                                    } else {
                                        "نافذة حرة (Freeform من المطور)"
                                    }
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChampagneGold,
                                selectedLabelColor = ObsidianBlack
                            ),
                            modifier = Modifier.testTag("launch_mode_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Window Size Presets + Full Manual Width/Height/Position Sliders
        item {
            LuxuryCard {
                Text(
                    text = "مقاس نافذة التطبيقات الافتراضي",
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmIvory
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "يُمرّر عبر ActivityOptions.setLaunchBounds() الرسمية عند تشغيل التطبيقات الأصلية.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WindowSizePreset.entries.forEach { preset ->
                        val selected = config.defaultWindowPreset == preset
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateConfig { it.copy(defaultWindowPreset = preset) } },
                            label = { Text(preset.labelAr) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldAccent,
                                selectedLabelColor = ObsidianBlack
                            ),
                            modifier = Modifier.testTag("window_preset_${preset.name.lowercase()}")
                        )
                    }
                }

                if (config.defaultWindowPreset == WindowSizePreset.MANUAL) {
                    Spacer(modifier = Modifier.height(12.dp))
                    SliderRow(
                        title = "العرض اليدوي",
                        valueText = "${config.manualWidthPercent}%",
                        value = config.manualWidthPercent.toFloat(),
                        range = 30f..96f,
                        onValueChange = { v -> onUpdateConfig { it.copy(manualWidthPercent = v.roundToInt()) } }
                    )
                    SliderRow(
                        title = "الارتفاع اليدوي",
                        valueText = "${config.manualHeightPercent}%",
                        value = config.manualHeightPercent.toFloat(),
                        range = 25f..94f,
                        onValueChange = { v -> onUpdateConfig { it.copy(manualHeightPercent = v.roundToInt()) } }
                    )
                    SliderRow(
                        title = "الموضع الأفقي (X)",
                        valueText = "${config.manualXPercent}%",
                        value = config.manualXPercent.toFloat(),
                        range = 0f..65f,
                        onValueChange = { v -> onUpdateConfig { it.copy(manualXPercent = v.roundToInt()) } }
                    )
                    SliderRow(
                        title = "الموضع الرأسي (Y)",
                        valueText = "${config.manualYPercent}%",
                        value = config.manualYPercent.toFloat(),
                        range = 0f..65f,
                        onValueChange = { v -> onUpdateConfig { it.copy(manualYPercent = v.roundToInt()) } }
                    )
                }
            }
        }

        // Behavior toggles
        item {
            LuxuryCard {
                Text(
                    text = "سلوك الظهور الذكي",
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmIvory
                )
                Spacer(modifier = Modifier.height(10.dp))

                ToggleSettingRow(
                    title = "الظهور فقط فوق قائمة تطبيقات الظهور",
                    subtitle = "يحتاج صلاحية Usage Access لرصد التطبيق النشط دون إبطاء الألعاب",
                    checked = config.showOnlyOnTriggerApps,
                    onCheckedChange = { checked -> onUpdateConfig { it.copy(showOnlyOnTriggerApps = checked) } }
                )

                Spacer(modifier = Modifier.height(10.dp))

                ToggleSettingRow(
                    title = "منع فتح التطبيقات بملء الشاشة تلقائيًا",
                    subtitle = "عند عدم تفعيل النوافذ الحرة (Freeform) في HyperOS يعرض تنبيهًا وخيارات التفعيل بدل إغلاق/تغطية Minecraft",
                    checked = config.preventAccidentalFullscreen,
                    onCheckedChange = { checked -> onUpdateConfig { it.copy(preventAccidentalFullscreen = checked) } }
                )

                Spacer(modifier = Modifier.height(10.dp))

                ToggleSettingRow(
                    title = "إظهار الزر للمعاينة داخل M FLOATING",
                    subtitle = "يسهّل تجربة السحب والتخصيص قبل فتح Minecraft",
                    checked = config.alwaysShowInPreview,
                    onCheckedChange = { checked -> onUpdateConfig { it.copy(alwaysShowInPreview = checked) } }
                )
            }
        }
    }
}

@Composable
private fun SliderRow(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = WarmIvory)
        Text(valueText, style = MaterialTheme.typography.labelMedium, color = BrightGold)
    }
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = range,
        colors = SliderDefaults.colors(
            thumbColor = ChampagneGold,
            activeTrackColor = ChampagneGold
        )
    )
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = WarmIvory)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBlack,
                checkedTrackColor = EmeraldAccent,
                uncheckedTrackColor = SlateCard
            )
        )
    }
}
