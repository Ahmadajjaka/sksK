package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class GalaxyStar(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val phase: Float,
    val speed: Float,
    val tintKind: Int
)

@Composable
fun LuxuryBackdrop(
    modifier: Modifier = Modifier,
    galaxyEnabled: Boolean = true,
    forceDeepEmeraldSplash: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val mamo = LocalMamoColors.current
    val context = LocalContext.current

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

    val animateGalaxy = galaxyEnabled && !reduceMotion

    val stars = remember {
        List(86) { idx ->
            GalaxyStar(
                xFrac = ((idx * 97 + 13) % 1000) / 1000f,
                yFrac = ((idx * 61 + 41) % 1000) / 1000f,
                radiusDp = 0.65f + (idx % 5) * 0.42f,
                phase = idx * 0.63f,
                speed = 0.45f + (idx % 4) * 0.35f,
                tintKind = idx % 3
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "backdropMotion")
    val galaxyPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "galaxyPhase"
    )
    val meteorCycle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9_500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "meteorCycle"
    )

    val phaseValue = if (animateGalaxy) galaxyPhase else 0.15f
    val meteorValue = if (animateGalaxy) meteorCycle else 0f

    val bgBrush = when {
        forceDeepEmeraldSplash -> Brush.verticalGradient(
            listOf(Color(0xFF0A3D32), EmeraldDeep, EmeraldSplashBottom)
        )
        mamo.isDark -> Brush.verticalGradient(
            listOf(CosmicSpaceTop, CosmicSpaceBottom, Color(0xFF091229))
        )
        else -> Brush.verticalGradient(
            listOf(mamo.backgroundTop, mamo.backgroundBottom)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.52f
            val cy = h * 0.42f

            if (forceDeepEmeraldSplash) {
                // Deep Emerald Crystal Splash / Lock Screen arcs & mint stardust (Mockups 9 & 10)
                drawArc(
                    brush = Brush.linearGradient(listOf(EmeraldMintBright.copy(alpha = 0.45f), Color.Transparent)),
                    startAngle = 12f,
                    sweepAngle = 82f,
                    useCenter = false,
                    topLeft = Offset(-w * 0.34f, -h * 0.14f),
                    size = Size(w * 0.78f, w * 0.78f),
                    style = Stroke(width = 2.4.dp.toPx())
                )
                drawArc(
                    brush = Brush.linearGradient(listOf(Color.Transparent, EmeraldMintBright.copy(alpha = 0.42f))),
                    startAngle = 192f,
                    sweepAngle = 84f,
                    useCenter = false,
                    topLeft = Offset(w * 0.56f, h * 0.72f),
                    size = Size(w * 0.78f, w * 0.78f),
                    style = Stroke(width = 2.4.dp.toPx())
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(EmeraldMintBright.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(w * 0.12f, h * 0.10f),
                        radius = w * 0.65f
                    ),
                    radius = w * 0.65f,
                    center = Offset(w * 0.12f, h * 0.10f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(EmeraldVibrant.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(w * 0.88f, h * 0.88f),
                        radius = w * 0.70f
                    ),
                    radius = w * 0.70f,
                    center = Offset(w * 0.88f, h * 0.88f)
                )
                // Floating crystal prisms in top-right & bottom-left corners
                drawCrystalPrism(center = Offset(w * 0.86f, h * 0.11f), radius = 26.dp.toPx(), alpha = 0.36f)
                drawCrystalPrism(center = Offset(w * 0.10f, h * 0.88f), radius = 34.dp.toPx(), alpha = 0.28f)

                if (galaxyEnabled) {
                    stars.take(45).forEach { star ->
                        val driftY = (star.yFrac - phaseValue * 0.04f * star.speed + 1f) % 1f
                        val twinkle = 0.25f + 0.75f * ((sin(phaseValue * 2f * PI * 3f + star.phase).toFloat() + 1f) * 0.5f)
                        drawCircle(
                            color = EmeraldMintBright.copy(alpha = 0.48f * twinkle),
                            radius = star.radiusDp.dp.toPx(),
                            center = Offset(star.xFrac * w, driftY * h)
                        )
                    }
                }
            } else if (mamo.isDark) {
                // Cosmic Milky Way Mode (Mockup 6)
                if (galaxyEnabled) {
                    val angleOffset = sin(phaseValue * 2f * PI).toFloat() * 3.5f
                    rotate(degrees = -28f + angleOffset, pivot = Offset(cx, cy)) {
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF3E3A87).copy(alpha = 0.36f),
                                    Color(0xFF1D3566).copy(alpha = 0.22f),
                                    Color.Transparent
                                ),
                                center = Offset(cx, cy),
                                radius = w * 0.92f
                            ),
                            topLeft = Offset(cx - w * 1.05f, cy - h * 0.18f),
                            size = Size(w * 2.1f, h * 0.36f)
                        )
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    CyanMintAccent.copy(alpha = 0.16f),
                                    LavenderBlueAccent.copy(alpha = 0.18f),
                                    Color.Transparent
                                ),
                                center = Offset(cx + w * 0.08f, cy - h * 0.02f),
                                radius = w * 0.62f
                            ),
                            topLeft = Offset(cx - w * 0.70f, cy - h * 0.11f),
                            size = Size(w * 1.50f, h * 0.22f)
                        )
                    }

                    val swirlAngle = phaseValue * 360f
                    rotate(degrees = swirlAngle, pivot = Offset(w * 0.52f, h * 0.36f)) {
                        for (arm in 0 until 2) {
                            val armRad = arm * PI
                            val armCenter = Offset(
                                x = w * 0.52f + cos(armRad).toFloat() * w * 0.14f,
                                y = h * 0.36f + sin(armRad).toFloat() * w * 0.14f
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        LavenderBlueAccent.copy(alpha = 0.12f),
                                        Color.Transparent
                                    ),
                                    center = armCenter,
                                    radius = w * 0.44f
                                ),
                                radius = w * 0.44f,
                                center = armCenter
                            )
                        }
                    }

                    stars.forEach { star ->
                        val driftX = (star.xFrac + phaseValue * 0.04f * star.speed) % 1f
                        val driftY = (star.yFrac - phaseValue * 0.025f * star.speed + 1f) % 1f
                        val twinkle = 0.24f + 0.76f * ((sin(phaseValue * 2f * PI * 4f + star.phase).toFloat() + 1f) * 0.5f)
                        val baseColor = when (star.tintKind) {
                            0 -> CyanMintAccent
                            1 -> LavenderBlueAccent
                            else -> Color(0xFFF2F6FF)
                        }
                        drawCircle(
                            color = baseColor.copy(alpha = 0.78f * twinkle),
                            radius = star.radiusDp.dp.toPx(),
                            center = Offset(driftX * w, driftY * h)
                        )
                    }

                    if (animateGalaxy && meteorValue in 0.12f..0.28f) {
                        val mProg = (meteorValue - 0.12f) / 0.16f
                        val headX = w * (0.88f - mProg * 0.65f)
                        val headY = h * (0.09f + mProg * 0.24f)
                        val tailX = headX + 48.dp.toPx()
                        val tailY = headY - 22.dp.toPx()
                        val streakAlpha = sin(mProg * PI).toFloat() * 0.85f
                        drawLine(
                            brush = Brush.linearGradient(
                                colors = listOf(Color.White.copy(alpha = streakAlpha), CyanMintAccent.copy(alpha = streakAlpha * 0.6f), Color.Transparent),
                                start = Offset(headX, headY),
                                end = Offset(tailX, tailY)
                            ),
                            start = Offset(headX, headY),
                            end = Offset(tailX, tailY),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            } else {
                // Botanical Ivory Light Mode (Mockups 1-5, 7, 8): Subtle eucalyptus corner foliage + soft mint glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(EmeraldVibrant.copy(alpha = 0.07f), Color.Transparent),
                        center = Offset(w * 0.08f, h * 0.06f),
                        radius = w * 0.58f
                    ),
                    radius = w * 0.58f,
                    center = Offset(w * 0.08f, h * 0.06f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(EmeraldVibrant.copy(alpha = 0.06f), Color.Transparent),
                        center = Offset(w * 0.92f, h * 0.90f),
                        radius = w * 0.62f
                    ),
                    radius = w * 0.62f,
                    center = Offset(w * 0.92f, h * 0.90f)
                )

                // Soft decorative corner botanical leaves matching mockups
                drawBotanicalCornerLeaves(
                    origin = Offset(-8.dp.toPx(), 16.dp.toPx()),
                    angleBase = 32f,
                    leafLength = 52.dp.toPx(),
                    color = EmeraldPrimary.copy(alpha = 0.14f)
                )
                drawBotanicalCornerLeaves(
                    origin = Offset(w + 6.dp.toPx(), h - 92.dp.toPx()),
                    angleBase = 212f,
                    leafLength = 58.dp.toPx(),
                    color = EmeraldPrimary.copy(alpha = 0.12f)
                )

                if (galaxyEnabled) {
                    stars.take(22).forEach { star ->
                        val driftY = (star.yFrac - phaseValue * 0.02f * star.speed + 1f) % 1f
                        val twinkle = 0.25f + 0.75f * ((sin(phaseValue * 2f * PI * 3f + star.phase).toFloat() + 1f) * 0.5f)
                        drawCircle(
                            color = EmeraldVibrant.copy(alpha = 0.16f * twinkle),
                            radius = star.radiusDp.dp.toPx(),
                            center = Offset(star.xFrac * w, driftY * h)
                        )
                    }
                }
            }
        }
        content()
    }
}

