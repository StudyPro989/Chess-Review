package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.chess.model.CoachExpression
import com.example.ui.theme.CoachEyeDeep
import com.example.ui.theme.CoachEyeIris
import com.example.ui.theme.CoachHair
import com.example.ui.theme.CoachHairHighlight
import com.example.ui.theme.CoachHoodie
import com.example.ui.theme.CoachHoodieLight
import com.example.ui.theme.CoachMouthDark
import com.example.ui.theme.CoachSkin
import com.example.ui.theme.CoachSkinShadow
import com.example.ui.theme.CoachTongue
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.NeonCyan
import kotlinx.coroutines.delay

/**
 * 2D animated anime-style young male chess coach rendered on a transparent background.
 * Features dark hoodie with glowing blue chess-knight emblem, expressive eyes,
 * natural eye blinking, breathing idle animation, subtle head movement,
 * 7 expression states, and live speech lip-sync.
 */
@Composable
fun AnimeCoachCharacter(
    expression: CoachExpression,
    isSpeaking: Boolean,
    mouthOpenness: Float,
    modifier: Modifier = Modifier
) {
    // 1. Idle breathing & subtle head sway
    val infiniteTransition = rememberInfiniteTransition(label = "coach_idle")
    val breathOffset by infiniteTransition.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )
    val idleHeadSway by infiniteTransition.animateFloat(
        initialValue = -1.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "head_sway"
    )
    val emblemGlowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "emblem_glow"
    )

    // 2. Natural blinking coroutine
    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay((2700L..4800L).random())
            isBlinking = true
            delay(130L)
            isBlinking = false
            // Occasional double blink
            if ((0..4).random() == 0) {
                delay(160L)
                isBlinking = true
                delay(110L)
                isBlinking = false
            }
        }
    }

    // 3. Smooth expression & lip-sync state transitions
    val targetHeadTilt = when (expression) {
        CoachExpression.CONFUSED -> 6.5f
        CoachExpression.THINKING -> -4.5f
        CoachExpression.EXCITED -> -2.0f
        CoachExpression.DISAPPOINTED -> 3.0f
        else -> 0f
    } + idleHeadSway + if (isSpeaking) (mouthOpenness - 0.5f) * 2.2f else 0f

    val headTilt by animateFloatAsState(
        targetValue = targetHeadTilt,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 220f),
        label = "head_tilt"
    )

    val eyeOpenTarget = when {
        isBlinking -> 0.06f
        expression == CoachExpression.SURPRISED -> 1.18f
        expression == CoachExpression.EXCITED -> 1.12f
        expression == CoachExpression.DISAPPOINTED -> 0.74f
        expression == CoachExpression.THINKING -> 0.86f
        else -> 1.0f
    }
    val eyeOpen by animateFloatAsState(
        targetValue = eyeOpenTarget,
        animationSpec = tween(durationMillis = if (isBlinking) 75 else 200),
        label = "eye_open"
    )

    val browTiltTarget = when (expression) {
        CoachExpression.HAPPY -> -0.06f
        CoachExpression.EXCITED -> -0.12f
        CoachExpression.SURPRISED -> -0.18f
        CoachExpression.THINKING -> 0.08f
        CoachExpression.CONFUSED -> 0.16f
        CoachExpression.DISAPPOINTED -> 0.22f
        CoachExpression.NEUTRAL -> 0f
    }
    val browTilt by animateFloatAsState(
        targetValue = browTiltTarget,
        animationSpec = tween(260),
        label = "brow_tilt"
    )

    val animatedMouthOpen by animateFloatAsState(
        targetValue = if (isSpeaking) mouthOpenness.coerceIn(0.08f, 1f) else 0f,
        animationSpec = tween(durationMillis = 70),
        label = "mouth_open"
    )

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val unit = minOf(w, h)
            val cx = w / 2f
            val baseY = h * 0.56f + breathOffset * (unit / 320f)

            // Subtle translucent aura behind character
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        NeonCyan.copy(alpha = 0.14f),
                        ElectricPurple.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    center = Offset(cx, h * 0.45f),
                    radius = unit * 0.48f
                ),
                radius = unit * 0.48f,
                center = Offset(cx, h * 0.45f)
            )

            // TORSO & DARK HOODIE
            drawHoodieTorso(
                cx = cx,
                topY = baseY + unit * 0.07f,
                unit = unit,
                emblemGlow = emblemGlowAlpha
            )

            // HEAD & FACE (with tilt)
            val pivot = Offset(cx, baseY + unit * 0.04f)
            rotate(degrees = headTilt, pivot = pivot) {
                // Neck
                val neckW = unit * 0.125f
                val neckH = unit * 0.11f
                drawRoundRect(
                    color = CoachSkinShadow,
                    topLeft = Offset(cx - neckW / 2f, baseY - unit * 0.01f),
                    size = Size(neckW, neckH),
                    cornerRadius = CornerRadius(neckW * 0.35f)
                )

                // Back hair silhouette
                drawBackHair(cx = cx, headCenterY = baseY - unit * 0.155f, unit = unit)

                // Ears
                val earY = baseY - unit * 0.135f
                val earOffsetX = unit * 0.175f
                drawOval(
                    color = CoachSkinShadow,
                    topLeft = Offset(cx - earOffsetX - unit * 0.025f, earY - unit * 0.036f),
                    size = Size(unit * 0.045f, unit * 0.075f)
                )
                drawOval(
                    color = CoachSkinShadow,
                    topLeft = Offset(cx + earOffsetX - unit * 0.020f, earY - unit * 0.036f),
                    size = Size(unit * 0.045f, unit * 0.075f)
                )

                // Anime Face Shape
                val headCy = baseY - unit * 0.155f
                val facePath = Path().apply {
                    moveTo(cx - unit * 0.165f, headCy - unit * 0.07f)
                    quadraticTo(cx - unit * 0.175f, headCy + unit * 0.08f, cx - unit * 0.095f, headCy + unit * 0.155f)
                    quadraticTo(cx, headCy + unit * 0.195f, cx + unit * 0.095f, headCy + unit * 0.155f)
                    quadraticTo(cx + unit * 0.175f, headCy + unit * 0.08f, cx + unit * 0.165f, headCy - unit * 0.07f)
                    quadraticTo(cx + unit * 0.15f, headCy - unit * 0.195f, cx, headCy - unit * 0.20f)
                    quadraticTo(cx - unit * 0.15f, headCy - unit * 0.195f, cx - unit * 0.165f, headCy - unit * 0.07f)
                    close()
                }
                drawPath(
                    path = facePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(CoachSkin, CoachSkin, CoachSkinShadow.copy(alpha = 0.85f)),
                        startY = headCy - unit * 0.18f,
                        endY = headCy + unit * 0.20f
                    )
                )

                // Soft cheek warmth for happy/excited
                if (expression == CoachExpression.HAPPY || expression == CoachExpression.EXCITED) {
                    drawOval(
                        color = Color(0x38FF7A90),
                        topLeft = Offset(cx - unit * 0.125f, headCy + unit * 0.035f),
                        size = Size(unit * 0.06f, unit * 0.028f)
                    )
                    drawOval(
                        color = Color(0x38FF7A90),
                        topLeft = Offset(cx + unit * 0.065f, headCy + unit * 0.035f),
                        size = Size(unit * 0.06f, unit * 0.028f)
                    )
                }

                // Expressive Eyes
                val eyeY = headCy + unit * 0.005f
                val eyeSep = unit * 0.078f
                val glanceOffset = if (expression == CoachExpression.THINKING) unit * 0.012f else 0f

                drawAnimeEye(
                    center = Offset(cx - eyeSep, eyeY),
                    unit = unit,
                    openness = eyeOpen,
                    glanceX = glanceOffset,
                    isExcited = expression == CoachExpression.EXCITED || expression == CoachExpression.SURPRISED
                )
                drawAnimeEye(
                    center = Offset(cx + eyeSep, eyeY),
                    unit = unit,
                    openness = eyeOpen,
                    glanceX = glanceOffset,
                    isExcited = expression == CoachExpression.EXCITED || expression == CoachExpression.SURPRISED
                )

                // Eyebrows
                drawEyebrows(
                    cx = cx,
                    eyeY = eyeY,
                    eyeSep = eyeSep,
                    unit = unit,
                    browTilt = browTilt,
                    expression = expression
                )

                // Nose (clean anime line)
                drawLine(
                    color = CoachSkinShadow,
                    start = Offset(cx - unit * 0.004f, headCy + unit * 0.048f),
                    end = Offset(cx + unit * 0.008f, headCy + unit * 0.068f),
                    strokeWidth = unit * 0.009f,
                    cap = StrokeCap.Round
                )

                // Mouth (speech lip-sync + expression)
                drawAnimeMouth(
                    center = Offset(cx, headCy + unit * 0.112f),
                    unit = unit,
                    expression = expression,
                    isSpeaking = isSpeaking,
                    mouthOpen = animatedMouthOpen
                )

                // Front Hair Bangs & Cyan Rim Light
                drawFrontHair(cx = cx, headCy = headCy, unit = unit)
            }
        }
    }
}

