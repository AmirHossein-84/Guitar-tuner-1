package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import com.example.model.HeadstockStyle
import com.example.model.InstrumentType
import com.example.model.NoteNamingMode
import com.example.model.StringNote
import com.example.model.TuningPreset
import com.example.model.WoodFinish
import com.example.ui.theme.StudioColors
import com.example.ui.theme.WoodPalette
import com.example.ui.theme.pitchColorForCents
import com.example.ui.theme.woodPaletteFor
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.sin

private enum class HeadstockLayoutKind {
    THREE_PLUS_THREE,
    SIX_IN_LINE,
    FOUR_IN_LINE,
    TWO_PLUS_TWO,
    BANJO_FIVE
}

private data class StringPegSpec(
    val stringIndex: Int,
    val postNormalized: Offset,
    val nutXNormalized: Float,
    val pegSide: Int, // -1 = left, +1 = right
    val gaugeMultiplier: Float
)

/**
 * Procedural Vector Instrument Headstock + Interactive Satin-Anodized Peg Buttons.
 * Supports 3+3 Acoustic, 6-in-Line Electric, 4-in-Line Bass, 2+2 Ukulele/Violin/Mandolin,
 * and 5-String Banjo, plus Left-Handed mirroring, wood finishes, and live vibrating string physics.
 */
@Composable
fun HeadstockInteractivePanel(
    preset: TuningPreset,
    headstockStyle: HeadstockStyle,
    woodFinish: WoodFinish,
    isLeftHanded: Boolean,
    noteNamingMode: NoteNamingMode,
    activeStringIndex: Int?,
    tunedStringIndices: Set<Int>,
    centsOffset: Float,
    hasSignal: Boolean,
    isInTuneLocked: Boolean,
    vibrationEnergy: Float,
    onStringButtonClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val layoutKind = resolveLayoutKind(preset, headstockStyle)
    val palette = woodPaletteFor(woodFinish)
    val activeColor by animateColorAsState(
        targetValue = pitchColorForCents(centsOffset, hasSignal, isInTuneLocked),
        animationSpec = tween(160),
        label = "headstock_active_color"
    )

    // Continuous smooth oscillator phase for live vibrating string wave
    val infiniteTransition = rememberInfiniteTransition(label = "string_vibration")
    val vibrationPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 120, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "string_vib_phase"
    )

    // Compute button lists (top-to-bottom) for left and right sides
    val strings = preset.strings
    val (rawLeftIndices, rawRightIndices) = buttonMappingFor(layoutKind, strings.size)
    val leftIndices = if (isLeftHanded) rawRightIndices else rawLeftIndices
    val rightIndices = if (isLeftHanded) rawLeftIndices else rawRightIndices

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
    ) {
        val compact = maxHeight < 340.dp
        val buttonSize = when {
            maxOf(leftIndices.size, rightIndices.size) >= 6 && compact -> 44.dp
            maxOf(leftIndices.size, rightIndices.size) >= 6 -> 48.dp
            else -> 52.dp
        }

        // Procedural Vector Headstock Canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
        ) {
            val scaleX = if (isLeftHanded) -1f else 1f
            scale(scaleX = scaleX, scaleY = 1f, pivot = Offset(size.width / 2f, size.height / 2f)) {
                drawProceduralHeadstock(
                    kind = layoutKind,
                    palette = palette,
                    stringCount = strings.size.coerceAtLeast(4),
                    activeStringIndex = activeStringIndex,
                    tunedIndices = tunedStringIndices,
                    activeColor = activeColor,
                    vibrationPhase = vibrationPhase,
                    vibrationEnergy = vibrationEnergy
                )
            }
        }

        // Left-side interactive string note buttons
        if (leftIndices.isNotEmpty()) {
            val isSixInline = layoutKind == HeadstockLayoutKind.SIX_IN_LINE
            val isFourInline = layoutKind == HeadstockLayoutKind.FOUR_IN_LINE
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .padding(
                        start = 4.dp,
                        top = when {
                            isSixInline -> 8.dp
                            isFourInline -> 24.dp
                            else -> 26.dp
                        },
                        bottom = when {
                            isSixInline -> 56.dp
                            isFourInline -> 78.dp
                            else -> 88.dp
                        }
                    ),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                leftIndices.forEach { stringIdx ->
                    val note = strings.getOrNull(stringIdx) ?: return@forEach
                    val isSelected = activeStringIndex == stringIdx
                    val isTuned = stringIdx in tunedStringIndices
                    val btnAccent = if (isSelected) activeColor else StudioColors.ElectricEmerald
                    StringNoteButton(
                        noteLabel = note.letterName(noteNamingMode),
                        isSelected = isSelected,
                        isTuned = isTuned,
                        accentColor = btnAccent,
                        onClick = { onStringButtonClick(stringIdx) },
                        size = buttonSize,
                        testTagName = "string_btn_$stringIdx"
                    )
                }
            }
        }

        // Right-side interactive string note buttons
        if (rightIndices.isNotEmpty()) {
            val isBanjo = layoutKind == HeadstockLayoutKind.BANJO_FIVE
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(
                        end = 4.dp,
                        top = if (isBanjo) 26.dp else 26.dp,
                        bottom = if (isBanjo) 136.dp else 88.dp
                    ),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                rightIndices.forEach { stringIdx ->
                    val note = strings.getOrNull(stringIdx) ?: return@forEach
                    val isSelected = activeStringIndex == stringIdx
                    val isTuned = stringIdx in tunedStringIndices
                    val btnAccent = if (isSelected) activeColor else StudioColors.ElectricEmerald
                    StringNoteButton(
                        noteLabel = note.letterName(noteNamingMode),
                        isSelected = isSelected,
                        isTuned = isTuned,
                        accentColor = btnAccent,
                        onClick = { onStringButtonClick(stringIdx) },
                        size = buttonSize,
                        testTagName = "string_btn_$stringIdx"
                    )
                }
            }
        }
    }
}