private fun DrawScope.drawBotanicalCornerLeaves(
    origin: Offset,
    angleBase: Float,
    leafLength: Float,
    color: Color
) {
    val angles = listOf(angleBase - 22f, angleBase + 6f, angleBase + 34f)
    angles.forEachIndexed { idx, deg ->
        val scale = if (idx == 1) 1.15f else 0.88f
        val len = leafLength * scale
        val width = len * 0.36f
        rotate(degrees = deg, pivot = origin) {
            val path = Path().apply {
                moveTo(origin.x, origin.y)
                quadraticTo(
                    origin.x + len * 0.5f, origin.y - width,
                    origin.x + len, origin.y
                )
                quadraticTo(
                    origin.x + len * 0.5f, origin.y + width,
                    origin.x, origin.y
                )
                close()
            }
            drawPath(path = path, color = color)
        }
    }
}

private fun DrawScope.drawCrystalPrism(
    center: Offset,
    radius: Float,
    alpha: Float
) {
    val top = Offset(center.x, center.y - radius)
    val bottom = Offset(center.x, center.y + radius)
    val left = Offset(center.x - radius * 0.75f, center.y)
    val right = Offset(center.x + radius * 0.75f, center.y)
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
    drawPath(rightFacet, color = EmeraldDeep.copy(alpha = alpha * 0.65f))
    drawLine(Color.White.copy(alpha = alpha * 0.75f), top, bottom, strokeWidth = 1.dp.toPx())
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val mamo = LocalMamoColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.98f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
        label = "glassCardPress"
    )
    val shape = RoundedCornerShape(cornerRadius)
    val surfaceColor = if (elevated) mamo.glassSurfaceElevated else mamo.glassSurface
    val borderBrush = Brush.linearGradient(
        colors = if (mamo.isDark) {
            listOf(
                mamo.goldBright.copy(alpha = 0.36f),
                mamo.glassBorder.copy(alpha = 0.14f),
                mamo.goldAccent.copy(alpha = 0.32f)
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.95f),
                mamo.glassBorder.copy(alpha = 0.65f)
            )
        }
    )

    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (mamo.isDark) (if (elevated) 14.dp else 8.dp) else (if (elevated) 10.dp else 4.dp),
                shape = shape,
                ambientColor = if (mamo.isDark) CyanMintAccent.copy(alpha = 0.14f) else EmeraldPrimary.copy(alpha = 0.08f),
                spotColor = if (mamo.isDark) Color.Black.copy(alpha = 0.45f) else EmeraldDeep.copy(alpha = 0.10f)
            )
            .clip(shape)
            .background(surfaceColor)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(clickModifier)
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun GoldPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val mamo = LocalMamoColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.97f else 1f,
        animationSpec = spring(),
        label = "emeraldBtnScale"
    )
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(28.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = mamo.primaryButtonBg,
            contentColor = mamo.primaryButtonFg,
            disabledContainerColor = mamo.primaryButtonBg.copy(alpha = 0.35f),
            disabledContentColor = mamo.primaryButtonFg.copy(alpha = 0.55f)
        ),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun BotanicalLeafDivider(
    modifier: Modifier = Modifier,
    lineColor: Color = LocalMamoColors.current.goldAccent
) {
    Row(
        modifier = modifier.fillMaxWidth(0.45f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(lineColor.copy(alpha = 0.35f))
        )
        Canvas(modifier = Modifier.size(12.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val leaf = Path().apply {
                moveTo(cx, 0f)
                quadraticTo(size.width, cy, cx, size.height)
                quadraticTo(0f, cy, cx, 0f)
                close()
            }
            drawPath(leaf, color = lineColor)
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(lineColor.copy(alpha = 0.35f))
        )
    }
}

@Composable
fun MyDayTopHeader(
    modifier: Modifier = Modifier,
    leadingAction: (@Composable () -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val mamo = LocalMamoColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        if (leadingAction != null) {
            Box(modifier = Modifier.align(Alignment.CenterStart)) {
                leadingAction()
            }
        }
        Row(
            modifier = Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MamoEmblemBadge(sizeDp = 32.dp)
            Text(
                text = "MY Day",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                color = mamo.textPrimary
            )
        }
        if (trailingAction != null) {
            Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                trailingAction()
            }
        }
    }
}

