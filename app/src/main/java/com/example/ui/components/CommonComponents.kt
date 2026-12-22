package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.ui.theme.RxBlueKey
import com.example.ui.theme.RxCarbonBase
import com.example.ui.theme.RxCarbonStripe
import com.example.ui.theme.RxGreenKey
import com.example.ui.theme.RxPurpleBright
import com.example.ui.theme.RxPurpleNeon
import com.example.ui.theme.RxPurpleSelectedBottom
import com.example.ui.theme.RxPurpleSelectedTop
import com.example.ui.theme.RxRedKey
import com.example.ui.theme.RxSilverBorder
import com.example.ui.theme.RxSilverBright
import com.example.ui.theme.RxSilverHairline
import com.example.ui.theme.RxSurfaceGlossBottom
import com.example.ui.theme.RxSurfaceGlossMid
import com.example.ui.theme.RxSurfaceGlossTop
import com.example.ui.theme.RxVioletDeep
import com.example.ui.theme.RxYellowKey
import java.util.Calendar
import java.util.Locale

/**
 * Formats a channel number to authentic 4-digit satellite receiver display ("0001").
 */
fun formatChannelNumber(channelNumber: Int, fallbackIndex: Int = 0): String {
    val value = if (channelNumber > 0) channelNumber else fallbackIndex + 1
    return String.format(Locale.US, "%04d", value.coerceIn(0, 9999))
}

/**
 * Kurdish Sorani weekday name from epoch millis (zero locale dependency quirks).
 */
fun formatKurdishDayName(nowMs: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    return when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.SATURDAY -> "شەممە"
        Calendar.SUNDAY -> "یەکشەممە"
        Calendar.MONDAY -> "دووشەممە"
        Calendar.TUESDAY -> "سێشەممە"
        Calendar.WEDNESDAY -> "چوارشەممە"
        Calendar.THURSDAY -> "پێنجشەممە"
        Calendar.FRIDAY -> "هەینی"
        else -> ""
    }
}

fun formatReceiverDate(nowMs: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    return String.format(
        Locale.US,
        "%04d/%02d/%02d",
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH),
    )
}

/**
 * Ultra-lightweight carbon-fiber metallic background rendered via Canvas lines
 * (zero bitmaps, zero blur — safe and fast for 1GB RAM Android TV boxes).
 */
fun Modifier.carbonFiberBackground(): Modifier = composed {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.35f
    val bg = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary
    if (!isDark) {
        this.background(bg)
    } else {
        this.drawBehind {
            drawRect(color = RxCarbonBase)
            // Subtle diagonal metallic carbon weave
            val step = 10.dp.toPx()
            val w = size.width
            val h = size.height
            var x = -h
            while (x < w + h) {
                drawLine(
                    color = RxCarbonStripe.copy(alpha = 0.55f),
                    start = Offset(x, 0f),
                    end = Offset(x + h, h),
                    strokeWidth = 2.dp.toPx(),
                )
                x += step
            }
            // Subtle top purple/violet ambient receiver glow
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        primary.copy(alpha = 0.16f),
                        RxVioletDeep.copy(alpha = 0.08f),
                        Color.Transparent,
                    ),
                    startY = 0f,
                    endY = h * 0.28f,
                ),
            )
            // Subtle bottom violet vignette
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        primary.copy(alpha = 0.09f),
                    ),
                    startY = h * 0.78f,
                    endY = h,
                ),
            )
        }
    }
}

/**
 * Crisp purple/violet neon focus border for Android TV D-pad / remote navigation.
 */
fun Modifier.tvFocusHighlight(cornerRadius: Dp = 6.dp): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val primary = MaterialTheme.colorScheme.primary
    this
        .onFocusChanged { focused = it.isFocused }
        .then(
            if (focused) {
                Modifier
                    .background(primary.copy(alpha = 0.18f), RoundedCornerShape(cornerRadius))
                    .border(2.dp, RxPurpleBright, RoundedCornerShape(cornerRadius))
            } else {
                Modifier
            },
        )
        .focusable()
}

/**
 * Ensures URLs, IP addresses, bitrates, numbers, and technical specs never reverse in RTL Kurdish layouts.
 */
@Composable
fun LtrText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines: Int = 1,
    fontWeight: FontWeight = FontWeight.Normal,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
            text = text,
            modifier = modifier,
            color = color,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = fontWeight),
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Metallic hairline divider for receiver panels and lists.
 */
@Composable
fun OpenAtvDivider(modifier: Modifier = Modifier) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.35f
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = if (isDark) RxSilverHairline else MaterialTheme.colorScheme.outline,
    )
}

/**
 * Compact metallic badge for verified stream/receiver indicators (e.g. HD, FHD, 4K, DRM, MAC).
 */
