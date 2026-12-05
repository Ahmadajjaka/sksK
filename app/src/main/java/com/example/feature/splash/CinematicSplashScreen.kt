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
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class GoldParticle(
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
        List(34) { idx ->
            GoldParticle(
                xFrac = ((idx * 73 + 17) % 100) / 100f,
                yFrac = ((idx * 41 + 29) % 100) / 100f,
                radiusDp = 1.2f + (idx % 4) * 0.65f,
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
    // Phase curves matching 0..5.5s timeline:
    // 0.00 - 0.27 (0..1.5s): Light beam + gathering points + geometric wireframe
    // 0.27 - 0.73 (1.5..4.0s): Progressive 3D faceted M emblem + MAMO letters formation
    // 0.73 - 0.91 (4.0..5.0s): Specular sweep + LIFE + tagline reveal
    // 0.91 - 1.00 (5.0..5.5s): Settled glow + fade transition
    val beamAlpha = ((p / 0.18f).coerceIn(0f, 1f)) * (1f - ((p - 0.75f) / 0.25f).coerceIn(0f, 0.7f))
    val wireframeProgress = ((p - 0.05f) / 0.28f).coerceIn(0f, 1f)
    val wireframeFadeOut = 1f - ((p - 0.72f) / 0.22f).coerceIn(0f, 1f)
    val emblemFormation = FastOutSlowInEasing.transform(((p - 0.24f) / 0.44f).coerceIn(0f, 1f))
    val mamoReveal = FastOutSlowInEasing.transform(((p - 0.34f) / 0.38f).coerceIn(0f, 1f))
    val shimmerSweep = ((p - 0.70f) / 0.20f).coerceIn(0f, 1f)
    val lifeAlpha = FastOutSlowInEasing.transform(((p - 0.73f) / 0.14f).coerceIn(0f, 1f))
    val taglineAlpha = FastOutSlowInEasing.transform(((p - 0.80f) / 0.13f).coerceIn(0f, 1f))
    val finalGlow = FastOutSlowInEasing.transform(((p - 0.78f) / 0.20f).coerceIn(0f, 1f))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0B111D), DarkNavy, Color(0xFF0A101B))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h * 0.41f

            // Subtle corner ambient arcs inspired by luxury framing
            drawArc(
                brush = Brush.linearGradient(listOf(ChampagneGold.copy(alpha = 0.32f * beamAlpha), Color.Transparent)),
                startAngle = 15f,
                sweepAngle = 75f,
                useCenter = false,
                topLeft = Offset(-w * 0.32f, -h * 0.14f),
                size = androidx.compose.ui.geometry.Size(w * 0.75f, w * 0.75f),
                style = Stroke(width = 2.dp.toPx())
            )
            drawArc(
                brush = Brush.linearGradient(listOf(Color.Transparent, ChampagneGold.copy(alpha = 0.28f * beamAlpha))),
                startAngle = 195f,
                sweepAngle = 80f,
                useCenter = false,
                topLeft = Offset(w * 0.56f, h * 0.72f),
                size = androidx.compose.ui.geometry.Size(w * 0.75f, w * 0.75f),
                style = Stroke(width = 2.dp.toPx())
            )

            // Center vertical cinematic light beam (0 - 1.5s)
            if (beamAlpha > 0.01f) {
                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            BrightChampagne.copy(alpha = 0.55f * beamAlpha),
                            ChampagneGold.copy(alpha = 0.85f * beamAlpha),
                            Color.Transparent
                        )
                    ),
                    start = Offset(cx, cy - h * 0.24f),
                    end = Offset(cx, cy + h * 0.24f),
                    strokeWidth = 2.2.dp.toPx()
                )
            }

            // Soft radial Champagne Gold halo behind settled emblem
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ChampagneGold.copy(alpha = 0.22f * (0.35f + finalGlow * 0.65f)),
                        ChampagneGold.copy(alpha = 0.06f * finalGlow),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = w * 0.48f
                ),
                radius = w * 0.48f,
                center = Offset(cx, cy)
            )

            // Fine gold dust particles slowly drifting
            particles.forEach { pt ->
                val driftY = (pt.yFrac - p * 0.06f * pt.driftSpeed + 1f) % 1f
                val driftX = pt.xFrac + sin(p * 2f * PI + pt.phase).toFloat() * 0.012f
                val alpha = (0.25f + 0.5f * sin(p * PI * 2f + pt.phase).toFloat().coerceIn(0f, 1f)) *
                    (0.3f + 0.7f * beamAlpha)
                drawCircle(
                    color = BrightChampagne.copy(alpha = alpha),
                    radius = pt.radiusDp.dp.toPx(),
                    center = Offset(driftX * w, driftY * h)
                )
            }

            // Geometric construction lines & intersecting gold vectors
            if (wireframeProgress > 0f && wireframeFadeOut > 0.01f) {
                val r = 74.dp.toPx()
                val lineAlpha = wireframeProgress * wireframeFadeOut * 0.34f
                drawCircle(
                    color = ChampagneGold.copy(alpha = lineAlpha),
                    radius = r * (1.35f - 0.2f * wireframeProgress),
                    center = Offset(cx, cy),
                    style = Stroke(width = 0.9.dp.toPx())
                )
                for (angleDeg in listOf(0f, 60f, 120f)) {
                    val rad = Math.toRadians(angleDeg.toDouble())
                    val dx = (cos(rad) * r * 1.5f * wireframeProgress).toFloat()
                    val dy = (sin(rad) * r * 1.5f * wireframeProgress).toFloat()
                    drawLine(
                        color = ChampagneGold.copy(alpha = lineAlpha * 0.85f),
                        start = Offset(cx - dx, cy - dy),
                        end = Offset(cx + dx, cy + dy),
                        strokeWidth = 0.8.dp.toPx()
                    )
                }
            }

            // 3D Faceted Champagne Gold M Crest (progressive formation)
            drawFacetedGoldMEmblem(
                center = Offset(cx, cy),
                sizePx = 112.dp.toPx(),
                wireframeProgress = wireframeProgress,
                wireframeFadeOut = wireframeFadeOut,
                solidProgress = emblemFormation,
                shimmerProgress = shimmerSweep
            )
        }

        // Typographic stack positioned smoothly below the 3D M emblem
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 185.dp, start = 28.dp, end = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Sequential MAMO letters formation
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val letters = listOf("M", "A", "M", "O")
                letters.forEachIndexed { index, ch ->
                    val startAt = index * 0.18f
                    val letterAlpha = ((mamoReveal - startAt) / 0.45f).coerceIn(0f, 1f)
                    val letterScale = 0.88f + 0.12f * letterAlpha
                    val shimmerBoost = if (shimmerSweep > 0f) {
                        val targetPos = index / 3f
                        (1f - kotlin.math.abs(shimmerSweep - targetPos) * 2.5f).coerceIn(0f, 1f)
                    } else 0f

                    Text(
                        text = ch,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.5f + 0.5f * shimmerBoost),
                                    BrightChampagne,
                                    ChampagneGold,
                                    BronzeGold
                                )
                            )
                        ),
                        modifier = Modifier.graphicsLayer {
                            alpha = letterAlpha
                            scaleX = letterScale
                            scaleY = letterScale
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // — L I F E —
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.graphicsLayer {
                    alpha = lifeAlpha
                    translationY = (1f - lifeAlpha) * 10f
                }
            ) {
                Box(
                    modifier = Modifier
                        .width(28.dp)
                        .height(1.dp)
                        .background(ChampagneGold.copy(alpha = 0.6f))
                )
                Text(
                    text = "L I F E",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = CinzelDisplayFont,
                        letterSpacing = 6.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = ChampagneGold
                )
                Box(
                    modifier = Modifier
                        .width(28.dp)
                        .height(1.dp)
                        .background(ChampagneGold.copy(alpha = 0.6f))
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Tagline
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = taglineAlpha
                    translationY = (1f - taglineAlpha) * 12f
                }
            ) {
                Text(
                    text = strings.tagline,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = CinzelDisplayFont,
                        letterSpacing = 3.sp
                    ),
                    color = Ivory.copy(alpha = 0.90f),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.splashSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoftGray,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private fun DrawScope.drawFacetedGoldMEmblem(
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
    val top = center.y - half * 0.88f
    val bottom = center.y + half * 0.88f
    val colW = sizePx * 0.22f
    val valleyY = center.y + half * 0.42f
    val innerValleyY = center.y + half * 0.04f

    // 3D Extrusion depth shadow behind emblem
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
            lineTo(right - colW + extrudeOffset, top + colW * 1.45f + extrudeOffset)
            lineTo(center.x + extrudeOffset, valleyY + extrudeOffset)
            lineTo(left + colW + extrudeOffset, top + colW * 1.45f + extrudeOffset)
            lineTo(left + colW + extrudeOffset, bottom + extrudeOffset)
            close()
        }
        drawPath(
            path = shadowPath,
            color = Color(0xFF423114).copy(alpha = 0.72f * solidProgress)
        )
    }

    // Wireframe outer trace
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
            lineTo(right - colW, top + colW * 1.45f)
            lineTo(center.x, valleyY)
            lineTo(left + colW, top + colW * 1.45f)
            lineTo(left + colW, bottom)
            close()
        }
        drawPath(
            path = outline,
            color = BrightChampagne.copy(alpha = wireframeProgress * wireframeFadeOut * 0.85f),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Miter)
        )
    }

    // Beveled 3D facets forming progressively
    if (solidProgress > 0.01f) {
        val leftPillarAlpha = (solidProgress * 1.4f).coerceIn(0f, 1f)
        val diagAlpha = ((solidProgress - 0.18f) * 1.45f).coerceIn(0f, 1f)
        val rightPillarAlpha = ((solidProgress - 0.35f) * 1.55f).coerceIn(0f, 1f)

        // Left pillar facet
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
                colors = listOf(BrightChampagne, ChampagneGold, BronzeGold),
                start = Offset(left, top),
                end = Offset(left + colW, bottom)
            ),
            alpha = leftPillarAlpha
        )

        // Left diagonal wing facet
        val leftWing = Path().apply {
            moveTo(left + colW, top)
            lineTo(center.x, innerValleyY)
            lineTo(center.x, valleyY)
            lineTo(left + colW, top + colW * 1.45f)
            close()
        }
        drawPath(
            path = leftWing,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFF3E2BA), ChampagneGold),
                start = Offset(left + colW, top),
                end = Offset(center.x, valleyY)
            ),
            alpha = diagAlpha
        )

        // Right diagonal wing facet (slightly deeper shadow for 3D bevel contrast)
        val rightWing = Path().apply {
            moveTo(right - colW, top)
            lineTo(center.x, innerValleyY)
            lineTo(center.x, valleyY)
            lineTo(right - colW, top + colW * 1.45f)
            close()
        }
        drawPath(
            path = rightWing,
            brush = Brush.linearGradient(
                colors = listOf(ChampagneGold, BronzeGold),
                start = Offset(center.x, innerValleyY),
                end = Offset(right - colW, top)
            ),
            alpha = diagAlpha
        )

        // Right pillar facet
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
                colors = listOf(BrightChampagne, ChampagneGold, BronzeGold),
                start = Offset(right - colW, top),
                end = Offset(right, bottom)
            ),
            alpha = rightPillarAlpha
        )

        // Diamond-cut center crown crest matching the mockup
        val crestAlpha = ((solidProgress - 0.55f) * 2.2f).coerceIn(0f, 1f)
        if (crestAlpha > 0.01f) {
            val dTop = top + sizePx * 0.04f
            val dH = sizePx * 0.22f
            val dW = sizePx * 0.11f
            val diamond = Path().apply {
                moveTo(center.x, dTop)
                lineTo(center.x + dW, dTop + dH * 0.48f)
                lineTo(center.x, dTop + dH)
                lineTo(center.x - dW, dTop + dH * 0.48f)
                close()
            }
            drawPath(
                path = diamond,
                brush = Brush.verticalGradient(listOf(Color.White, BrightChampagne, ChampagneGold)),
                alpha = crestAlpha
            )
        }

        // Specular light sweep across the emblem (4.0 - 5.0s)
        if (shimmerProgress in 0.02f..0.98f) {
            val sweepX = left + sizePx * shimmerProgress
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.65f), Color.Transparent),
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