private fun resolveLayoutKind(
    preset: TuningPreset,
    guitarStyle: HeadstockStyle
): HeadstockLayoutKind {
    return when {
        preset.instrument == InstrumentType.BASS -> HeadstockLayoutKind.FOUR_IN_LINE
        preset.instrument == InstrumentType.BANJO || preset.strings.size == 5 -> HeadstockLayoutKind.BANJO_FIVE
        preset.strings.size == 4 -> HeadstockLayoutKind.TWO_PLUS_TWO
        guitarStyle == HeadstockStyle.SIX_IN_LINE -> HeadstockLayoutKind.SIX_IN_LINE
        else -> HeadstockLayoutKind.THREE_PLUS_THREE
    }
}

/**
 * Maps string indices (0 = lowest/leftmost string on nut .. N-1 = highest/rightmost)
 * to (Left Column top-to-bottom, Right Column top-to-bottom).
 */
private fun buttonMappingFor(kind: HeadstockLayoutKind, count: Int): Pair<List<Int>, List<Int>> {
    return when (kind) {
        HeadstockLayoutKind.THREE_PLUS_THREE -> {
            // Left top-to-bottom: 4th(D3=2), 5th(A2=1), 6th(E2=0)
            // Right top-to-bottom: 3rd(G3=3), 2nd(B3=4), 1st(E4=5)
            listOf(2, 1, 0).filter { it < count } to listOf(3, 4, 5).filter { it < count }
        }

        HeadstockLayoutKind.SIX_IN_LINE -> {
            // Left top-to-bottom: High E4(5), B3(4), G3(3), D3(2), A2(1), Low E2(0)
            listOf(5, 4, 3, 2, 1, 0).filter { it < count } to emptyList()
        }

        HeadstockLayoutKind.FOUR_IN_LINE -> {
            // Bass 4-in-line left top-to-bottom: G2(3), D2(2), A1(1), E1(0)
            listOf(3, 2, 1, 0).filter { it < count } to emptyList()
        }

        HeadstockLayoutKind.TWO_PLUS_TWO -> {
            // Left top-to-bottom: 2nd-from-left(1), leftmost(0)
            // Right top-to-bottom: 3rd(2), rightmost(3)
            listOf(1, 0).filter { it < count } to listOf(2, 3).filter { it < count }
        }

        HeadstockLayoutKind.BANJO_FIVE -> {
            // 5-string banjo: strings = [0:G4 drone, 1:D3, 2:G3, 3:B3, 4:D4]
            // Left top-to-bottom: G3(2), D3(1), G4 drone(0 lower-left neck peg)
            // Right top-to-bottom: B3(3), D4(4)
            listOf(2, 1, 0).filter { it < count } to listOf(3, 4).filter { it < count }
        }
    }
}

