package com.example.feature.splash

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.audio.ProceduralSoundEngine
import com.example.core.i18n.LocalStrings
import com.example.ui.components.BotanicalLeafDivider
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class MintParticle(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val phase: Float,
    val driftSpeed: Float
)

@Composable
fun CinematicSplashScreen(
    soundMuted: Boolean,
    onSplashFinished: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalStrings.current

    val reduceMotion = remember {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }

    val masterProgress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val particles = remember {
        List(38) { idx ->
            MintParticle(
                xFrac = ((idx * 73 + 17) % 100) / 100f,
                yFrac = ((idx * 41 + 29) % 100) / 100f,
                radiusDp = 1.1f + (idx % 4) * 0.65f,
                phase = (idx * 0.7f),
                driftSpeed = 0.6f + (idx % 5) * 0.25f
            )
        }
    }

    LaunchedEffect(reduceMotion) {
        if (!reduceMotion) {
            launch {
                ProceduralSoundEngine.playSplashCinematicCue(soundMuted)
            }
            masterProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 5500, easing = LinearEasing)
            )
        } else {
            delay(500)
        }
        onSplashFinished()
    }

    DisposableEffect(Unit) {
        onDispose {
            ProceduralSoundEngine.stopSplashCue()
        }
    }

    val p = masterProgress.value
    val beamAlpha = ((p / 0.18f).coerceIn(0f, 1f)) * (1f - ((p - 0.75f) / 0.25f).coerceIn(0f, 0.7f))
    val wireframeProgress = ((p - 0.05f) / 0.28f).coerceIn(0f, 1f)
    val wireframeFadeOut = 1f - ((p - 0.72f) / 0.22f).coerceIn(0f, 1f)
    val emblemFormation = FastOutSlowInEasing.transform(((p - 0.22f) / 0.44f).coerceIn(0f, 1f))
    val wordReveal = FastOutSlowInEasing.transform(((p - 0.36f) / 0.35f).coerceIn(0f, 1f))
    val shimmerSweep = ((p - 0.68f) / 0.22f).coerceIn(0f, 1f)
    val dividerAlpha = FastOutSlowInEasing.transform(((p - 0.70f) / 0.14f).coerceIn(0f, 1f))
    val taglineAlpha = FastOutSlowInEasing.transform(((p - 0.78f) / 0.14f).coerceIn(0f, 1f))
    val finalGlow = FastOutSlowInEasing.transform(((p - 0.76f) / 0.22f).coerceIn(0f, 1f))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A3D32), EmeraldDeep, EmeraldSplashBottom)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h * 0.37f

            // Glowing mint-emerald corner arcs (Mockup 10)
            drawArc(
                brush = Brush.linearGradient(listOf(Color(0xFFC8FFF0).copy(alpha = 0.55f), Color.Transparent)),
                startAngle = 10f,
                sweepAngle = 82f,
                useCenter = false,
                topLeft = Offset(-w * 0.34f, -h * 0.14f),
                size = Size(w * 0.78f, w * 0.78f),
                style = Stroke(width = 2.6.dp.toPx())
            )
            drawArc(
                brush = Brush.linearGradient(listOf(Color.Transparent, Color(0xFFC8FFF0).copy(alpha = 0.48f))),
                startAngle = 192f,
                sweepAngle = 84f,
                useCenter = false,
                topLeft = Offset(w * 0.56f, h * 0.72f),
                size = Size(w * 0.78f, w * 0.78f),
                style = Stroke(width = 2.6.dp.toPx())
            )

            // Corner crystal diamond prisms
            drawSplashPrism(Offset(w * 0.86f, h * 0.11f), 28.dp.toPx(), 0.45f)
            drawSplashPrism(Offset(w * 0.10f, h * 0.90f), 36.dp.toPx(), 0.34f)

            // Vertical crystal light beam
            if (beamAlpha > 0.01f) {
                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFFB4FFE7).copy(alpha = 0.65f * beamAlpha),
                            EmeraldMintBright.copy(alpha = 0.85f * beamAlpha),
                            Color.Transparent
                        )
                    ),
                    start = Offset(cx, cy - h * 0.24f),
                    end = Offset(cx, cy + h * 0.24f),
                    strokeWidth = 2.2.dp.toPx()
                )
            }

            // Soft radial Emerald-Mint halo behind settled crystal M
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        EmeraldMintBright.copy(alpha = 0.24f * (0.35f + finalGlow * 0.65f)),
                        EmeraldVibrant.copy(alpha = 0.08f * finalGlow),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = w * 0.50f
                ),
                radius = w * 0.50f,
                center = Offset(cx, cy)
            )

            // Floating emerald stardust particles
            particles.forEachIndexed { idx, pt ->
                val driftY = (pt.yFrac - p * 0.06f * pt.driftSpeed + 1f) % 1f
                val driftX = pt.xFrac + sin(p * 2f * PI + pt.phase).toFloat() * 0.014f
                val alpha = (0.25f + 0.55f * sin(p * PI * 3f + pt.phase).toFloat().coerceIn(0f, 1f)) *
                    (0.4f + 0.6f * beamAlpha)
                val starColor = if (idx % 3 == 0) Color(0xFFD9FFF3) else EmeraldMintBright
                drawCircle(
                    color = starColor.copy(alpha = alpha),
                    radius = pt.radiusDp.dp.toPx(),
                    center = Offset(driftX * w, driftY * h)
                )
            }

            // Geometric construction grid fade
            if (wireframeProgress > 0f && wireframeFadeOut > 0.01f) {
                val r = 74.dp.toPx()
                val lineAlpha = wireframeProgress * wireframeFadeOut * 0.36f
                drawCircle(
                    color = EmeraldMintBright.copy(alpha = lineAlpha),
                    radius = r * (1.35f - 0.2f * wireframeProgress),
                    center = Offset(cx, cy),
                    style = Stroke(width = 0.9.dp.toPx())
                )
                for (angleDeg in listOf(0f, 60f, 120f)) {
                    val rad = Math.toRadians(angleDeg.toDouble())
                    val dx = (cos(rad) * r * 1.5f * wireframeProgress).toFloat()
                    val dy = (sin(rad) * r * 1.5f * wireframeProgress).toFloat()
                    drawLine(
                        color = EmeraldMintBright.copy(alpha = lineAlpha * 0.85f),
                        start = Offset(cx - dx, cy - dy),
                        end = Offset(cx + dx, cy + dy),
                        strokeWidth = 0.8.dp.toPx()
                    )
                }
            }

            // 3D Faceted Emerald Crystal M with Floating Emerald Leaf Crest
            drawFacetedEmeraldMEmblem(
                center = Offset(cx, cy),
                sizePx = 118.dp.toPx(),
                wireframeProgress = wireframeProgress,
                wireframeFadeOut = wireframeFadeOut,
                solidProgress = emblemFormation,
                shimmerProgress = shimmerSweep
            )

            // Bottom subtle glowing emerald pulse line (matching Mockup 10)
            val lineY = h * 0.84f
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, EmeraldMintBright.copy(alpha = 0.8f * finalGlow), Color.Transparent)
                ),
                start = Offset(w * 0.30f, lineY),
                end = Offset(w * 0.70f, lineY),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = Color(0xFFD8FFF1).copy(alpha = finalGlow),
                radius = 4.dp.toPx(),
                center = Offset(w * 0.50f, lineY)
            )
        }

        // Typographic MY Day + Leaf Divider + Arabic Tagline
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 152.dp, start = 28.dp, end = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = strings.brandHeader,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 5.sp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFF6FFF9),
                            Color(0xFFC4FBE8),
                            EmeraldMintBright
                        )
                    )
                ),
                modifier = Modifier.graphicsLayer {
                    alpha = wordReveal
                    scaleX = 0.90f + 0.10f * wordReveal
                    scaleY = 0.90f + 0.10f * wordReveal
                }
            )

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier.graphicsLayer {
                    alpha = dividerAlpha
                    translationY = (1f - dividerAlpha) * 8f
                }
            ) {
                BotanicalLeafDivider(lineColor = Color(0xFFB3F7DE))
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = strings.splashSubtitle,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
                color = Color(0xFFE7FAF3),
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    alpha = taglineAlpha
                    translationY = (1f - taglineAlpha) * 12f
                }
            )
        }
    }
}

