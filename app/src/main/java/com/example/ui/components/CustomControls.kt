package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.HeadstockStyle
import com.example.ui.theme.StudioColors
import com.example.ui.theme.StudioTypography
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class StudioDestination(val label: String, val testTag: String) {
    TUNE("Tune", "nav_tune"),
    TUNINGS("Tunings", "nav_tunings"),
    SETTINGS("Settings", "nav_settings")
}

@Composable
fun AureaTuneWordmark(modifier: Modifier = Modifier) {
    Text(
        text = buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = StudioColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp
                )
            ) {
                append("aurea")
            }
            withStyle(
                SpanStyle(
                    color = StudioColors.ElectricEmerald,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp
                )
            ) {
                append("tune")
            }
        },
        fontSize = 26.sp,
        modifier = modifier
    )
}

/**
 * Custom hardware-grade smooth pill toggle switch (zero Material Switch).
 */
@Composable
fun StudioToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    contentDesc: String = "Toggle switch"
) {
    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "studio_switch_thumb"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) StudioColors.ElectricEmerald else StudioColors.InteractiveSurface,
        animationSpec = tween(180),
        label = "studio_switch_track"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) StudioColors.ElectricEmerald.copy(alpha = 0.65f) else StudioColors.HairlineBorder,
        animationSpec = tween(180),
        label = "studio_switch_border"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 54.dp, minHeight = 48.dp)
            .semantics { contentDescription = contentDesc }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) }
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(width = 52.dp, height = 30.dp)) {
            val w = size.width
            val h = size.height
            val corner = h / 2f

            // Ambient emerald outer halo when ON
            if (thumbProgress > 0.05f) {
                drawRoundRect(
                    color = StudioColors.ElectricEmerald.copy(alpha = 0.22f * thumbProgress),
                    topLeft = Offset(-3.dp.toPx(), -3.dp.toPx()),
                    size = Size(w + 6.dp.toPx(), h + 6.dp.toPx()),
                    cornerRadius = CornerRadius(corner + 3.dp.toPx(), corner + 3.dp.toPx())
                )
            }

            // Track fill
            drawRoundRect(
                color = trackColor,
                size = Size(w, h),
                cornerRadius = CornerRadius(corner, corner)
            )

            // Crisp 1dp hairline border
            drawRoundRect(
                color = borderColor,
                size = Size(w, h),
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = 1.dp.toPx())
            )

            // Satin white machined thumb
            val paddingPx = 3.dp.toPx()
            val thumbRadius = (h - paddingPx * 2f) / 2f
            val minX = paddingPx + thumbRadius
            val maxX = w - paddingPx - thumbRadius
            val thumbCenterX = minX + (maxX - minX) * thumbProgress
            val thumbCenter = Offset(thumbCenterX, h / 2f)

            // Subtle drop shadow under thumb
            drawCircle(
                color = Color.Black.copy(alpha = 0.35f),
                radius = thumbRadius,
                center = thumbCenter + Offset(0f, 1.dp.toPx())
            )

            // Metallic satin highlight gradient on thumb
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFFFFF), Color(0xFFDCE1EA)),
                    startY = thumbCenter.y - thumbRadius,
                    endY = thumbCenter.y + thumbRadius
                ),
                radius = thumbRadius,
                center = thumbCenter
            )
        }
    }
}

/**
 * Tactile satin-anodized circular string button with glowing selection halo
 * and emerald completion indicator ring.
 */