private fun DrawScope.drawProceduralHeadstock(
    kind: HeadstockLayoutKind,
    palette: WoodPalette,
    stringCount: Int,
    activeStringIndex: Int?,
    tunedIndices: Set<Int>,
    activeColor: Color,
    vibrationPhase: Float,
    vibrationEnergy: Float
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.50f
    // Proportional headstock width so buttons on left/right have generous breathing room
    val hsW = (w * 0.44f).coerceAtMost(h * 0.48f)
    val nutY = h * 0.80f
    val neckHalfW = hsW * 0.36f

    // 1. Draw Fretboard & Neck below the nut
    drawFretboardAndNut(
        cx = cx,
        nutY = nutY,
        bottomY = h,
        neckHalfW = neckHalfW,
        palette = palette
    )

    // 2. Build Headstock Contour + Peg Specs for each instrument type
    val (headstockPath, specs, hasBinding, hasTrussCover, hasStringTree) = when (kind) {
        HeadstockLayoutKind.THREE_PLUS_THREE -> buildThreePlusThreeGeometry(cx, hsW, h, nutY, neckHalfW)
        HeadstockLayoutKind.SIX_IN_LINE -> buildSixInLineGeometry(cx, hsW, h, nutY, neckHalfW)
        HeadstockLayoutKind.FOUR_IN_LINE -> buildFourInLineBassGeometry(cx, hsW, h, nutY, neckHalfW)
        HeadstockLayoutKind.TWO_PLUS_TWO -> buildTwoPlusTwoGeometry(cx, hsW, h, nutY, neckHalfW)
        HeadstockLayoutKind.BANJO_FIVE -> buildBanjoFiveGeometry(cx, hsW, h, nutY, neckHalfW)
    }

    // 3. Draw Tuning Peg Hardware (behind headstock edges)
    specs.forEach { spec ->
        val isHighlighted = activeStringIndex == spec.stringIndex
        val isTuned = spec.stringIndex in tunedIndices
        drawChromeTuningKey(
            post = spec.postNormalized,
            side = spec.pegSide,
            scale = hsW / 160f,
            isBass = kind == HeadstockLayoutKind.FOUR_IN_LINE,
            isHighlighted = isHighlighted,
            highlightColor = if (isHighlighted) activeColor else if (isTuned) StudioColors.ElectricEmerald else Color.Transparent
        )
    }

    // 4. Headstock Drop Shadow + Wood Body + Grain + Edge Highlight + Optional Cream Binding
    // Subtle dark cast shadow
    drawPath(
        path = headstockPath,
        color = Color.Black.copy(alpha = 0.52f),
        style = Stroke(width = 6.dp.toPx(), join = StrokeJoin.Round)
    )

    // Rich directional wood fill
    drawPath(
        path = headstockPath,
        brush = Brush.linearGradient(
            colors = listOf(palette.light, palette.mid, palette.dark),
            start = Offset(cx - hsW * 0.55f, h * 0.05f),
            end = Offset(cx + hsW * 0.55f, nutY)
        )
    )

    // Procedural organic wood grain lines clipped cleanly inside the headstock contour
    clipPath(headstockPath) {
        val grainLines = 15
        for (i in 0 until grainLines) {
            val frac = (i + 0.5f) / grainLines
            val baseX = (cx - hsW * 0.62f) + frac * (hsW * 1.24f)
            val grainPath = Path().apply {
                moveTo(baseX, h * 0.02f)
                val wave1 = sin(i * 1.7f) * hsW * 0.045f
                val wave2 = sin(i * 2.3f + 1.1f) * hsW * 0.035f
                cubicTo(
                    baseX + wave1, h * 0.30f,
                    baseX - wave2, h * 0.58f,
                    baseX + wave1 * 0.5f, nutY + 6.dp.toPx()
                )
            }
            drawPath(
                path = grainPath,
                color = palette.grain,
                style = Stroke(width = (1.2f + (i % 3) * 0.6f).dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Subtle curved studio specular sheen across the wood face
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Black.copy(alpha = 0.24f),
                    Color.White.copy(alpha = 0.09f),
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.28f)
                ),
                startX = cx - hsW * 0.6f,
                endX = cx + hsW * 0.6f
            ),
            topLeft = Offset(cx - hsW * 0.65f, 0f),
            size = Size(hsW * 1.3f, nutY + 10.dp.toPx())
        )
    }

    // Optional vintage cream binding (acoustic 3+3 & 2+2 & banjo)
    if (hasBinding) {
        drawPath(
            path = headstockPath,
            color = palette.binding.copy(alpha = 0.88f),
            style = Stroke(width = 2.2.dp.toPx(), join = StrokeJoin.Round)
        )
    } else {
        // Subtle chamfer edge highlight on electric maple/ebony headstock
        drawPath(
            path = headstockPath,
            color = Color.White.copy(alpha = 0.18f),
            style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Round)
        )
    }

    // 5. Optional Truss Rod Cover (3+3 Acoustic)
    if (hasTrussCover) {
        val coverW = hsW * 0.28f
        val coverTop = nutY - h * 0.20f
        val coverBottom = nutY - 3.dp.toPx()
        val coverPath = Path().apply {
            moveTo(cx, coverTop)
            cubicTo(
                cx + coverW * 0.68f, coverTop + (coverBottom - coverTop) * 0.12f,
                cx + coverW * 0.56f, coverBottom - (coverBottom - coverTop) * 0.18f,
                cx + coverW * 0.34f, coverBottom
            )
            lineTo(cx - coverW * 0.34f, coverBottom)
            cubicTo(
                cx - coverW * 0.56f, coverBottom - (coverBottom - coverTop) * 0.18f,
                cx - coverW * 0.68f, coverTop + (coverBottom - coverTop) * 0.12f,
                cx, coverTop
            )
            close()
        }
        drawPath(coverPath, color = palette.trussCover)
        drawPath(
            coverPath,
            color = Color.White.copy(alpha = 0.14f),
            style = Stroke(width = 0.9.dp.toPx())
        )
        // Two tiny chrome mounting screws
        drawCircle(Color(0xFFC4CCD6), radius = 1.8.dp.toPx(), center = Offset(cx, coverTop + 7.dp.toPx()))
        drawCircle(Color(0xFFC4CCD6), radius = 1.8.dp.toPx(), center = Offset(cx, coverBottom - 6.dp.toPx()))
    }

    // 6. Draw Chrome Post Bushings & Capstans on top of headstock wood
    specs.forEach { spec ->
        val isHighlighted = activeStringIndex == spec.stringIndex
        drawChromeCapstanPost(
            post = spec.postNormalized,
            scale = hsW / 160f,
            isHighlighted = isHighlighted,
            highlightColor = activeColor
        )
    }

    // 7. Optional Metallic String Retainer / Tree (6-in-line Electric)
    if (hasStringTree) {
        val treeX = cx + neckHalfW * 0.38f
        val treeY = h * 0.37f
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFF0F4F8), Color(0xFF8B94A2), Color(0xFFE0E5EC))
            ),
            topLeft = Offset(treeX - 6.5.dp.toPx(), treeY - 3.dp.toPx()),
            size = Size(13.dp.toPx(), 6.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
        drawCircle(Color(0xFF2B303A), radius = 1.6.dp.toPx(), center = Offset(treeX, treeY))
    }

    // 8. Tensioned Metallic Strings + Live Vibrating Standing-Wave Animation
    specs.sortedBy { it.stringIndex }.forEach { spec ->
        val isActive = activeStringIndex == spec.stringIndex
        val isTuned = spec.stringIndex in tunedIndices
        val nutPos = Offset(spec.nutXNormalized, nutY)
        val bottomPos = Offset(spec.nutXNormalized, h)
        val postPos = spec.postNormalized

        val baseStroke = (1.15f + spec.gaugeMultiplier * 1.45f).dp.toPx()
        val stringColor = when {
            isActive -> activeColor
            isTuned -> StudioColors.ElectricEmerald.copy(alpha = 0.85f)
            spec.gaugeMultiplier > 0.55f -> Color(0xFFD6C7B2) // warm phosphor-bronze/nickel wound bass
            else -> Color(0xFFE4E8F0)                         // bright plain steel treble
        }

        // Glow halo on active string
        if (isActive) {
            drawTensionedString(
                bottom = bottomPos,
                nut = nutPos,
                post = postPos,
                color = activeColor.copy(alpha = 0.34f),
                strokeWidth = baseStroke + 5.dp.toPx(),
                vibrationAmp = vibrationEnergy * 4.5.dp.toPx(),
                vibrationPhase = vibrationPhase
            )
        }

        // Core crisp metallic string
        drawTensionedString(
            bottom = bottomPos,
            nut = nutPos,
            post = postPos,
            color = stringColor,
            strokeWidth = if (isActive) baseStroke * 1.25f else baseStroke,
            vibrationAmp = if (isActive) vibrationEnergy * 4.5.dp.toPx() else 0f,
            vibrationPhase = vibrationPhase
        )
    }

    // Re-draw nut top highlight slightly over string grooves for realism
    drawLine(
        color = Color.White.copy(alpha = 0.35f),
        start = Offset(cx - neckHalfW + 1.dp.toPx(), nutY - 2.dp.toPx()),
        end = Offset(cx + neckHalfW - 1.dp.toPx(), nutY - 2.dp.toPx()),
        strokeWidth = 1.dp.toPx()
    )
}