private fun DrawScope.drawHoodieTorso(
    cx: Float,
    topY: Float,
    unit: Float,
    emblemGlow: Float
) {
    val shoulderW = unit * 0.62f
    val torsoBottom = size.height

    // Main hoodie body
    val bodyPath = Path().apply {
        moveTo(cx - unit * 0.11f, topY)
        cubicTo(
            cx - shoulderW * 0.42f, topY + unit * 0.02f,
            cx - shoulderW * 0.50f, topY + unit * 0.12f,
            cx - shoulderW * 0.48f, torsoBottom
        )
        lineTo(cx + shoulderW * 0.48f, torsoBottom)
        cubicTo(
            cx + shoulderW * 0.50f, topY + unit * 0.12f,
            cx + shoulderW * 0.42f, topY + unit * 0.02f,
            cx + unit * 0.11f, topY
        )
        close()
    }
    drawPath(
        path = bodyPath,
        brush = Brush.verticalGradient(
            colors = listOf(CoachHoodieLight, CoachHoodie, Color(0xFF0A0E1C)),
            startY = topY,
            endY = torsoBottom
        )
    )

    // Raised hoodie collar & hood fold
    val collarPath = Path().apply {
        moveTo(cx - unit * 0.145f, topY - unit * 0.015f)
        quadraticTo(cx - unit * 0.17f, topY + unit * 0.09f, cx, topY + unit * 0.11f)
        quadraticTo(cx + unit * 0.17f, topY + unit * 0.09f, cx + unit * 0.145f, topY - unit * 0.015f)
        quadraticTo(cx + unit * 0.09f, topY + unit * 0.04f, cx, topY + unit * 0.055f)
        quadraticTo(cx - unit * 0.09f, topY + unit * 0.04f, cx - unit * 0.145f, topY - unit * 0.015f)
        close()
    }
    drawPath(path = collarPath, color = CoachHoodieLight)
    drawPath(
        path = collarPath,
        color = NeonCyan.copy(alpha = 0.35f),
        style = Stroke(width = unit * 0.007f)
    )

    // Hoodie drawstrings
    drawLine(
        color = NeonCyan.copy(alpha = 0.72f),
        start = Offset(cx - unit * 0.055f, topY + unit * 0.085f),
        end = Offset(cx - unit * 0.062f, topY + unit * 0.21f),
        strokeWidth = unit * 0.011f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = NeonCyan.copy(alpha = 0.72f),
        start = Offset(cx + unit * 0.055f, topY + unit * 0.085f),
        end = Offset(cx + unit * 0.062f, topY + unit * 0.21f),
        strokeWidth = unit * 0.011f,
        cap = StrokeCap.Round
    )

    // Glowing Blue Chess-Knight Logo on chest
    val emblemCenter = Offset(cx, topY + unit * 0.21f)
    val emblemRadius = unit * 0.072f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(NeonCyan.copy(alpha = 0.42f * emblemGlow), Color.Transparent),
            center = emblemCenter,
            radius = emblemRadius * 1.9f
        ),
        radius = emblemRadius * 1.9f,
        center = emblemCenter
    )
    drawKnightEmblem(center = emblemCenter, scale = unit * 0.072f, glowAlpha = emblemGlow)
}