@Composable
fun StringNoteButton(
    noteLabel: String,
    isSelected: Boolean,
    isTuned: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    testTagName: String = "string_button_$noteLabel"
) {
    val activeRingAlpha by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = tween(180),
        label = "string_btn_ring"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isSelected -> accentColor
            isTuned -> StudioColors.ElectricEmerald.copy(alpha = 0.72f)
            else -> StudioColors.HairlineBorder
        },
        animationSpec = tween(200),
        label = "string_btn_border"
    )

    val textColor by animateColorAsState(
        targetValue = when {
            isSelected -> accentColor
            isTuned -> StudioColors.ElectricEmerald
            else -> StudioColors.TextPrimary
        },
        animationSpec = tween(180),
        label = "string_btn_text"
    )

    Box(
        modifier = modifier
            .size(size)
            .testTag(testTagName)
            .semantics {
                contentDescription = "Tune string $noteLabel" + if (isTuned) ", tuned" else ""
            }
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = accentColor),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)

            // Outer ambient glow when selected
            if (activeRingAlpha > 0.02f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.34f * activeRingAlpha),
                            Color.Transparent
                        ),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
            }

            // Satin anodized metallic disc
            val discRadius = radius - 2.dp.toPx()
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = if (isSelected) {
                        listOf(Color(0xFF262B36), Color(0xFF151820))
                    } else {
                        listOf(Color(0xFF1F232C), Color(0xFF13161C))
                    },
                    startY = center.y - discRadius,
                    endY = center.y + discRadius
                ),
                radius = discRadius,
                center = center
            )

            // Subtle inner top bevel highlight
            drawArc(
                color = StudioColors.InnerHighlight,
                startAngle = 210f,
                sweepAngle = 120f,
                useCenter = false,
                topLeft = Offset(center.x - discRadius + 1.dp.toPx(), center.y - discRadius + 1.dp.toPx()),
                size = Size((discRadius - 1.dp.toPx()) * 2f, (discRadius - 1.dp.toPx()) * 2f),
                style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
            )

            // Crisp outer border / active ring
            drawCircle(
                color = borderColor,
                radius = discRadius,
                center = center,
                style = Stroke(width = if (isSelected) 2.dp.toPx() else 1.2.dp.toPx())
            )

            // Subtle emerald checkmark dot on top-right when string is tuned
            if (isTuned) {
                val badgeCenter = Offset(
                    center.x + discRadius * 0.66f,
                    center.y - discRadius * 0.66f
                )
                val badgeR = 6.5.dp.toPx()
                drawCircle(
                    color = StudioColors.ObsidianBase,
                    radius = badgeR + 1.5.dp.toPx(),
                    center = badgeCenter
                )
                drawCircle(
                    color = StudioColors.ElectricEmerald,
                    radius = badgeR,
                    center = badgeCenter
                )
                val checkPath = Path().apply {
                    moveTo(badgeCenter.x - 3.dp.toPx(), badgeCenter.y + 0.2.dp.toPx())
                    lineTo(badgeCenter.x - 0.8.dp.toPx(), badgeCenter.y + 2.4.dp.toPx())
                    lineTo(badgeCenter.x + 3.2.dp.toPx(), badgeCenter.y - 2.2.dp.toPx())
                }
                drawPath(
                    path = checkPath,
                    color = StudioColors.ObsidianBase,
                    style = Stroke(
                        width = 1.7.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }

        val fontSize = when {
            noteLabel.length >= 4 -> 12.sp
            noteLabel.length == 3 -> 14.sp
            noteLabel.length == 2 -> 16.sp
            else -> 19.sp
        }
        Text(
            text = noteLabel,
            color = textColor,
            fontSize = fontSize,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Minimal custom floating glass pill navigation bar with 3 destinations: Tune, Tunings, Settings.
 * Respects WindowInsets.navigationBars explicitly.
 */
@Composable
fun StudioFloatingNavDock(
    selected: StudioDestination,
    onSelect: (StudioDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .shadow(
                    elevation = 16.dp,
                    shape = RoundedCornerShape(32.dp),
                    ambientColor = Color.Black.copy(alpha = 0.7f),
                    spotColor = Color.Black.copy(alpha = 0.8f)
                )
                .clip(RoundedCornerShape(32.dp))
                .background(StudioColors.GlassPill)
                .border(1.dp, StudioColors.HairlineBorder, RoundedCornerShape(32.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StudioDestination.entries.forEach { dest ->
                val isActive = dest == selected
                val contentColor by animateColorAsState(
                    targetValue = if (isActive) StudioColors.ElectricEmerald else StudioColors.TextSecondary,
                    animationSpec = tween(180),
                    label = "nav_item_color"
                )
                val pillBg by animateColorAsState(
                    targetValue = if (isActive) StudioColors.EmeraldSoft else Color.Transparent,
                    animationSpec = tween(180),
                    label = "nav_item_bg"
                )
                val pillBorder by animateColorAsState(
                    targetValue = if (isActive) StudioColors.ElectricEmerald.copy(alpha = 0.28f) else Color.Transparent,
                    animationSpec = tween(180),
                    label = "nav_item_border"
                )

                Row(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 88.dp, minHeight = 48.dp)
                        .testTag(dest.testTag)
                        .clip(RoundedCornerShape(24.dp))
                        .background(pillBg)
                        .border(1.dp, pillBorder, RoundedCornerShape(24.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true, color = StudioColors.ElectricEmerald),
                            onClick = { onSelect(dest) }
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    StudioNavIcon(
                        destination = dest,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = dest.label,
                        color = contentColor,
                        fontSize = 13.sp,
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioNavIcon(
    destination: StudioDestination,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (destination) {
            StudioDestination.TUNE -> {
                // Precision tuning-reticle / pitch pointer icon
                drawCircle(
                    color = tint,
                    radius = w * 0.34f,
                    center = Offset(w * 0.5f, h * 0.42f),
                    style = stroke
                )
                val tip = Path().apply {
                    moveTo(w * 0.38f, h * 0.74f)
                    lineTo(w * 0.50f, h * 0.92f)
                    lineTo(w * 0.62f, h * 0.74f)
                }
                drawPath(tip, color = tint, style = stroke)
                drawCircle(
                    color = tint,
                    radius = 1.6.dp.toPx(),
                    center = Offset(w * 0.5f, h * 0.42f)
                )
            }

            StudioDestination.TUNINGS -> {
                // 3-string instrument bars with tuning nodes
                val ys = listOf(h * 0.22f, h * 0.50f, h * 0.78f)
                val nodeXs = listOf(w * 0.32f, w * 0.68f, w * 0.45f)
                ys.forEachIndexed { idx, y ->
                    drawLine(
                        color = tint.copy(alpha = 0.6f),
                        start = Offset(w * 0.1f, y),
                        end = Offset(w * 0.9f, y),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = tint,
                        radius = 2.6.dp.toPx(),
                        center = Offset(nodeXs[idx], y)
                    )
                }
            }

            StudioDestination.SETTINGS -> {
                // Precision studio equalizer / rotary dial geometry
                val cx = w / 2f
                val cy = h / 2f
                drawCircle(color = tint, radius = w * 0.2f, center = Offset(cx, cy), style = stroke)
                for (i in 0 until 6) {
                    val angle = (i * 60.0) * PI / 180.0
                    val r1 = w * 0.32f
                    val r2 = w * 0.46f
                    drawLine(
                        color = tint,
                        start = Offset(cx + (r1 * cos(angle)).toFloat(), cy + (r1 * sin(angle)).toFloat()),
                        end = Offset(cx + (r2 * cos(angle)).toFloat(), cy + (r2 * sin(angle)).toFloat()),
                        strokeWidth = 1.8.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

/**
 * Custom hexagonal instrument letter badge (G, B, U, V, M, C).
 */
@Composable
fun HexInstrumentBadge(
    letter: String,
    accent: Color = StudioColors.TextSecondary,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(34.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = size.minDimension * 0.46f
            val path = Path()
            for (i in 0 until 6) {
                val angle = (i * 60.0 - 90.0) * PI / 180.0
                val x = cx + (r * cos(angle)).toFloat()
                val y = cy + (r * sin(angle)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, color = StudioColors.InteractiveSurface)
            drawPath(
                path = path,
                color = accent.copy(alpha = 0.65f),
                style = Stroke(width = 1.5.dp.toPx(), join = StrokeJoin.Round)
            )
        }
        Text(
            text = letter,
            color = accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Custom Canvas-drawn circular headstock silhouette button for 3+3 vs 6-in-line selection.
 */
@Composable
fun StudioHeadstockSilhouetteButton(
    style: HeadstockStyle,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ringColor by animateColorAsState(
        targetValue = if (isSelected) StudioColors.ElectricEmerald else StudioColors.StrongBorder,
        animationSpec = tween(180),
        label = "headstock_sel_ring"
    )
    val fgColor by animateColorAsState(
        targetValue = if (isSelected) StudioColors.TextPrimary else StudioColors.TextSecondary,
        animationSpec = tween(180),
        label = "headstock_sel_fg"
    )

    Column(
        modifier = modifier
            .testTag("headstock_style_${style.name.lowercase()}")
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(if (isSelected) StudioColors.EmeraldSoft else StudioColors.ElevatedPanel)
                .border(if (isSelected) 2.dp else 1.2.dp, ringColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(34.dp)) {
                val w = size.width
                val h = size.height
                val stroke = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

                if (style == HeadstockStyle.THREE_PLUS_THREE) {
                    // Symmetrical 3+3 acoustic silhouette
                    val hs = Path().apply {
                        moveTo(w * 0.34f, h * 0.88f)
                        lineTo(w * 0.30f, h * 0.68f)
                        lineTo(w * 0.25f, h * 0.24f)
                        quadraticTo(w * 0.50f, h * 0.10f, w * 0.75f, h * 0.24f)
                        lineTo(w * 0.70f, h * 0.68f)
                        lineTo(w * 0.66f, h * 0.88f)
                        close()
                    }
                    drawPath(hs, color = fgColor, style = stroke)
                    // 3 pegs left + 3 pegs right
                    val pegYs = listOf(h * 0.34f, h * 0.49f, h * 0.64f)
                    pegYs.forEach { py ->
                        drawLine(fgColor, Offset(w * 0.10f, py), Offset(w * 0.23f, py), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                        drawLine(fgColor, Offset(w * 0.77f, py), Offset(w * 0.90f, py), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                    }
                } else {
                    // Contoured 6-in-line electric silhouette
                    val hs = Path().apply {
                        moveTo(w * 0.44f, h * 0.90f)
                        lineTo(w * 0.36f, h * 0.70f)
                        lineTo(w * 0.56f, h * 0.16f)
                        quadraticTo(w * 0.72f, h * 0.08f, w * 0.78f, h * 0.22f)
                        quadraticTo(w * 0.76f, h * 0.34f, w * 0.68f, h * 0.40f)
                        lineTo(w * 0.68f, h * 0.72f)
                        lineTo(w * 0.62f, h * 0.90f)
                        close()
                    }
                    drawPath(hs, color = fgColor, style = stroke)
                    // 6 inline pegs along the diagonal left edge
                    for (i in 0 until 6) {
                        val t = i / 5f
                        val x = w * (0.46f - 0.18f * t)
                        val y = h * (0.24f + 0.44f * t)
                        drawLine(
                            color = fgColor,
                            start = Offset(x - w * 0.11f, y - h * 0.03f),
                            end = Offset(x, y),
                            strokeWidth = 1.8.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = style.label,
            color = if (isSelected) StudioColors.TextPrimary else StudioColors.TextSecondary,
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
fun StudioBackArrowIcon(
    tint: Color = StudioColors.TextPrimary,
    modifier: Modifier = Modifier.size(22.dp)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.64f, h * 0.20f)
            lineTo(w * 0.32f, h * 0.50f)
            lineTo(w * 0.64f, h * 0.80f)
        }
        drawPath(
            path = path,
            color = tint,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun StudioChevronRightIcon(
    tint: Color = StudioColors.TextSecondary,
    rotatedDown: Boolean = false,
    modifier: Modifier = Modifier.size(16.dp)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            if (rotatedDown) {
                moveTo(w * 0.22f, h * 0.36f)
                lineTo(w * 0.50f, h * 0.66f)
                lineTo(w * 0.78f, h * 0.36f)
            } else {
                moveTo(w * 0.36f, h * 0.22f)
                lineTo(w * 0.66f, h * 0.50f)
                lineTo(w * 0.36f, h * 0.78f)
            }
        }
        drawPath(
            path = path,
            color = tint,
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun StudioCheckCircle(
    modifier: Modifier = Modifier.size(24.dp),
    color: Color = StudioColors.ElectricEmerald
) {
    Canvas(modifier = modifier) {
        val r = size.minDimension / 2f - 1.dp.toPx()
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color = color.copy(alpha = 0.14f), radius = r, center = c)
        drawCircle(color = color, radius = r, center = c, style = Stroke(width = 1.8.dp.toPx()))
        val path = Path().apply {
            moveTo(c.x - r * 0.42f, c.y + r * 0.02f)
            lineTo(c.x - r * 0.10f, c.y + r * 0.34f)
            lineTo(c.x + r * 0.44f, c.y - r * 0.30f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Custom hardware precision calibration fader (415 Hz – 465 Hz) with center 440 Hz reference tick.
 */
@Composable
fun StudioCalibrationSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    val fraction = ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start))
        .coerceIn(0f, 1f)
    val centerFraction = ((440f - valueRange.start) / (valueRange.endInclusive - valueRange.start))
        .coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(valueRange) {
                detectTapGestures { offset ->
                    val f = (offset.x / widthPx).coerceIn(0f, 1f)
                    val raw = valueRange.start + f * (valueRange.endInclusive - valueRange.start)
                    onValueChange(raw.roundToInt().toFloat())
                }
            }
            .pointerInput(valueRange) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val f = (change.position.x / widthPx).coerceIn(0f, 1f)
                    val raw = valueRange.start + f * (valueRange.endInclusive - valueRange.start)
                    onValueChange(raw.roundToInt().toFloat())
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = 14.dp.toPx()
            val trackStart = pad
            val trackEnd = size.width - pad
            val trackWidth = (trackEnd - trackStart).coerceAtLeast(1f)
            val cy = size.height / 2f

            // Subtle hairline tick marks along range
            val totalTicks = 25
            for (i in 0..totalTicks) {
                val tx = trackStart + (i.toFloat() / totalTicks) * trackWidth
                val isCenter = i == totalTicks / 2
                val tickH = if (isCenter) 14.dp.toPx() else if (i % 5 == 0) 9.dp.toPx() else 5.dp.toPx()
                drawLine(
                    color = if (isCenter) StudioColors.ElectricEmerald.copy(alpha = 0.65f) else StudioColors.HairlineBorder,
                    start = Offset(tx, cy - tickH / 2f),
                    end = Offset(tx, cy + tickH / 2f),
                    strokeWidth = if (isCenter) 1.5.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Base track
            drawLine(
                color = StudioColors.InteractiveSurfaceHi,
                start = Offset(trackStart, cy),
                end = Offset(trackEnd, cy),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Active span from 440 Hz reference to current value
            val refX = trackStart + centerFraction * trackWidth
            val thumbX = trackStart + fraction * trackWidth
            drawLine(
                color = StudioColors.ElectricEmerald,
                start = Offset(minOf(refX, thumbX), cy),
                end = Offset(maxOf(refX, thumbX), cy),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Thumb glow + machined dial
            drawCircle(
                color = StudioColors.ElectricEmerald.copy(alpha = 0.24f),
                radius = 15.dp.toPx(),
                center = Offset(thumbX, cy)
            )
            drawCircle(
                color = StudioColors.ObsidianBase,
                radius = 11.dp.toPx(),
                center = Offset(thumbX, cy)
            )
            drawCircle(
                color = StudioColors.ElectricEmerald,
                radius = 10.dp.toPx(),
                center = Offset(thumbX, cy),
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = StudioColors.TextPrimary,
                radius = 3.5.dp.toPx(),
                center = Offset(thumbX, cy)
            )
        }
    }
}