private fun DrawScope.drawSplashPrism(
    center: Offset,
    radius: Float,
    alpha: Float
) {
    val top = Offset(center.x, center.y - radius)
    val bottom = Offset(center.x, center.y + radius)
    val left = Offset(center.x - radius * 0.78f, center.y)
    val right = Offset(center.x + radius * 0.78f, center.y)
    val leftFacet = Path().apply {
        moveTo(top.x, top.y)
        lineTo(center.x, center.y)
        lineTo(bottom.x, bottom.y)
        lineTo(left.x, left.y)
        close()
    }
    val rightFacet = Path().apply {
        moveTo(top.x, top.y)
        lineTo(right.x, right.y)
        lineTo(bottom.x, bottom.y)
        lineTo(center.x, center.y)
        close()
    }
    drawPath(leftFacet, color = EmeraldMintBright.copy(alpha = alpha * 0.45f))
    drawPath(rightFacet, color = EmeraldPrimary.copy(alpha = alpha * 0.75f))
    drawLine(Color(0xFFE4FFF5).copy(alpha = alpha * 0.85f), top, bottom, strokeWidth = 1.dp.toPx())
}

private fun DrawScope.drawFacetedEmeraldMEmblem(
    center: Offset,
    sizePx: Float,
    wireframeProgress: Float,
    wireframeFadeOut: Float,
    solidProgress: Float,
    shimmerProgress: Float
) {
    val half = sizePx / 2f
    val left = center.x - half
    val right = center.x + half
    val top = center.y - half * 0.86f
    val bottom = center.y + half * 0.86f
    val colW = sizePx * 0.21f
    val valleyY = center.y + half * 0.44f
    val innerValleyY = center.y + half * 0.04f

    if (solidProgress > 0.05f) {
        val extrudeOffset = 5.dp.toPx() * solidProgress
        val shadowPath = Path().apply {
            moveTo(left + extrudeOffset, bottom + extrudeOffset)
            lineTo(left + extrudeOffset, top + extrudeOffset)
            lineTo(left + colW + extrudeOffset, top + extrudeOffset)
            lineTo(center.x + extrudeOffset, innerValleyY + extrudeOffset)
            lineTo(right - colW + extrudeOffset, top + extrudeOffset)
            lineTo(right + extrudeOffset, top + extrudeOffset)
            lineTo(right + extrudeOffset, bottom + extrudeOffset)
            lineTo(right - colW + extrudeOffset, bottom + extrudeOffset)
            lineTo(right - colW + extrudeOffset, top + colW * 1.4f + extrudeOffset)
            lineTo(center.x + extrudeOffset, valleyY + extrudeOffset)
            lineTo(left + colW + extrudeOffset, top + colW * 1.4f + extrudeOffset)
            lineTo(left + colW + extrudeOffset, bottom + extrudeOffset)
            close()
        }
        drawPath(
            path = shadowPath,
            color = Color(0xFF031A15).copy(alpha = 0.72f * solidProgress)
        )
    }

    if (wireframeProgress > 0f && wireframeFadeOut > 0.01f) {
        val outline = Path().apply {
            moveTo(left, bottom)
            lineTo(left, top)
            lineTo(left + colW, top)
            lineTo(center.x, innerValleyY)
            lineTo(right - colW, top)
            lineTo(right, top)
            lineTo(right, bottom)
            lineTo(right - colW, bottom)
            lineTo(right - colW, top + colW * 1.4f)
            lineTo(center.x, valleyY)
            lineTo(left + colW, top + colW * 1.4f)
            lineTo(left + colW, bottom)
            close()
        }
        drawPath(
            path = outline,
            color = Color(0xFFCFFAEA).copy(alpha = wireframeProgress * wireframeFadeOut * 0.85f),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Miter)
        )
    }

    if (solidProgress > 0.01f) {
        val leftPillarAlpha = (solidProgress * 1.4f).coerceIn(0f, 1f)
        val diagAlpha = ((solidProgress - 0.18f) * 1.45f).coerceIn(0f, 1f)
        val rightPillarAlpha = ((solidProgress - 0.35f) * 1.55f).coerceIn(0f, 1f)

        val leftPillar = Path().apply {
            moveTo(left, bottom)
            lineTo(left, top)
            lineTo(left + colW, top)
            lineTo(left + colW, bottom)
            close()
        }
        drawPath(
            path = leftPillar,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFE7FFF6), EmeraldMintBright, EmeraldPrimary),
                start = Offset(left, top),
                end = Offset(left + colW, bottom)
            ),
            alpha = leftPillarAlpha
        )

        val leftWing = Path().apply {
            moveTo(left + colW, top)
            lineTo(center.x, innerValleyY)
            lineTo(center.x, valleyY)
            lineTo(left + colW, top + colW * 1.4f)
            close()
        }
        drawPath(
            path = leftWing,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFDCFFF2), EmeraldVibrant),
                start = Offset(left + colW, top),
                end = Offset(center.x, valleyY)
            ),
            alpha = diagAlpha
        )

        val rightWing = Path().apply {
            moveTo(right - colW, top)
            lineTo(center.x, innerValleyY)
            lineTo(center.x, valleyY)
            lineTo(right - colW, top + colW * 1.4f)
            close()
        }
        drawPath(
            path = rightWing,
            brush = Brush.linearGradient(
                colors = listOf(EmeraldVibrant, EmeraldPrimary),
                start = Offset(center.x, innerValleyY),
                end = Offset(right - colW, top)
            ),
            alpha = diagAlpha
        )

        val rightPillar = Path().apply {
            moveTo(right - colW, top)
            lineTo(right, top)
            lineTo(right, bottom)
            lineTo(right - colW, bottom)
            close()
        }
        drawPath(
            path = rightPillar,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFC2FBE7), EmeraldVibrant, EmeraldPrimary),
                start = Offset(right - colW, top),
                end = Offset(right, bottom)
            ),
            alpha = rightPillarAlpha
        )

        // Floating Emerald Leaf Crest above valley (matching Mockups 9 & 10)
        val crestAlpha = ((solidProgress - 0.55f) * 2.2f).coerceIn(0f, 1f)
        if (crestAlpha > 0.01f) {
            val lTop = top - sizePx * 0.02f
            val lBottom = innerValleyY - sizePx * 0.16f
            val lW = sizePx * 0.10f
            val leaf = Path().apply {
                moveTo(center.x, lTop)
                quadraticTo(center.x + lW, (lTop + lBottom) * 0.5f, center.x, lBottom)
                quadraticTo(center.x - lW, (lTop + lBottom) * 0.5f, center.x, lTop)
                close()
            }
            drawPath(
                path = leaf,
                brush = Brush.verticalGradient(listOf(Color(0xFFEFFFF9), EmeraldMintBright, EmeraldPrimary)),
                alpha = crestAlpha
            )
        }

        if (shimmerProgress in 0.02f..0.98f) {
            val sweepX = left + sizePx * shimmerProgress
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.72f), Color.Transparent),
                    start = Offset(sweepX - 18.dp.toPx(), top),
                    end = Offset(sweepX + 18.dp.toPx(), bottom)
                ),
                start = Offset(sweepX - 12.dp.toPx(), top),
                end = Offset(sweepX + 12.dp.toPx(), bottom),
                strokeWidth = 14.dp.toPx()
            )
        }
    }
}