private fun DrawScope.drawKnightEmblem(center: Offset, scale: Float, glowAlpha: Float) {
    val knight = Path().apply {
        moveTo(center.x - 0.55f * scale, center.y + 0.65f * scale)
        lineTo(center.x + 0.55f * scale, center.y + 0.65f * scale)
        lineTo(center.x + 0.42f * scale, center.y + 0.35f * scale)
        lineTo(center.x + 0.20f * scale, center.y - 0.05f * scale)
        lineTo(center.x + 0.52f * scale, center.y - 0.18f * scale)
        lineTo(center.x + 0.60f * scale, center.y - 0.38f * scale)
        lineTo(center.x + 0.22f * scale, center.y - 0.62f * scale)
        lineTo(center.x + 0.14f * scale, center.y - 0.85f * scale)
        lineTo(center.x - 0.05f * scale, center.y - 0.68f * scale)
        lineTo(center.x - 0.45f * scale, center.y - 0.48f * scale)
        lineTo(center.x - 0.56f * scale, center.y + 0.05f * scale)
        lineTo(center.x - 0.32f * scale, center.y + 0.35f * scale)
        close()
    }
    drawPath(
        path = knight,
        color = NeonCyan.copy(alpha = 0.22f * glowAlpha)
    )
    drawPath(
        path = knight,
        color = NeonCyan.copy(alpha = glowAlpha),
        style = Stroke(width = scale * 0.13f, join = StrokeJoin.Round, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawBackHair(cx: Float, headCenterY: Float, unit: Float) {
    val hairPath = Path().apply {
        moveTo(cx - unit * 0.20f, headCenterY + unit * 0.06f)
        quadraticTo(cx - unit * 0.22f, headCenterY - unit * 0.21f, cx, headCenterY - unit * 0.24f)
        quadraticTo(cx + unit * 0.22f, headCenterY - unit * 0.21f, cx + unit * 0.20f, headCenterY + unit * 0.06f)
        lineTo(cx + unit * 0.17f, headCenterY + unit * 0.12f)
        lineTo(cx - unit * 0.17f, headCenterY + unit * 0.12f)
        close()
    }
    drawPath(path = hairPath, color = CoachHair)
}

private fun DrawScope.drawFrontHair(cx: Float, headCy: Float, unit: Float) {
    val bangs = Path().apply {
        moveTo(cx - unit * 0.185f, headCy - unit * 0.02f)
        quadraticTo(cx - unit * 0.20f, headCy - unit * 0.22f, cx, headCy - unit * 0.24f)
        quadraticTo(cx + unit * 0.20f, headCy - unit * 0.22f, cx + unit * 0.185f, headCy - unit * 0.02f)
        // Right side lock
        lineTo(cx + unit * 0.145f, headCy - unit * 0.055f)
        lineTo(cx + unit * 0.115f, headCy - unit * 0.105f)
        // Sweeping bangs across forehead
        lineTo(cx + unit * 0.065f, headCy - unit * 0.045f)
        lineTo(cx + unit * 0.015f, headCy - unit * 0.105f)
        lineTo(cx - unit * 0.035f, headCy - unit * 0.035f)
        lineTo(cx - unit * 0.095f, headCy - unit * 0.105f)
        lineTo(cx - unit * 0.145f, headCy - unit * 0.050f)
        close()
    }
    drawPath(
        path = bangs,
        brush = Brush.verticalGradient(
            colors = listOf(CoachHairHighlight, CoachHair),
            startY = headCy - unit * 0.24f,
            endY = headCy - unit * 0.03f
        )
    )
    // Subtle cyan rim highlight on top hair
    drawArc(
        color = NeonCyan.copy(alpha = 0.42f),
        startAngle = 210f,
        sweepAngle = 120f,
        useCenter = false,
        topLeft = Offset(cx - unit * 0.16f, headCy - unit * 0.23f),
        size = Size(unit * 0.32f, unit * 0.18f),
        style = Stroke(width = unit * 0.008f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawAnimeEye(
    center: Offset,
    unit: Float,
    openness: Float,
    glanceX: Float,
    isExcited: Boolean
) {
    val eyeW = unit * 0.068f
    val eyeH = (unit * 0.052f * openness).coerceAtLeast(unit * 0.005f)

    if (openness <= 0.15f) {
        // Closed blink lash curve
        drawArc(
            color = CoachHair,
            startAngle = 15f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(center.x - eyeW / 2f, center.y - unit * 0.012f),
            size = Size(eyeW, unit * 0.025f),
            style = Stroke(width = unit * 0.014f, cap = StrokeCap.Round)
        )
        return
    }

    // Sclera
    drawOval(
        color = Color(0xFFF8FAFC),
        topLeft = Offset(center.x - eyeW / 2f, center.y - eyeH / 2f),
        size = Size(eyeW, eyeH)
    )

    // Iris
    val irisW = eyeW * 0.56f
    val irisH = eyeH * 0.86f
    val irisCenter = Offset(center.x + glanceX, center.y + eyeH * 0.04f)
    drawOval(
        brush = Brush.verticalGradient(
            colors = listOf(CoachEyeDeep, CoachEyeIris),
            startY = irisCenter.y - irisH / 2f,
            endY = irisCenter.y + irisH / 2f
        ),
        topLeft = Offset(irisCenter.x - irisW / 2f, irisCenter.y - irisH / 2f),
        size = Size(irisW, irisH)
    )

    // Pupil
    drawCircle(
        color = Color(0xFF0A0F1F),
        radius = irisW * 0.25f,
        center = irisCenter
    )

    // Anime catchlights
    drawCircle(
        color = Color.White,
        radius = irisW * 0.18f,
        center = Offset(irisCenter.x - irisW * 0.18f, irisCenter.y - irisH * 0.20f)
    )
    if (isExcited) {
        drawCircle(
            color = Color.White.copy(alpha = 0.9f),
            radius = irisW * 0.11f,
            center = Offset(irisCenter.x + irisW * 0.18f, irisCenter.y + irisH * 0.18f)
        )
    }

    // Upper Eyelash line
    drawArc(
        color = CoachHair,
        startAngle = 190f,
        sweepAngle = 160f,
        useCenter = false,
        topLeft = Offset(center.x - eyeW * 0.54f, center.y - eyeH * 0.54f),
        size = Size(eyeW * 1.08f, eyeH * 0.72f),
        style = Stroke(width = unit * 0.015f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawEyebrows(
    cx: Float,
    eyeY: Float,
    eyeSep: Float,
    unit: Float,
    browTilt: Float,
    expression: CoachExpression
) {
    val browY = eyeY - unit * 0.048f + if (expression == CoachExpression.SURPRISED) -unit * 0.015f else 0f
    val halfLen = unit * 0.036f
    val leftTilt = if (expression == CoachExpression.CONFUSED) -browTilt * 0.5f else browTilt

    // Left brow
    drawLine(
        color = CoachHair,
        start = Offset(cx - eyeSep - halfLen, browY - unit * 0.04f * leftTilt),
        end = Offset(cx - eyeSep + halfLen, browY + unit * 0.04f * leftTilt),
        strokeWidth = unit * 0.012f,
        cap = StrokeCap.Round
    )
    // Right brow
    drawLine(
        color = CoachHair,
        start = Offset(cx + eyeSep - halfLen, browY + unit * 0.04f * browTilt),
        end = Offset(cx + eyeSep + halfLen, browY - unit * 0.04f * browTilt),
        strokeWidth = unit * 0.012f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawAnimeMouth(
    center: Offset,
    unit: Float,
    expression: CoachExpression,
    isSpeaking: Boolean,
    mouthOpen: Float
) {
    val mouthW = unit * 0.068f
    if (isSpeaking && mouthOpen > 0.08f) {
        val openH = unit * 0.042f * mouthOpen
        drawOval(
            color = CoachMouthDark,
            topLeft = Offset(center.x - mouthW * 0.48f, center.y - openH * 0.35f),
            size = Size(mouthW * 0.96f, openH)
        )
        if (openH > unit * 0.016f) {
            drawOval(
                color = CoachTongue,
                topLeft = Offset(center.x - mouthW * 0.28f, center.y + openH * 0.12f),
                size = Size(mouthW * 0.56f, openH * 0.42f)
            )
        }
        return
    }

    val mouthPath = Path().apply {
        when (expression) {
            CoachExpression.HAPPY, CoachExpression.EXCITED -> {
                moveTo(center.x - mouthW * 0.52f, center.y - unit * 0.005f)
                quadraticTo(center.x, center.y + unit * 0.032f, center.x + mouthW * 0.52f, center.y - unit * 0.005f)
            }
            CoachExpression.SURPRISED -> {
                addOval(
                    androidx.compose.ui.geometry.Rect(
                        left = center.x - unit * 0.016f,
                        top = center.y - unit * 0.014f,
                        right = center.x + unit * 0.016f,
                        bottom = center.y + unit * 0.020f
                    )
                )
            }
            CoachExpression.DISAPPOINTED -> {
                moveTo(center.x - mouthW * 0.42f, center.y + unit * 0.014f)
                quadraticTo(center.x, center.y - unit * 0.014f, center.x + mouthW * 0.42f, center.y + unit * 0.014f)
            }
            CoachExpression.CONFUSED -> {
                moveTo(center.x - mouthW * 0.42f, center.y + unit * 0.005f)
                cubicTo(
                    center.x - mouthW * 0.15f, center.y - unit * 0.012f,
                    center.x + mouthW * 0.15f, center.y + unit * 0.016f,
                    center.x + mouthW * 0.42f, center.y
                )
            }
            CoachExpression.THINKING, CoachExpression.NEUTRAL -> {
                moveTo(center.x - mouthW * 0.36f, center.y)
                quadraticTo(center.x, center.y + unit * 0.010f, center.x + mouthW * 0.36f, center.y)
            }
        }
    }
    drawPath(
        path = mouthPath,
        color = CoachMouthDark,
        style = Stroke(width = unit * 0.011f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}