private fun DrawScope.drawTensionedString(
    bottom: Offset,
    nut: Offset,
    post: Offset,
    color: Color,
    strokeWidth: Float,
    vibrationAmp: Float,
    vibrationPhase: Float
) {
    if (vibrationAmp <= 0.25f) {
        drawLine(color = color, start = bottom, end = nut, strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawLine(color = color, start = nut, end = post, strokeWidth = strokeWidth, cap = StrokeCap.Round)
        return
    }

    // Segment 1: Fretboard (vibrates visibly with smooth standing-wave sine oscillation)
    val fretPath = Path().apply {
        val segs = 22
        for (i in 0..segs) {
            val t = i.toFloat() / segs
            val y = bottom.y + (nut.y - bottom.y) * t
            // Zero node pinned at the nut (t=1), fuller oscillation down the neck (t=0)
            val envelope = sin((1f - t) * PI * 0.72).toFloat()
            val wave = sin(vibrationPhase + t * 5.0f) * vibrationAmp * envelope
            val x = bottom.x + wave
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
    }
    drawPath(fretPath, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))

    // Segment 2: Nut to Tuning Post (subtle sympathetic resonance)
    val dx = post.x - nut.x
    val dy = post.y - nut.y
    val len = hypot(dx, dy).coerceAtLeast(1f)
    val nx = -dy / len
    val ny = dx / len
    val headPath = Path().apply {
        val segs = 20
        for (i in 0..segs) {
            val t = i.toFloat() / segs
            val envelope = sin(t * PI).toFloat()
            val wave = sin(vibrationPhase * 1.3f) * vibrationAmp * 0.45f * envelope
            val x = nut.x + dx * t + nx * wave
            val y = nut.y + dy * t + ny * wave
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
    }
    drawPath(headPath, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
}

private fun DrawScope.drawFretboardAndNut(
    cx: Float,
    nutY: Float,
    bottomY: Float,
    neckHalfW: Float,
    palette: WoodPalette
) {
    // Fretboard tapers slightly wider toward bottom
    val bottomHalfW = neckHalfW * 1.07f
    val boardPath = Path().apply {
        moveTo(cx - neckHalfW, nutY)
        lineTo(cx + neckHalfW, nutY)
        lineTo(cx + bottomHalfW, bottomY)
        lineTo(cx - bottomHalfW, bottomY)
        close()
    }
    drawPath(
        path = boardPath,
        brush = Brush.horizontalGradient(
            colors = listOf(palette.fretboardEdge, palette.fretboard, palette.fretboardEdge),
            startX = cx - bottomHalfW,
            endX = cx + bottomHalfW
        )
    )

    // Subtle fretboard edge binding
    drawLine(
        color = palette.binding.copy(alpha = 0.65f),
        start = Offset(cx - neckHalfW, nutY),
        end = Offset(cx - bottomHalfW, bottomY),
        strokeWidth = 1.6.dp.toPx()
    )
    drawLine(
        color = palette.binding.copy(alpha = 0.65f),
        start = Offset(cx + neckHalfW, nutY),
        end = Offset(cx + bottomHalfW, bottomY),
        strokeWidth = 1.6.dp.toPx()
    )

    // Silver-nickel fret wires
    val fretH = bottomY - nutY
    val fretOffsets = listOf(0.46f, 0.88f)
    fretOffsets.forEach { frac ->
        val fy = nutY + fretH * frac
        val halfW = neckHalfW + (bottomHalfW - neckHalfW) * frac
        drawLine(
            color = Color.Black.copy(alpha = 0.55f),
            start = Offset(cx - halfW, fy + 1.5.dp.toPx()),
            end = Offset(cx + halfW, fy + 1.5.dp.toPx()),
            strokeWidth = 2.dp.toPx()
        )
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0xFF9EA6B2), Color(0xFFF2F5FA), Color(0xFF9EA6B2)),
                startX = cx - halfW,
                endX = cx + halfW
            ),
            start = Offset(cx - halfW + 1.dp.toPx(), fy),
            end = Offset(cx + halfW - 1.dp.toPx(), fy),
            strokeWidth = 2.2.dp.toPx()
        )
    }

    // Bone / Ivory Nut
    val nutThickness = 6.dp.toPx()
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFFFFFF), palette.nut, Color(0xFFC8BEAA)),
            startY = nutY - nutThickness / 2f,
            endY = nutY + nutThickness / 2f
        ),
        topLeft = Offset(cx - neckHalfW - 0.5.dp.toPx(), nutY - nutThickness / 2f),
        size = Size(neckHalfW * 2f + 1.dp.toPx(), nutThickness),
        cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
    )
}

