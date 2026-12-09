package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.StudioColors
import com.example.ui.theme.StudioTypography
import com.example.ui.theme.pitchColorForCents
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Precision Oscilloscope Tuning Meter:
 * - Receding technical hairline grid fading smoothly toward edges
 * - Radial ambient glow shifting hue as pitch approaches target
 * - Vertical center target line + -50¢..+50¢ scale ticks + ♭ / ♯ symbols
 * - Smooth spring-animated circular pitch pointer with sharp bottom tip
 * - Expanding Electric Emerald lock ripple ring when locked in tune
 */
@Composable
fun PrecisionMeterCanvas(
    centsOffset: Float,
    hasSignal: Boolean,
    isInTuneLocked: Boolean,
    detectedNoteLabel: String,
    detectedHz: Double?,
    targetHz: Double?,
    lockPulseId: Int,
    modifier: Modifier = Modifier
) {
    val targetCents = if (!hasSignal) 0f else if (isInTuneLocked) 0f else centsOffset.coerceIn(-50f, 50f)

    // Critically damped spring animation for smooth, jitter-free pointer glide
    val animatedCents by animateFloatAsState(
        targetValue = targetCents,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = if (isInTuneLocked) Spring.StiffnessMedium else Spring.StiffnessLow
        ),
        label = "meter_cents_spring"
    )

    val rawAccent = pitchColorForCents(
        cents = animatedCents,
        hasSignal = hasSignal,
        isLocked = isInTuneLocked
    )
    val accentColor by animateColorAsState(
        targetValue = rawAccent,
        animationSpec = tween(160),
        label = "meter_accent_color"
    )

    val ambientStrength by animateFloatAsState(
        targetValue = when {
            isInTuneLocked -> 1.0f
            hasSignal -> 0.72f
            else -> 0.16f
        },
        animationSpec = tween(260),
        label = "meter_ambient_strength"
    )

    // Expanding emerald ripple animation triggered on in-tune lock
    val rippleProgress = remember { Animatable(1f) }
    LaunchedEffect(lockPulseId) {
        if (lockPulseId > 0) {
            rippleProgress.snapTo(0f)
            rippleProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing)
            )
        }
    }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val pointerY = h * 0.48f
            val trackHalfWidth = (w * 0.37f).coerceAtLeast(100.dp.toPx())

            // 1. Subtle radial ambient glow behind the meter
            val glowColor = if (hasSignal) accentColor else StudioColors.ElectricEmerald
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowColor.copy(alpha = 0.20f * ambientStrength),
                        glowColor.copy(alpha = 0.06f * ambientStrength),
                        Color.Transparent
                    ),
                    center = Offset(cx, pointerY),
                    radius = w * 0.62f
                ),
                size = size
            )

            // 2. Receding technical oscilloscope grid fading softly toward edges
            val gridSpacing = 26.dp.toPx()
            val gridCols = (w / gridSpacing).toInt() + 2
            val gridRows = (h / gridSpacing).toInt() + 2

            for (c in -gridCols / 2..gridCols / 2) {
                val x = cx + c * gridSpacing
                if (x < 0f || x > w) continue
                val xNorm = abs(x - cx) / (w * 0.52f)
                val edgeFade = (1f - xNorm * xNorm).coerceIn(0f, 1f)
                if (edgeFade > 0.04f) {
                    drawLine(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.065f * edgeFade),
                                Color.White.copy(alpha = 0.065f * edgeFade),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = h
                        ),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }

            for (r in 0..gridRows) {
                val y = r * gridSpacing
                if (y > h) continue
                val yNorm = abs(y - pointerY) / (h * 0.58f)
                val edgeFade = (1f - yNorm * yNorm).coerceIn(0f, 1f)
                if (edgeFade > 0.04f) {
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.06f * edgeFade),
                                Color.White.copy(alpha = 0.06f * edgeFade),
                                Color.Transparent
                            ),
                            startX = 0f,
                            endX = w
                        ),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }

            // 3. Crisp vertical center target line (illuminates bright emerald on lock)
            val centerLineColor = if (isInTuneLocked) {
                StudioColors.ElectricEmerald
            } else if (hasSignal && abs(animatedCents) <= 3f) {
                StudioColors.ElectricEmerald.copy(alpha = 0.8f)
            } else {
                StudioColors.CenterLineIdle
            }

            if (isInTuneLocked) {
                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            StudioColors.ElectricEmerald.copy(alpha = 0.35f),
                            StudioColors.ElectricEmerald.copy(alpha = 0.35f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(cx, 0f),
                    end = Offset(cx, h),
                    strokeWidth = 6.dp.toPx()
                )
            }
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        centerLineColor,
                        centerLineColor,
                        Color.Transparent
                    )
                ),
                start = Offset(cx, 0f),
                end = Offset(cx, h),
                strokeWidth = if (isInTuneLocked) 1.8.dp.toPx() else 1.2.dp.toPx()
            )

            // 4. Precision horizontal scale tick marks from -50¢ to +50¢
            val scaleY = pointerY + 42.dp.toPx()
            for (centMark in -50..50 step 5) {
                val frac = centMark / 50f
                val tx = cx + frac * trackHalfWidth
                val isCenter = centMark == 0
                val isMajor = centMark % 25 == 0
                val tickHalfH = when {
                    isCenter -> 7.dp.toPx()
                    isMajor -> 5.dp.toPx()
                    else -> 2.8.dp.toPx()
                }
                val tickColor = when {
                    isCenter && isInTuneLocked -> StudioColors.ElectricEmerald
                    isCenter -> Color.White.copy(alpha = 0.5f)
                    isMajor -> Color.White.copy(alpha = 0.25f)
                    else -> Color.White.copy(alpha = 0.12f)
                }
                drawLine(
                    color = tickColor,
                    start = Offset(tx, scaleY - tickHalfH),
                    end = Offset(tx, scaleY + tickHalfH),
                    strokeWidth = if (isCenter || isMajor) 1.4.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Active pitch deviation bar connecting center to pointer along scale axis
            val pointerX = cx + (animatedCents / 50f) * trackHalfWidth
            if (hasSignal && abs(animatedCents) > 1.5f) {
                drawLine(
                    color = accentColor.copy(alpha = 0.72f),
                    start = Offset(cx, scaleY),
                    end = Offset(pointerX, scaleY),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // 5. Expanding emerald lock ripple ring
            val rp = rippleProgress.value
            if (rp < 0.99f) {
                val baseR = 26.dp.toPx()
                val rippleR = baseR + rp * 54.dp.toPx()
                val rippleAlpha = ((1f - rp) * 0.75f).coerceIn(0f, 1f)
                drawCircle(
                    color = StudioColors.ElectricEmerald.copy(alpha = rippleAlpha),
                    radius = rippleR,
                    center = Offset(cx, pointerY),
                    style = Stroke(width = (3.dp.toPx() * (1f - rp * 0.6f)))
                )
            }

            // 6. Dynamic Circular Glowing Pointer Bubble with sharp bottom pointer tip
            val bubbleRadius = 26.dp.toPx()
            val bubbleCenter = Offset(pointerX, pointerY)

            // Outer radial glow around pointer
            if (hasSignal) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (isInTuneLocked) 0.45f else 0.30f),
                            Color.Transparent
                        ),
                        center = bubbleCenter,
                        radius = bubbleRadius * 2.15f
                    ),
                    radius = bubbleRadius * 2.15f,
                    center = bubbleCenter
                )
            }

            // Build unified teardrop/circle+bottom-pointer contour path
            val pointerPath = buildPointerBubblePath(
                center = bubbleCenter,
                radius = bubbleRadius,
                tipDrop = 7.dp.toPx()
            )

            // Interior matte fill
            drawPath(
                path = pointerPath,
                color = if (isInTuneLocked) {
                    Color(0xFF0B241B)
                } else {
                    StudioColors.ElevatedPanel.copy(alpha = 0.94f)
                }
            )

            // Crisp luminous border stroke
            drawPath(
                path = pointerPath,
                color = accentColor,
                style = Stroke(
                    width = if (isInTuneLocked) 2.8.dp.toPx() else 2.2.dp.toPx(),
                    join = StrokeJoin.Round,
                    cap = StrokeCap.Round
                )
            )
        }

        // Flat (♭) and Sharp (♯) edge indicators
        val flatLit = hasSignal && animatedCents < -3f
        val sharpLit = hasSignal && animatedCents > 3f

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .align(Alignment.Center)
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "♭",
                color = if (flatLit) accentColor else StudioColors.TextMuted,
                fontSize = 26.sp,
                fontWeight = FontWeight.Normal
            )
            Text(
                text = "♯",
                color = if (sharpLit) accentColor else StudioColors.TextMuted,
                fontSize = 24.sp,
                fontWeight = FontWeight.Normal
            )
        }

        // Note letter centered inside the moving pointer bubble
        Box(
            modifier = Modifier
                .fillMaxSize()
        ) {
            androidx.compose.foundation.layout.BoxWithConstraints(
                modifier = Modifier.fillMaxSize()
            ) {
                val trackHalfDp = (maxWidth * 0.37f).coerceAtLeast(100.dp)
                val offsetX = trackHalfDp * (animatedCents / 50f)
                val bubbleCenterY = maxHeight * 0.48f

                if (hasSignal && detectedNoteLabel.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(x = offsetX, y = (bubbleCenterY - 24.dp).coerceAtLeast(0.dp))
                            .size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val noteFontSize = when {
                            detectedNoteLabel.length >= 4 -> 12.sp
                            detectedNoteLabel.length == 3 -> 14.sp
                            detectedNoteLabel.length == 2 -> 16.sp
                            else -> 20.sp
                        }
                        Text(
                            text = detectedNoteLabel,
                            color = if (isInTuneLocked) StudioColors.ElectricEmerald else StudioColors.TextPrimary,
                            fontSize = noteFontSize,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Subtle tabular monospace cents & Hz telemetry readout at bottom of meter
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val centsText = if (!hasSignal) {
                "— ¢"
            } else {
                val rounded = if (isInTuneLocked) 0 else animatedCents.roundToInt()
                when {
                    rounded > 0 -> "+${rounded}¢"
                    rounded < 0 -> "${rounded}¢"
                    else -> "0¢"
                }
            }
            val hzText = if (detectedHz != null && hasSignal) {
                String.format(Locale.US, "%.1f Hz", detectedHz)
            } else if (targetHz != null) {
                String.format(Locale.US, "Target %.1f Hz", targetHz)
            } else {
                "0.0 Hz"
            }

            Text(
                text = centsText,
                style = StudioTypography.MonoReadout,
                color = if (hasSignal) accentColor else StudioColors.TextMuted
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(12.dp)
                    .background(StudioColors.HairlineBorder)
            )
            Text(
                text = hzText,
                style = StudioTypography.MonoReadout,
                color = if (hasSignal) StudioColors.TextSecondary else StudioColors.TextMuted
            )
        }
    }
}

private fun buildPointerBubblePath(
    center: Offset,
    radius: Float,
    tipDrop: Float
): Path {
    val path = Path()
    val steps = 48
    val startAngleDeg = 104.0
    val sweepDeg = 332.0
    for (i in 0..steps) {
        val deg = startAngleDeg + (sweepDeg * i / steps)
        val rad = Math.toRadians(deg)
        val x = center.x + (radius * cos(rad)).toFloat()
        val y = center.y + (radius * sin(rad)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    // Sharp bottom pointer tip
    path.lineTo(center.x, center.y + radius + tipDrop)
    path.close()
    return path
}

/**
 * Minimalist studio-grade Chromatic Readout Panel (replaces headstock in Chromatic mode).
 * Displays oversized Note + Octave, Live Hz vs Target Hz, strobe cents bar, and pitch stability waveform trail.
 */
@Composable
fun ChromaticPrecisionPanel(
    noteName: String,
    octave: Int?,
    centsOffset: Float,
    hasSignal: Boolean,
    isInTuneLocked: Boolean,
    detectedHz: Double?,
    targetHz: Double?,
    centsHistory: List<Float>,
    modifier: Modifier = Modifier
) {
    val accentColor by animateColorAsState(
        targetValue = pitchColorForCents(centsOffset, hasSignal, isInTuneLocked),
        animationSpec = tween(160),
        label = "chromatic_accent"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Oversized centered Note + Octave panel
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(StudioColors.ElevatedPanel)
                .border(
                    width = 1.dp,
                    color = if (isInTuneLocked) StudioColors.ElectricEmerald.copy(alpha = 0.45f) else StudioColors.HairlineBorder,
                    shape = RoundedCornerShape(20.dp)
                )
                .padding(vertical = 22.dp, horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = if (hasSignal && noteName.isNotEmpty()) noteName else "—",
                        fontSize = 68.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-2).sp,
                        color = if (hasSignal) accentColor else StudioColors.TextMuted
                    )
                    if (hasSignal && octave != null) {
                        Text(
                            text = octave.toString(),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            color = StudioColors.TextSecondary,
                            modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Live Hz vs Target Hz comparison row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChromaticTelemetryCell(
                        label = "DETECTED",
                        value = if (hasSignal && detectedHz != null) {
                            String.format(Locale.US, "%.2f Hz", detectedHz)
                        } else {
                            "— Hz"
                        },
                        valueColor = if (hasSignal) StudioColors.TextPrimary else StudioColors.TextMuted
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(28.dp)
                            .background(StudioColors.HairlineBorder)
                    )
                    ChromaticTelemetryCell(
                        label = "TARGET",
                        value = if (hasSignal && targetHz != null) {
                            String.format(Locale.US, "%.2f Hz", targetHz)
                        } else {
                            "— Hz"
                        },
                        valueColor = if (hasSignal) accentColor else StudioColors.TextMuted
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(28.dp)
                            .background(StudioColors.HairlineBorder)
                    )
                    ChromaticTelemetryCell(
                        label = "OFFSET",
                        value = if (hasSignal) {
                            val r = if (isInTuneLocked) 0 else centsOffset.roundToInt()
                            if (r > 0) "+${r}¢" else "${r}¢"
                        } else {
                            "0¢"
                        },
                        valueColor = if (hasSignal) accentColor else StudioColors.TextMuted
                    )
                }
            }
        }

        // Precision Strobe / Segmented Cents Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(StudioColors.ElevatedPanel)
                .border(1.dp, StudioColors.HairlineBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val segments = 21
                val gap = 3.dp.toPx()
                val segW = (size.width - gap * (segments - 1)) / segments
                val segH = size.height
                val centerIdx = segments / 2
                val activeIdx = if (hasSignal) {
                    val norm = (centsOffset.coerceIn(-50f, 50f) / 50f)
                    (centerIdx + (norm * centerIdx).roundToInt()).coerceIn(0, segments - 1)
                } else {
                    -1
                }

                for (i in 0 until segments) {
                    val x = i * (segW + gap)
                    val isCenter = i == centerIdx
                    val isLit = if (!hasSignal) {
                        false
                    } else if (isInTuneLocked) {
                        i in (centerIdx - 1)..(centerIdx + 1)
                    } else {
                        (i in minOf(centerIdx, activeIdx)..maxOf(centerIdx, activeIdx))
                    }

                    val segColor = when {
                        isLit && isCenter -> StudioColors.ElectricEmerald
                        isLit -> accentColor
                        isCenter -> Color.White.copy(alpha = 0.22f)
                        else -> StudioColors.InteractiveSurface
                    }

                    drawRoundRect(
                        color = segColor,
                        topLeft = Offset(x, 0f),
                        size = Size(segW, segH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                }
            }
        }

        // Live Pitch-Stability Waveform Trail
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(StudioColors.ElevatedPanel)
                .border(1.dp, StudioColors.HairlineBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(
                text = "PITCH STABILITY TRAIL",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp,
                color = StudioColors.TextMuted,
                modifier = Modifier.align(Alignment.TopStart)
            )
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 14.dp)
            ) {
                val w = size.width
                val h = size.height
                val midY = h / 2f

                // In-tune ±3¢ tolerance band
                val bandHalfH = (3f / 50f) * (h * 0.45f)
                drawRect(
                    color = StudioColors.ElectricEmerald.copy(alpha = 0.08f),
                    topLeft = Offset(0f, midY - bandHalfH),
                    size = Size(w, bandHalfH * 2f)
                )

                // Zero center line
                drawLine(
                    color = StudioColors.HairlineBorder,
                    start = Offset(0f, midY),
                    end = Offset(w, midY),
                    strokeWidth = 1.dp.toPx()
                )

                if (centsHistory.size >= 2) {
                    val maxPoints = 48
                    val stepX = w / (maxPoints - 1).coerceAtLeast(1)
                    val offsetCount = (maxPoints - centsHistory.size).coerceAtLeast(0)

                    val trailPath = Path()
                    centsHistory.forEachIndexed { idx, c ->
                        val px = (offsetCount + idx) * stepX
                        val py = midY - (c.coerceIn(-50f, 50f) / 50f) * (h * 0.44f)
                        if (idx == 0) trailPath.moveTo(px, py) else trailPath.lineTo(px, py)
                    }

                    drawPath(
                        path = trailPath,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.12f),
                                accentColor.copy(alpha = 0.65f),
                                accentColor
                            )
                        ),
                        style = Stroke(
                            width = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    // Leading bright dot
                    val lastC = centsHistory.last()
                    val lastX = (offsetCount + centsHistory.lastIndex) * stepX
                    val lastY = midY - (lastC.coerceIn(-50f, 50f) / 50f) * (h * 0.44f)
                    drawCircle(
                        color = accentColor.copy(alpha = 0.35f),
                        radius = 6.dp.toPx(),
                        center = Offset(lastX, lastY)
                    )
                    drawCircle(
                        color = accentColor,
                        radius = 3.dp.toPx(),
                        center = Offset(lastX, lastY)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChromaticTelemetryCell(
    label: String,
    value: String,
    valueColor: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.sp,
            color = StudioColors.TextMuted
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            style = StudioTypography.MonoReadout,
            color = valueColor
        )
    }
}