@Composable
fun CircularGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalMamoColors.current.goldBright
) {
    val mamo = LocalMamoColors.current
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = mamo.softMintBg,
        border = BorderStroke(1.dp, mamo.glassBorder),
        modifier = modifier.size(44.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val mamo = LocalMamoColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = mamo.textPrimary,
            fontWeight = FontWeight.Bold
        )
        if (actionLabel != null && onActionClick != null) {
            Surface(
                onClick = onActionClick,
                shape = RoundedCornerShape(14.dp),
                color = mamo.softMintBg,
                border = BorderStroke(1.dp, mamo.glassBorder)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = mamo.goldBright,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun EmptyLuxuryState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val mamo = LocalMamoColors.current
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(mamo.softMintBg)
                    .border(1.dp, mamo.glassBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = mamo.goldBright,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = mamo.textPrimary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = mamo.textSecondary)
        }
    }
}

@Composable
fun MamoEmblemBadge(
    modifier: Modifier = Modifier,
    sizeDp: Dp = 44.dp
) {
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = this.size.width
        val h = this.size.height
        val pad = w * 0.12f
        val left = pad
        val right = w - pad
        val top = pad + h * 0.04f
        val bottom = h - pad * 0.7f
        val colW = w * 0.19f
        val midX = w / 2f
        val valleyY = h * 0.64f
        val innerValleyY = h * 0.44f

        // Left faceted emerald pillar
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
                listOf(Color(0xFF9DF2D7), EmeraldVibrant, EmeraldPrimary),
                start = Offset(left, top),
                end = Offset(left + colW, bottom)
            )
        )

        // Left diagonal wing
        val leftWing = Path().apply {
            moveTo(left + colW, top)
            lineTo(midX, innerValleyY)
            lineTo(midX, valleyY)
            lineTo(left + colW, top + colW * 1.3f)
            close()
        }
        drawPath(
            path = leftWing,
            brush = Brush.linearGradient(
                listOf(Color(0xFFCFFAEA), EmeraldVibrant),
                start = Offset(left + colW, top),
                end = Offset(midX, valleyY)
            )
        )

        // Right diagonal wing
        val rightWing = Path().apply {
            moveTo(right - colW, top)
            lineTo(midX, innerValleyY)
            lineTo(midX, valleyY)
            lineTo(right - colW, top + colW * 1.3f)
            close()
        }
        drawPath(
            path = rightWing,
            brush = Brush.linearGradient(
                listOf(EmeraldVibrant, EmeraldPrimary),
                start = Offset(midX, innerValleyY),
                end = Offset(right - colW, top)
            )
        )

        // Right faceted pillar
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
                listOf(EmeraldMintBright, EmeraldPrimary, EmeraldDeep),
                start = Offset(right - colW, top),
                end = Offset(right, bottom)
            )
        )

        // Floating Emerald Leaf Diamond Crest above center valley
        val leafTop = pad * 0.4f
        val leafBottom = innerValleyY - h * 0.08f
        val leafW = w * 0.085f
        val leafPath = Path().apply {
            moveTo(midX, leafTop)
            quadraticTo(midX + leafW, (leafTop + leafBottom) * 0.5f, midX, leafBottom)
            quadraticTo(midX - leafW, (leafTop + leafBottom) * 0.5f, midX, leafTop)
            close()
        }
        drawPath(
            path = leafPath,
            brush = Brush.verticalGradient(listOf(Color(0xFFD8FFF1), EmeraldMintBright, EmeraldPrimary))
        )
    }
}
