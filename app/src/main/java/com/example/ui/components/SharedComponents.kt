package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BubbleStyle
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CardStroke
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RecordingRed
import com.example.ui.theme.SlateCard
import com.example.ui.theme.WarmIvory

@Composable
fun LuxuryCard(
    modifier: Modifier = Modifier,
    borderColor: Color = CardStroke,
    containerColor: Color = SlateCard,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun LuxuryGoldCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF1A160B),
                        Color(0xFF11161C),
                        Color(0xFF0A1D17)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        ChampagneGold.copy(alpha = 0.7f),
                        CardStroke,
                        EmeraldAccent.copy(alpha = 0.5f)
                    )
                ),
                shape = RoundedCornerShape(22.dp)
            )
            .padding(18.dp)
    ) {
        Column(content = content)
    }
}

@Composable
fun StatusPill(
    text: String,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = WarmIvory
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun AppIconImage(
    drawable: Drawable?,
    contentDescription: String,
    size: Dp = 42.dp,
    modifier: Modifier = Modifier
) {
    val bitmap: ImageBitmap? = remember(drawable) {
        if (drawable == null) return@remember null
        runCatching {
            val px = 96
            val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, px, px)
            drawable.draw(canvas)
            bmp.asImageBitmap()
        }.getOrNull()
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
                .background(GoldContainer)
                .border(1.dp, ChampagneGold.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = contentDescription,
                tint = BrightGold,
                modifier = Modifier.size(size * 0.55f)
            )
        }
    }
}

@Composable
fun FloatingBubblePreviewBadge(
    style: BubbleStyle,
    sizeDp: Int,
    opacity: Float,
    isRecording: Boolean,
    modifier: Modifier = Modifier
) {
    val (stroke, fill, textColor) = when (style) {
        BubbleStyle.CIRCLE_GOLD -> Triple(ChampagneGold, ObsidianBlack.copy(alpha = 0.92f), BrightGold)
        BubbleStyle.PILL_COMPACT -> Triple(ChampagneGold, Color(0xFF11161C), WarmIvory)
        BubbleStyle.DIAMOND_LUX -> Triple(BrightGold, ObsidianBlack, ChampagneGold)
        BubbleStyle.EMERALD_GLASS -> Triple(EmeraldAccent, EmeraldContainer, EmeraldBright)
    }
    val visualSize = sizeDp.coerceIn(32, 64).dp
    val width = if (style == BubbleStyle.PILL_COMPACT) visualSize + 14.dp else visualSize
    val height = if (style == BubbleStyle.PILL_COMPACT) (visualSize * 0.78f) else visualSize
    val shape = when (style) {
        BubbleStyle.CIRCLE_GOLD, BubbleStyle.EMERALD_GLASS -> CircleShape
        BubbleStyle.PILL_COMPACT -> RoundedCornerShape(12.dp)
        BubbleStyle.DIAMOND_LUX -> RoundedCornerShape(10.dp)
    }

    Box(
        modifier = modifier.alpha(opacity.coerceIn(0.30f, 1f)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = width, height = height)
                .rotate(if (style == BubbleStyle.DIAMOND_LUX) 45f else 0f)
                .clip(shape)
                .background(fill)
                .border(2.dp, stroke, shape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (style == BubbleStyle.PILL_COMPACT) "M•" else "M",
                color = textColor,
                fontSize = if (sizeDp <= 36) 13.sp else 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.rotate(if (style == BubbleStyle.DIAMOND_LUX) -45f else 0f)
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(10.dp)
                .clip(CircleShape)
                .background(if (isRecording) RecordingRed else EmeraldAccent)
                .border(1.5.dp, ObsidianBlack, CircleShape)
        )
    }
}
