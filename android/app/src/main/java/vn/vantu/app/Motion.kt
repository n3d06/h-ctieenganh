package vn.vantu.app

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.random.Random

// Mọi chuyển động đi qua Animatable/tween nên tự tắt khi máy tắt hiệu ứng chuyển động.
val Swift = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

/** Trồi lên lần lượt khi màn hình mở. Chỉ chạy một lần, cuộn đi cuộn lại không lặp. */
fun Modifier.rise(order: Int = 0, pop: Boolean = false): Modifier = composed {
    var seen by rememberSaveable { mutableStateOf(order > 14) }
    val p = remember { Animatable(if (seen) 1f else 0f) }
    LaunchedEffect(Unit) { seen = true; p.animateTo(1f, tween(380, order * 35, if (pop) CubicBezierEasing(0.3f, 1.6f, 0.5f, 1f) else Swift)) }
    graphicsLayer {
        alpha = p.value.coerceIn(0f, 1f)
        if (pop) { scaleX = 0.6f + 0.4f * p.value; scaleY = scaleX } else translationY = (1 - p.value) * 16.dp.toPx()
    }
}

/** Nút lún nhẹ khi nhấn. */
fun Modifier.pressable(source: InteractionSource): Modifier = composed {
    val down by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (down) 0.96f else 1f, spring(0.5f, Spring.StiffnessMedium), label = "press")
    graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Lắc ngang mỗi khi [trigger] chuyển sang true. */
fun Modifier.shake(trigger: Boolean): Modifier = composed {
    val x = remember { Animatable(0f) }
    LaunchedEffect(trigger) { if (trigger) x.animateTo(0f, keyframes { durationMillis = 420; -10f at 70; 9f at 150; -6f at 240; 4f at 330 }) }
    graphicsLayer { translationX = x.value.dp.toPx() }
}

@Composable
fun CountUp(n: Int, style: TextStyle = LocalTextStyle.current, color: Color = Color.Unspecified, modifier: Modifier = Modifier) {
    val v = remember { Animatable(0f) }
    LaunchedEffect(n) { v.animateTo(n.toFloat(), tween(800, easing = Swift)) }
    Text(fmt(if (v.isRunning) v.value.roundToInt() else if (v.value == 0f) 0 else n), modifier, color, style = style)
}

@Composable
fun Bar(value: Float, modifier: Modifier = Modifier, height: Dp = 8.dp, order: Int = 0) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(value) { p.animateTo(value, tween(650, if (p.value == 0f) order * 30 else 0, Swift)) }
    val back = MaterialTheme.colorScheme.surfaceVariant
    val front = Solid
    Canvas(modifier.fillMaxWidth().height(height)) {
        val r = CornerRadius(4.dp.toPx())
        drawRoundRect(back, cornerRadius = r)
        if (p.value > 0f) drawRoundRect(front, size = Size(maxOf(size.height, size.width * p.value), size.height), cornerRadius = r)
    }
}

/** Dấu đúng hoặc dấu sai được vẽ dần. */
@Composable
fun DrawnMark(right: Boolean, color: Color, modifier: Modifier = Modifier) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) }
    Canvas(modifier.size(24.dp)) {
        val u = size.width / 24
        fun line(x1: Float, y1: Float, x2: Float, y2: Float, from: Float, to: Float) {
            val k = ((p.value - from) / (to - from)).coerceIn(0f, 1f)
            if (k > 0) drawLine(color, Offset(x1 * u, y1 * u), Offset((x1 + (x2 - x1) * k) * u, (y1 + (y2 - y1) * k) * u), 3 * u, StrokeCap.Round)
        }
        if (right) { line(5f, 12.5f, 10f, 17.5f, 0f, 0.35f); line(10f, 17.5f, 19.5f, 7f, 0.35f, 1f) }
        else { line(6f, 6f, 18f, 18f, 0f, 0.5f); line(18f, 6f, 6f, 18f, 0.5f, 1f) }
    }
}

private class Bit(val x: Float, val top: Float, val spin: Float, val color: Color)

/** Giấy màu bung lên một lần khi xong lượt. */
@Composable
fun Confetti() {
    val p = remember { Animatable(0f) }
    val bits = remember {
        val colors = listOf(Color(0xFF1D5FD1), Color(0xFF8AB6FF), Color(0xFF2F9E62), Color(0xFFE8A317))
        List(48) { Bit(Random.nextFloat() - 0.5f, 0.3f + Random.nextFloat() * 0.45f, Random.nextFloat() * 900 - 450, colors[it % 4]) }
    }
    LaunchedEffect(Unit) { p.animateTo(1f, tween(2200, easing = LinearEasing)) }
    if (p.value > 0f && p.value < 1f) Canvas(Modifier.fillMaxSize()) {
        val t = p.value
        for (b in bits) {
            val up = if (t < 0.35f) { val k = 1 - t / 0.35f; b.top * (1 - k * k) } else { val k = (t - 0.35f) / 0.65f; b.top - k * k * (b.top + 0.4f) }
            val spread = 1 - (1 - minOf(1f, t / 0.5f)).let { it * it }
            val at = Offset(size.width * (0.5f + b.x * spread * 1.1f), size.height * (0.75f - up))
            rotate(b.spin * t, at) { drawRect(b.color, at, Size(8.dp.toPx(), 12.dp.toPx())) }
        }
    }
}