private fun DrawScope.drawChromeTuningKey(
    post: Offset,
    side: Int, // -1 left, +1 right
    scale: Float,
    isBass: Boolean,
    isHighlighted: Boolean,
    highlightColor: Color
) {
    val s = scale.coerceIn(0.7f, 1.35f)
    val shaftLen = (if (isBass) 22f else 18f) * s
    val btnW = (if (isBass) 25f else 20f) * s
    val btnH = (if (isBass) 32f else 26f) * s

    val shaftEnd = Offset(post.x + side * (16f * s + shaftLen), post.y)
    val shaftStart = Offset(post.x + side * 6f * s, post.y)

    // Metallic chrome stem
    drawLine(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFFFFFF), Color(0xFF9AA3B2), Color(0xFF3E444F)),
            startY = post.y - 4f * s,
            endY = post.y + 4f * s
        ),
        start = shaftStart,
        end = shaftEnd,
        strokeWidth = 6.5f * s,
        cap = StrokeCap.Butt
    )

    // Collar washer
    val collarX = post.x + side * (16f * s + shaftLen * 0.42f)
    drawLine(
        color = Color(0xFFE6EBF2),
        start = Offset(collarX, post.y - 5.5f * s),
        end = Offset(collarX, post.y + 5.5f * s),
        strokeWidth = 3f * s,
        cap = StrokeCap.Round
    )

    // Ergonomic sculpted kidney-bean / clover chrome tuning button
    val btnCenterX = shaftEnd.x + side * (btnW * 0.46f)
    val btnTopLeft = Offset(btnCenterX - btnW / 2f, post.y - btnH / 2f)

    if (isHighlighted && highlightColor != Color.Transparent) {
        drawRoundRect(
            color = highlightColor.copy(alpha = 0.28f),
            topLeft = btnTopLeft - Offset(3.dp.toPx(), 3.dp.toPx()),
            size = Size(btnW + 6.dp.toPx(), btnH + 6.dp.toPx()),
            cornerRadius = CornerRadius(btnW * 0.55f, btnW * 0.55f)
        )
    }

    // Drop shadow
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.48f),
        topLeft = btnTopLeft + Offset(0f, 2.dp.toPx()),
        size = Size(btnW, btnH),
        cornerRadius = CornerRadius(btnW * 0.46f, btnW * 0.46f)
    )

    // Rich 3D chrome specular gradient on tuning key
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF4F5663),
                Color(0xFFF6F9FC),
                Color(0xFFC5CDD8),
                Color(0xFF5D6574),
                Color(0xFFDDE3EC)
            ),
            startY = btnTopLeft.y,
            endY = btnTopLeft.y + btnH
        ),
        topLeft = btnTopLeft,
        size = Size(btnW, btnH),
        cornerRadius = CornerRadius(btnW * 0.46f, btnW * 0.46f)
    )

    // Crisp rim outline
    drawRoundRect(
        color = if (isHighlighted && highlightColor != Color.Transparent) {
            highlightColor
        } else {
            Color.White.copy(alpha = 0.35f)
        },
        topLeft = btnTopLeft,
        size = Size(btnW, btnH),
        cornerRadius = CornerRadius(btnW * 0.46f, btnW * 0.46f),
        style = Stroke(width = if (isHighlighted) 1.6.dp.toPx() else 0.9.dp.toPx())
    )
}

