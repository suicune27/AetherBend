package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.CutInBanner
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Full-screen Demon Slayer style anime kanji slash cut-in banner (purely visual, never blocks touch input).
 * Triggered on Avatar State, Rival Surge, major mid-air clashes, and Elemental Reactions.
 */
@Composable
fun KanjiSlashOverlay(
    cutIn: CutInBanner?,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = cutIn != null,
        enter = fadeIn(animationSpec = tween(durationMillis = 70)),
        exit = fadeOut(animationSpec = tween(durationMillis = 220)),
        modifier = modifier.fillMaxSize(),
    ) {
        val data = cutIn ?: return@AnimatedVisibility
        val slashProgress = remember(data.id) { Animatable(0f) }
        val kanjiScale = remember(data.id) { Animatable(2.15f) }
        val textSlide = remember(data.id) { Animatable(-80f) }
        // Short anime impact flash that snaps in at the start of the cut-in and fades fast.
        val impactFlash = remember(data.id) { Animatable(if (data.isUltimate) 0.42f else 0.30f) }

        LaunchedEffect(data.id) {
            launch {
                impactFlash.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
                )
            }
            launch {
                slashProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = if (data.isUltimate) 220 else 170, easing = FastOutSlowInEasing),
                )
            }
            launch {
                kanjiScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessHigh,
                    ),
                )
            }
            launch {
                textSlide.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                )
            }
        }

        val bandHalfH = if (data.isUltimate) 0.23f else 0.165f
        val accent = data.color

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val p = slashProgress.value
                val tilt = h * 0.13f
                val cy = h * 0.49f
                val halfH = h * bandHalfH * p

                // Dim vignette during ultimate Avatar State cut-ins
                if (data.isUltimate) {
                    drawRect(color = Color.Black.copy(alpha = 0.34f * p))
                }

                // Impact flash frame
                val flash = impactFlash.value
                if (flash > 0.005f) {
                    drawRect(color = Color.White.copy(alpha = flash))
                }

                // Bold diagonal sumi-e ink brush ribbon across the screen
                val ribbon = Path().apply {
                    moveTo(-w * 0.08f, cy - halfH + tilt)
                    lineTo(w * 1.08f, cy - halfH - tilt)
                    lineTo(w * 1.08f, cy + halfH - tilt)
                    lineTo(-w * 0.08f, cy + halfH + tilt)
                    close()
                }
                drawPath(
                    path = ribbon,
                    brush = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0f to Color(0xFF090812).copy(alpha = 0.90f),
                            0.50f to Color(0xFF130E1C).copy(alpha = 0.94f),
                            1f to Color(0xFF090812).copy(alpha = 0.88f),
                        )
                    )
                )

                // Top & bottom glowing katana slash borders
                drawLine(
                    color = accent.copy(alpha = 0.95f * p),
                    start = Offset(-w * 0.08f, cy - halfH + tilt),
                    end = Offset(w * 1.08f * p, cy - halfH - tilt),
                    strokeWidth = if (data.isUltimate) 8f else 5.5f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.92f * p),
                    start = Offset(-w * 0.08f, cy + halfH + tilt),
                    end = Offset(w * 1.08f * p, cy + halfH - tilt),
                    strokeWidth = if (data.isUltimate) 6f else 4f,
                    cap = StrokeCap.Round,
                )

                // Sweeping bright inner speed streak behind the kanji
                val streakPath = Path().apply {
                    moveTo(-w * 0.1f, cy + tilt * 0.85f)
                    lineTo(w * (0.15f + 0.95f * p), cy - tilt * 0.85f)
                }
                drawPath(
                    path = streakPath,
                    color = accent.copy(alpha = 0.30f * p),
                    style = Stroke(width = h * (if (data.isUltimate) 0.14f else 0.085f)),
                )

                // Thin ink slash lines for extra manga motion
                for (k in 0 until 3) {
                    val yOff = cy + ((k - 1) * h * 0.085f) + tilt * 0.55f
                    val xStart = w * (0.06f + k * 0.05f)
                    drawLine(
                        color = accent.copy(alpha = (0.22f - k * 0.05f) * p),
                        start = Offset(xStart, yOff + tilt * 0.55f),
                        end = Offset(w * (0.55f + 0.38f * p) - k * w * 0.04f, yOff - tilt * 0.55f),
                        strokeWidth = 2.5f,
                        cap = StrokeCap.Round,
                    )
                }
            }

            // Crisp giant calligraphy kanji + angled title lockup
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier
                    .rotate(-5.2f)
                    .padding(horizontal = 36.dp),
            ) {
                Text(
                    text = data.kanji,
                    fontSize = if (data.isUltimate) 108.sp else 82.sp,
                    fontWeight = FontWeight.Black,
                    color = accent,
                    style = MaterialTheme.typography.displayLarge.copy(
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.95f),
                            offset = Offset(6f, 6f),
                            blurRadius = 18f,
                        )
                    ),
                    modifier = Modifier.scale(kanjiScale.value),
                )

                Column(
                    modifier = Modifier
                        .offset { IntOffset(textSlide.value.roundToInt(), 0) }
                        .alpha(slashProgress.value),
                ) {
                    Text(
                        text = data.title,
                        fontSize = if (data.isUltimate) 40.sp else 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 4.sp,
                        color = Color.White,
                        style = MaterialTheme.typography.displayMedium.copy(
                            shadow = Shadow(
                                color = accent.copy(alpha = 0.85f),
                                offset = Offset(0f, 0f),
                                blurRadius = 22f,
                            )
                        ),
                    )
                    Text(
                        text = data.subtitle,
                        fontSize = if (data.isUltimate) 15.sp else 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 5.sp,
                        color = accent,
                    )
                }
            }
        }
    }
}