@Composable
fun ReceiverBadge(
    label: String,
    modifier: Modifier = Modifier,
    containerColor: Color = RxSurfaceGlossTop,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    borderColor: Color = RxSilverBorder.copy(alpha = 0.65f),
) {
    val shape = RoundedCornerShape(4.dp)
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.35f
    Box(
        modifier = modifier
            .background(if (isDark) containerColor else MaterialTheme.colorScheme.surfaceVariant, shape)
            .border(1.dp, if (isDark) borderColor else MaterialTheme.colorScheme.outline, shape)
            .padding(horizontal = 5.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 12.sp,
                ),
                color = if (isDark) contentColor else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

/**
 * Glossy metallic capsule pill used on the bottom real-status bar and top receiver controls.
 */
@Composable
fun ReceiverPill(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.35f
    val shape = RoundedCornerShape(50)
    val brush = when {
        !isDark -> Brush.verticalGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceVariant))
        highlighted -> Brush.verticalGradient(listOf(RxPurpleSelectedTop, RxPurpleSelectedBottom))
        else -> Brush.verticalGradient(listOf(RxSurfaceGlossTop, RxSurfaceGlossBottom))
    }
    val borderColor = when {
        !isDark -> MaterialTheme.colorScheme.outline
        highlighted -> RxPurpleBright
        else -> RxSilverBorder.copy(alpha = 0.7f)
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush, shape)
            .border(1.dp, borderColor, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * Low-RAM receiver channel logo container with monogram fallback and subtle silver bezel.
 */
@Composable
fun ChannelLogo(
    logoUrl: String,
    title: String,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    lowRamMode: Boolean = false,
) {
    val shape = RoundedCornerShape(4.dp)
    val context = LocalContext.current
    val initial = title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "TV"
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.35f

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(if (isDark) Color(0xFF0A0D14) else MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, if (isDark) RxSilverBorder.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (logoUrl.isNotBlank() && !lowRamMode) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(logoUrl)
                    .size(128) // Strict decode cap for fast scrolling on 1GB RAM TV boxes
                    .crossfade(false)
                    .build(),
                contentDescription = stringResource(R.string.cd_channel_logo),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.dp),
            )
        } else {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = if (isDark) RxPurpleBright else MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
        }
    }
}

/**
 * Glossy dark metallic satellite receiver panel with crisp silver border
 * (or bright purple neon border when [highlighted] is true).
 */
@Composable
fun ReceiverPanel(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = RxSilverBorder.copy(alpha = 0.72f),
    highlighted: Boolean = false,
    cornerRadius: Dp = 8.dp,
    content: @Composable () -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.35f
    val shape = RoundedCornerShape(cornerRadius)
    val effectiveBorder = when {
        highlighted -> RxPurpleBright
        isDark -> borderColor
        else -> MaterialTheme.colorScheme.outline
    }
    val borderWidth = if (highlighted) 2.dp else 1.dp

    val bgModifier = if (isDark) {
        Modifier.background(
            brush = Brush.verticalGradient(
                colors = if (highlighted) {
                    listOf(RxPurpleSelectedTop, RxPurpleSelectedBottom)
                } else {
                    listOf(RxSurfaceGlossTop.copy(alpha = 0.92f), RxSurfaceGlossMid, RxSurfaceGlossBottom)
                },
            ),
            shape = shape,
        )
    } else {
        Modifier.background(containerColor, shape)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .then(bgModifier)
            .border(borderWidth, effectiveBorder, shape)
            .drawBehind {
                if (isDark) {
                    // Subtle metallic specular silver highlight across the top edge
                    drawLine(
                        color = if (highlighted) RxPurpleBright.copy(alpha = 0.7f) else RxSilverBright.copy(alpha = 0.25f),
                        start = Offset(10f, 1.5f),
                        end = Offset(size.width - 10f, 1.5f),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
            },
    ) {
        content()
    }
}

/**
 * Authentic satellite receiver bottom remote-control legend bar.
 * Every button is clickable on phone/tablet AND mapped to physical Android TV remote keys.
 */
@Composable
fun RemoteLegendBar(
    onExit: () -> Unit,
    onSearch: () -> Unit,
    onPlaylists: () -> Unit,
    onSettings: () -> Unit,
    onMenu: () -> Unit,
    onInfo: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.35f
    val barBrush = if (isDark) {
        Brush.verticalGradient(listOf(RxSurfaceGlossTop, Color(0xFF06080D)))
    } else {
        Brush.verticalGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceVariant))
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Purple neon + silver top accent hairline
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(RxSilverHairline, RxPurpleNeon.copy(alpha = 0.85f), RxSilverHairline),
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(barBrush)
                .padding(horizontal = if (compact) 4.dp else 8.dp, vertical = if (compact) 4.dp else 5.dp),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RemoteLegendButton(
                label = stringResource(R.string.remote_exit),
                dotColor = RxRedKey,
                compact = compact,
                modifier = Modifier.weight(1f).testTag("remote_key_red"),
                onClick = onExit,
            )
            RemoteLegendButton(
                label = stringResource(R.string.remote_search),
                dotColor = RxGreenKey,
                compact = compact,
                modifier = Modifier.weight(1f).testTag("remote_key_green"),
                onClick = onSearch,
            )
            RemoteLegendButton(
                label = stringResource(R.string.remote_playlists),
                dotColor = RxYellowKey,
                compact = compact,
                modifier = Modifier.weight(1f).testTag("remote_key_yellow"),
                onClick = onPlaylists,
            )
            RemoteLegendButton(
                label = stringResource(R.string.remote_settings),
                dotColor = RxBlueKey,
                compact = compact,
                modifier = Modifier.weight(1f).testTag("remote_key_blue"),
                onClick = onSettings,
            )
            if (!compact) {
                RemoteKeyChipButton(
                    keyBadge = "MENU",
                    label = stringResource(R.string.remote_menu),
                    modifier = Modifier.weight(1f).testTag("remote_key_menu"),
                    onClick = onMenu,
                )
                RemoteKeyChipButton(
                    keyBadge = null,
                    icon = Icons.Outlined.Info,
                    label = stringResource(R.string.remote_info),
                    modifier = Modifier.weight(1f).testTag("remote_key_info"),
                    onClick = onInfo,
                )
            }
        }
    }
}