private fun DrawScope.drawChromeCapstanPost(
    post: Offset,
    scale: Float,
    isHighlighted: Boolean,
    highlightColor: Color
) {
    val s = scale.coerceIn(0.7f, 1.35f)
    val outerR = 10.5f * s
    val innerR = 5.4f * s

    if (isHighlighted) {
        drawCircle(
            color = highlightColor.copy(alpha = 0.32f),
            radius = outerR * 1.6f,
            center = post
        )
    }

    // Shadow under bushing
    drawCircle(
        color = Color.Black.copy(alpha = 0.45f),
        radius = outerR + 1.5f,
        center = post + Offset(0f, 1.5f)
    )

    // Outer metallic hex/round bushing ring
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFFFFF), Color(0xFFB3BCC9), Color(0xFF5A6270)),
            center = post - Offset(outerR * 0.28f, outerR * 0.28f),
            radius = outerR * 1.4f
        ),
        radius = outerR,
        center = post
    )

    // Inner recessed chrome well
    drawCircle(
        color = Color(0xFF313742),
        radius = innerR + 1.8f * s,
        center = post
    )

    // Capstan string post top
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFFFFF), Color(0xFFC2CAD6), Color(0xFF6B7382)),
            center = post - Offset(innerR * 0.3f, innerR * 0.3f),
            radius = innerR * 1.3f
        ),
        radius = innerR,
        center = post
    )

    // String slot notch across capstan
    drawLine(
        color = Color(0xFF232730),
        start = Offset(post.x - innerR * 0.65f, post.y),
        end = Offset(post.x + innerR * 0.65f, post.y),
        strokeWidth = 1.4f * s,
        cap = StrokeCap.Round
    )
}

private data class HeadstockGeometry(
    val path: Path,
    val pegs: List<StringPegSpec>,
    val hasBinding: Boolean,
    val hasTrussCover: Boolean,
    val hasStringTree: Boolean
)

private fun buildThreePlusThreeGeometry(
    cx: Float,
    hsW: Float,
    h: Float,
    nutY: Float,
    neckHalfW: Float
): HeadstockGeometry {
    val topY = h * 0.055f
    val topHalfW = hsW * 0.50f
    val midHalfW = hsW * 0.47f
    val shoulderY = nutY - h * 0.14f

    val path = Path().apply {
        moveTo(cx - neckHalfW, nutY)
        cubicTo(
            cx - neckHalfW * 1.05f, nutY - h * 0.07f,
            cx - midHalfW, shoulderY + h * 0.03f,
            cx - midHalfW, shoulderY
        )
        lineTo(cx - topHalfW, topY + h * 0.08f)
        // Sculpted open-book / luthier crown arch
        cubicTo(
            cx - topHalfW * 0.65f, topY + h * 0.05f,
            cx - topHalfW * 0.32f, topY,
            cx, topY
        )
        cubicTo(
            cx + topHalfW * 0.32f, topY,
            cx + topHalfW * 0.65f, topY + h * 0.05f,
            cx + topHalfW, topY + h * 0.08f
        )
        lineTo(cx + midHalfW, shoulderY)
        cubicTo(
            cx + midHalfW, shoulderY + h * 0.03f,
            cx + neckHalfW * 1.05f, nutY - h * 0.07f,
            cx + neckHalfW, nutY
        )
        close()
    }

    val nutXs = computeNutStringXs(cx, neckHalfW, 6)
    val postYs = listOf(h * 0.21f, h * 0.38f, h * 0.55f)
    val postXOffset = hsW * 0.34f

    // Mapping: Left (top->bot): D3(2), A2(1), E2(0); Right (top->bot): G3(3), B3(4), E4(5)
    val pegs = listOf(
        StringPegSpec(0, Offset(cx - postXOffset, postYs[2]), nutXs[0], -1, 1.0f),
        StringPegSpec(1, Offset(cx - postXOffset, postYs[1]), nutXs[1], -1, 0.82f),
        StringPegSpec(2, Offset(cx - postXOffset, postYs[0]), nutXs[2], -1, 0.64f),
        StringPegSpec(3, Offset(cx + postXOffset, postYs[0]), nutXs[3], +1, 0.45f),
        StringPegSpec(4, Offset(cx + postXOffset, postYs[1]), nutXs[4], +1, 0.26f),
        StringPegSpec(5, Offset(cx + postXOffset, postYs[2]), nutXs[5], +1, 0.10f)
    )

    return HeadstockGeometry(path, pegs, hasBinding = true, hasTrussCover = true, hasStringTree = false)
}

