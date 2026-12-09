package dev.flagboot.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

private fun DrawScope.wave(
    startX: Float,
    endX: Float,
    color: Color,
    phase: Float,
    amplitude: Float,
    wavelength: Float,
    strokeWidth: Float
) {
    if (endX - startX < 1f) return
    val centerY = size.height / 2f
    val path = Path()
    var x = startX
    path.moveTo(x, centerY + amplitude * sin((x / wavelength) * 2f * PI.toFloat() - phase))
    while (x < endX) {
        x = (x + 2f).coerceAtMost(endX)
        path.lineTo(x, centerY + amplitude * sin((x / wavelength) * 2f * PI.toFloat() - phase))
    }
    drawPath(path, color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

@Composable
private fun wavePhase(): Float {
    val transition = rememberInfiniteTransition(label = "wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )
    return phase
}

@Composable
fun WavyProgress(progress: Float?, modifier: Modifier = Modifier) {
    val active = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.secondaryContainer
    val phase = wavePhase()
    val slide = rememberInfiniteTransition(label = "slide").animateFloat(
        initialValue = -0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "slideValue"
    )
    val shown by animateFloatAsState(progress ?: 0f, label = "progress")
    Canvas(modifier = modifier.fillMaxWidth().height(16.dp)) {
        val stroke = 4.dp.toPx()
        val amplitude = 3.dp.toPx()
        val wavelength = 24.dp.toPx()
        val gap = 6.dp.toPx()
        val pad = stroke / 2f
        val width = size.width
        if (progress == null) {
            drawLine(track, Offset(pad, size.height / 2f), Offset(width - pad, size.height / 2f), stroke, StrokeCap.Round)
            val from = (slide.value * width).coerceIn(pad, width - pad)
            val to = ((slide.value + 0.35f) * width).coerceIn(pad, width - pad)
            wave(from, to, active, phase, amplitude, wavelength, stroke)
        } else {
            val edge = (pad + (width - 2f * pad) * shown.coerceIn(0f, 1f))
            wave(pad, edge, active, phase, amplitude, wavelength, stroke)
            if (edge + gap < width - pad) {
                drawLine(track, Offset(edge + gap, size.height / 2f), Offset(width - pad, size.height / 2f), stroke, StrokeCap.Round)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WavySlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    modifier: Modifier = Modifier
) {
    val active = MaterialTheme.colorScheme.primary
    val inactive = MaterialTheme.colorScheme.secondaryContainer
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        steps = steps,
        modifier = modifier,
        thumb = {
            Box(
                Modifier
                    .size(width = 4.dp, height = 28.dp)
                    .background(active, RoundedCornerShape(2.dp))
            )
        },
        track = { state ->
            val phase = wavePhase()
            val span = state.valueRange.endInclusive - state.valueRange.start
            val fraction = if (span <= 0f) 0f else ((state.value - state.valueRange.start) / span).coerceIn(0f, 1f)
            Canvas(Modifier.fillMaxWidth().height(28.dp)) {
                val stroke = 4.dp.toPx()
                val amplitude = 3.dp.toPx()
                val wavelength = 24.dp.toPx()
                val gap = 8.dp.toPx()
                val pad = stroke / 2f
                val edge = pad + (size.width - 2f * pad) * fraction
                wave(pad, edge - gap, active, phase, amplitude, wavelength, stroke)
                if (edge + gap < size.width - pad) {
                    drawLine(
                        inactive,
                        Offset(edge + gap, size.height / 2f),
                        Offset(size.width - pad, size.height / 2f),
                        stroke,
                        StrokeCap.Round
                    )
                }
            }
        }
    )
}