@Composable
private fun RemoteLegendButton(
    label: String,
    dotColor: Color,
    compact: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.35f
    Row(
        modifier = modifier
            .heightIn(min = if (compact) 36.dp else 38.dp)
            .clip(shape)
            .background(
                if (isDark) Brush.verticalGradient(listOf(Color(0xFF1A1E2E), Color(0xFF0A0D14)))
                else Brush.verticalGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceVariant)),
            )
            .border(1.dp, if (isDark) RxSilverBorder.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline, shape)
            .tvFocusHighlight(18.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 4.dp else 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 11.dp else 14.dp)
                .background(
                    Brush.radialGradient(
                        listOf(dotColor.copy(alpha = 0.95f), dotColor.copy(alpha = 0.6f)),
                    ),
                    CircleShape,
                )
                .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape),
        )
        Spacer(modifier = Modifier.width(if (compact) 4.dp else 6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 10.sp else 12.sp,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RemoteKeyChipButton(
    keyBadge: String?,
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.35f
    Row(
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(shape)
            .background(
                if (isDark) Brush.verticalGradient(listOf(Color(0xFF211637), Color(0xFF0C0E18)))
                else Brush.verticalGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceVariant)),
            )
            .border(1.dp, if (isDark) RxPurpleNeon.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline, shape)
            .tvFocusHighlight(18.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (keyBadge != null) {
            Box(
                modifier = Modifier
                    .background(Color(0xFF2E1065), RoundedCornerShape(4.dp))
                    .border(1.dp, RxSilverBorder.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = keyBadge,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = RxSilverBright,
                    )
                }
            }
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = RxPurpleBright,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector = Icons.Outlined.LiveTv,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionTestTag: String? = null,
    modifier: Modifier = Modifier,
) {
    ReceiverPanel(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .background(RxPurpleSelectedBottom, RoundedCornerShape(8.dp))
                    .border(1.dp, RxPurpleNeon.copy(alpha = 0.85f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = RxPurpleBright,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RxPurpleNeon,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .border(1.dp, RxPurpleBright, RoundedCornerShape(6.dp))
                        .tvFocusHighlight(6.dp)
                        .then(if (actionTestTag != null) Modifier.testTag(actionTestTag) else Modifier),
                ) {
                    Text(actionLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(16.dp)
                        .background(RxPurpleNeon),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (trailing != null) trailing()
        }
        OpenAtvDivider()
    }
}

/**
 * Lightweight rolling throughput sparkline rendered with Canvas (zero external chart library).
 * Plots only real TrafficStats KB/s samples collected while active.
 */
@Composable
fun ThroughputSparkline(
    samples: List<Float>,
    modifier: Modifier = Modifier,
    lineColor: Color = RxPurpleBright,
    gridColor: Color = RxSilverHairline,
) {
    Box(
        modifier = modifier
            .background(Color(0xFF07090F), RoundedCornerShape(4.dp))
            .border(1.dp, RxSilverBorder.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            drawLine(
                color = gridColor.copy(alpha = 0.6f),
                start = Offset(0f, h * 0.5f),
                end = Offset(w, h * 0.5f),
                strokeWidth = 1f,
            )

            if (samples.size < 2) return@Canvas
            val maxVal = (samples.maxOrNull() ?: 0f).coerceAtLeast(10f)
            val stepX = w / (samples.size - 1).coerceAtLeast(1)
            val path = Path()
            samples.forEachIndexed { idx, value ->
                val x = idx * stepX
                val normalized = (value / maxVal).coerceIn(0f, 1f)
                val y = h - (normalized * h)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 2.5f),
            )
        }
    }
}