private fun buildSixInLineGeometry(
    cx: Float,
    hsW: Float,
    h: Float,
    nutY: Float,
    neckHalfW: Float
): HeadstockGeometry {
    // Contoured Strat/Fender-inspired 6-in-line headstock shifted slightly right to balance left buttons
    val topY = h * 0.045f
    val path = Path().apply {
        moveTo(cx - neckHalfW, nutY)
        // Lower-left chin flaring out to the diagonal peg line
        cubicTo(
            cx - neckHalfW * 1.1f, nutY - h * 0.07f,
            cx - hsW * 0.52f, nutY - h * 0.09f,
            cx - hsW * 0.52f, h * 0.66f
        )
        // Straight angled peg edge rising toward top-right crown
        lineTo(cx - hsW * 0.02f, topY + h * 0.09f)
        // Iconic rounded scroll nose at top-right
        cubicTo(
            cx + hsW * 0.14f, topY - h * 0.01f,
            cx + hsW * 0.58f, topY + h * 0.02f,
            cx + hsW * 0.56f, topY + h * 0.15f
        )
        // Graceful concave waist curving back down to treble nut edge
        cubicTo(
            cx + hsW * 0.54f, h * 0.27f,
            cx + hsW * 0.34f, h * 0.29f,
            cx + hsW * 0.35f, h * 0.46f
        )
        lineTo(cx + hsW * 0.38f, nutY - h * 0.11f)
        cubicTo(
            cx + hsW * 0.38f, nutY - h * 0.05f,
            cx + neckHalfW * 1.04f, nutY - h * 0.04f,
            cx + neckHalfW, nutY
        )
        close()
    }

    val nutXs = computeNutStringXs(cx, neckHalfW, 6)
    // 6 inline posts along the diagonal left face: index 5 (High E4) at top -> index 0 (Low E2) at bottom
    val pegs = (0 until 6).map { idx ->
        val slotFromTop = 5 - idx // 0 = top (E4), 5 = bottom (E2)
        val t = slotFromTop / 5f
        val postX = (cx + hsW * 0.08f) + t * (-hsW * 0.43f)
        val postY = (h * 0.165f) + t * (h * 0.485f)
        StringPegSpec(
            stringIndex = idx,
            postNormalized = Offset(postX, postY),
            nutXNormalized = nutXs[idx],
            pegSide = -1,
            gaugeMultiplier = (1f - idx / 5f)
        )
    }

    return HeadstockGeometry(path, pegs, hasBinding = false, hasTrussCover = false, hasStringTree = true)
}

private fun buildFourInLineBassGeometry(
    cx: Float,
    hsW: Float,
    h: Float,
    nutY: Float,
    neckHalfW: Float
): HeadstockGeometry {
    val topY = h * 0.05f
    val path = Path().apply {
        moveTo(cx - neckHalfW, nutY)
        cubicTo(
            cx - neckHalfW * 1.15f, nutY - h * 0.08f,
            cx - hsW * 0.54f, nutY - h * 0.10f,
            cx - hsW * 0.52f, h * 0.62f
        )
        lineTo(cx - hsW * 0.06f, topY + h * 0.10f)
        cubicTo(
            cx + hsW * 0.14f, topY - h * 0.01f,
            cx + hsW * 0.62f, topY + h * 0.04f,
            cx + hsW * 0.58f, topY + h * 0.19f
        )
        cubicTo(
            cx + hsW * 0.52f, h * 0.34f,
            cx + hsW * 0.32f, h * 0.34f,
            cx + hsW * 0.35f, h * 0.52f
        )
        lineTo(cx + hsW * 0.37f, nutY - h * 0.10f)
        lineTo(cx + neckHalfW, nutY)
        close()
    }

    val nutXs = computeNutStringXs(cx, neckHalfW, 4)
    val pegs = (0 until 4).map { idx ->
        val slotFromTop = 3 - idx // 0=top(G2), 3=bottom(E1)
        val t = slotFromTop / 3f
        val postX = (cx + hsW * 0.06f) + t * (-hsW * 0.40f)
        val postY = (h * 0.19f) + t * (h * 0.41f)
        StringPegSpec(
            stringIndex = idx,
            postNormalized = Offset(postX, postY),
            nutXNormalized = nutXs[idx],
            pegSide = -1,
            gaugeMultiplier = (1.15f - idx * 0.18f)
        )
    }

    return HeadstockGeometry(path, pegs, hasBinding = false, hasTrussCover = false, hasStringTree = false)
}

private fun buildTwoPlusTwoGeometry(
    cx: Float,
    hsW: Float,
    h: Float,
    nutY: Float,
    neckHalfW: Float
): HeadstockGeometry {
    val topY = h * 0.08f
    val topHalfW = hsW * 0.46f
    val midHalfW = hsW * 0.42f
    val shoulderY = nutY - h * 0.15f

    val path = Path().apply {
        moveTo(cx - neckHalfW, nutY)
        cubicTo(
            cx - neckHalfW, nutY - h * 0.07f,
            cx - midHalfW, shoulderY + h * 0.03f,
            cx - midHalfW, shoulderY
        )
        lineTo(cx - topHalfW, topY + h * 0.07f)
        quadraticTo(cx, topY - h * 0.02f, cx + topHalfW, topY + h * 0.07f)
        lineTo(cx + midHalfW, shoulderY)
        cubicTo(
            cx + midHalfW, shoulderY + h * 0.03f,
            cx + neckHalfW, nutY - h * 0.07f,
            cx + neckHalfW, nutY
        )
        close()
    }

    val nutXs = computeNutStringXs(cx, neckHalfW, 4)
    val postYs = listOf(h * 0.27f, h * 0.49f)
    val postXOffset = hsW * 0.29f

    val pegs = listOf(
        StringPegSpec(0, Offset(cx - postXOffset, postYs[1]), nutXs[0], -1, 0.72f),
        StringPegSpec(1, Offset(cx - postXOffset, postYs[0]), nutXs[1], -1, 0.56f),
        StringPegSpec(2, Offset(cx + postXOffset, postYs[0]), nutXs[2], +1, 0.36f),
        StringPegSpec(3, Offset(cx + postXOffset, postYs[1]), nutXs[3], +1, 0.18f)
    )

    return HeadstockGeometry(path, pegs, hasBinding = true, hasTrussCover = false, hasStringTree = false)
}

private fun buildBanjoFiveGeometry(
    cx: Float,
    hsW: Float,
    h: Float,
    nutY: Float,
    neckHalfW: Float
): HeadstockGeometry {
    val topY = h * 0.07f
    val topHalfW = hsW * 0.44f
    val waistHalfW = hsW * 0.34f
    val shoulderY = nutY - h * 0.16f

    // Fiddle-cut banjo paddle headstock
    val path = Path().apply {
        moveTo(cx - neckHalfW, nutY)
        lineTo(cx - waistHalfW, shoulderY)
        cubicTo(
            cx - topHalfW, h * 0.42f,
            cx - topHalfW, h * 0.22f,
            cx - topHalfW * 0.85f, topY + h * 0.06f
        )
        cubicTo(
            cx - topHalfW * 0.35f, topY,
            cx + topHalfW * 0.35f, topY,
            cx + topHalfW * 0.85f, topY + h * 0.06f
        )
        cubicTo(
            cx + topHalfW, h * 0.22f,
            cx + topHalfW, h * 0.42f,
            cx + waistHalfW, shoulderY
        )
        lineTo(cx + neckHalfW, nutY)
        close()
    }

    val nutXs = computeNutStringXs(cx, neckHalfW, 5)
    val postYs = listOf(h * 0.24f, h * 0.45f)
    val postXOffset = hsW * 0.26f

    // 5-string banjo: 0 = 5th drone peg on lower-left neck, 1..4 on 2+2 top headstock
    val pegs = listOf(
        StringPegSpec(0, Offset(cx - neckHalfW * 0.92f, nutY - h * 0.11f), nutXs[0], -1, 0.22f),
        StringPegSpec(1, Offset(cx - postXOffset, postYs[1]), nutXs[1], -1, 0.78f),
        StringPegSpec(2, Offset(cx - postXOffset, postYs[0]), nutXs[2], -1, 0.56f),
        StringPegSpec(3, Offset(cx + postXOffset, postYs[0]), nutXs[3], +1, 0.36f),
        StringPegSpec(4, Offset(cx + postXOffset, postYs[1]), nutXs[4], +1, 0.20f)
    )

    return HeadstockGeometry(path, pegs, hasBinding = true, hasTrussCover = false, hasStringTree = false)
}

private fun computeNutStringXs(cx: Float, neckHalfW: Float, count: Int): List<Float> {
    if (count <= 1) return listOf(cx)
    val spanHalf = neckHalfW * 0.76f
    val left = cx - spanHalf
    val step = (spanHalf * 2f) / (count - 1)
    return List(count) { i -> left + i * step }
}
