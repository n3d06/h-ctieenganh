package vn.vantu.app

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class Mood { IDLE, THINK, HAPPY, SAD, CHEER }

private fun path(d: String): Path = PathParser().parsePathString(d).toPath()

private val Blue = Color(0xFF3F7CE0)
private val Deep = Color(0xFF2F66C4)
private val Navy = Color(0xFF1B3A78)
private val Ink = Color(0xFF14264D)
private val Pale = Color(0xFFDBE7FC)
private val Pink = Color(0xFFF4A6B0)
private val Horn = Color(0xFFF3DBA6)
private val Scarf = Color(0xFFF2B632)

/** Đường nét của Nghé trong khung 120x120, giống hệt mascot.js của trang web: sửa một nơi thì sửa cả hai. */
private object Shape {
    val body = path("M60 70C78 70 86 82 86 95C86 107 76 112 60 112C44 112 34 107 34 95C34 82 42 70 60 70Z")
    val earL = path("M32 38C22 30 10 32 6 40C12 50 24 52 33 48Z")
    val innerL = path("M28 40C21 36 15 37 12 40C16 45 23 46 29 45Z")
    val earR = path("M88 38C98 30 110 32 114 40C108 50 96 52 87 48Z")
    val innerR = path("M92 40C99 36 105 37 108 40C104 45 97 46 91 45Z")
    val horns = path("M46 20C34 20 26 14 25 3C15 14 20 32 38 32ZM74 20C86 20 94 14 95 3C105 14 100 32 82 32Z")
    val head = path("M60 16C84 16 95 30 95 47C95 67 81 78 60 78C39 78 25 67 25 47C25 30 36 16 60 16Z")
    val hair = path("M47 18C49 10 55 12 57 5C61 10 63 8 66 6C66 12 72 12 73 18C66 24 54 24 47 18Z")
    val shut = path("M37 43Q45 33 53 43M67 43Q75 33 83 43")
    val brow = path("M36 31L50 27M84 31L70 27")
    val smile = path("M53 67Q60 73 67 67")
    val frown = path("M53 71Q60 65 67 71")
    val laugh = path("M50 65Q60 68 70 65Q69 76 60 76Q51 76 50 65Z")
    val tongue = path("M54 73Q60 69 66 73Q63 76 60 76Q57 76 54 73Z")
    val tear = path("M86 47C91 54 91 58 86 58C81 58 81 54 86 47Z")
    val scarf = path("M40 75C52 82 68 82 80 75C83 79 82 83 79 85C67 91 53 91 41 85C38 83 37 79 40 75ZM68 86L79 84L80 98L70 97Z")
}

/** [talk] tăng mỗi lần app đọc một từ, Nghé sẽ mấp máy miệng theo. */
@Composable
fun Mascot(mood: Mood, modifier: Modifier = Modifier, size: Dp = 96.dp, talk: Int = 0) {
    val glad = mood == Mood.HAPPY || mood == Mood.CHEER
    val soft = spring<Float>(0.55f, Spring.StiffnessMediumLow)
    val armL by animateFloatAsState(if (glad) 105f else 0f, soft, label = "armL")
    val armR by animateFloatAsState(if (glad) -105f else if (mood == Mood.THINK) -226f else 0f, soft, label = "armR")
    val tilt by animateFloatAsState(when (mood) { Mood.THINK -> 6f; Mood.SAD -> -5f; else -> 0f }, soft, label = "tilt")
    val droop by animateFloatAsState(if (mood == Mood.SAD) 28f else 0f, soft, label = "droop")

    val life = rememberInfiniteTransition(label = "life")
    val breath by life.animateFloat(0f, 1f, infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath")
    val eyes by life.animateFloat(1f, 1f, infiniteRepeatable(keyframes { durationMillis = 4200; 1f at 3950; 0.08f at 4075; 1f at 4200 }), label = "blink")
    val flick by life.animateFloat(0f, 0f, infiniteRepeatable(keyframes { durationMillis = 5000; 0f at 4400; 16f at 4600; 0f at 4800 }), label = "flick")
    val fast by life.animateFloat(0f, 1f, infiniteRepeatable(tween(400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "fast")
    val drip by life.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = FastOutLinearInEasing)), label = "drip")

    val hop = remember { Animatable(0f) }
    LaunchedEffect(mood) { repeat(when (mood) { Mood.HAPPY -> 1; Mood.CHEER -> 4; else -> 0 }) { hop.snapTo(0f); hop.animateTo(1f, tween(650, easing = LinearEasing)) }; hop.snapTo(0f) }
    val mouth = remember { Animatable(0f) }
    LaunchedEffect(talk) { if (talk > 0) mouth.animateTo(0f, keyframes { durationMillis = 800; 1f at 100; 0.3f at 220; 1f at 340; 0.3f at 460; 0.9f at 600 }) }

    Canvas(modifier.size(size)) {
        val t = hop.value
        val up = if (t in 0.15f..0.85f) { val k = (t - 0.5f) / 0.35f; 14f * (1 - k * k) } else 0f
        val squash = if (t > 0f && t < 0.15f) t / 0.15f * 0.1f else if (t > 0.85f) (1 - t) / 0.15f * 0.06f else 0f
        withTransform({
            scale(this@Canvas.size.width / 120f, this@Canvas.size.height / 120f, Offset.Zero)
            translate(0f, -up)
            scale(1 + 0.02f * breath + squash, 1 - 0.025f * breath - squash, Offset(60f, 118f))
        }) {
            val wave = if (mood == Mood.CHEER) (fast - 0.5f) * 30f else 0f
            oval(Navy, 48f, 113f, 10f, 6f); oval(Navy, 72f, 113f, 10f, 6f)
            drawPath(Shape.body, Blue)
            oval(Pale, 60f, 98f, 15f, 12f)
            translate(0f, if (mood == Mood.SAD) 3f else 0f) {
                rotate(tilt, Offset(60f, 78f)) {
                    rotate(flick - droop, Offset(33f, 43f)) { drawPath(Shape.earL, Deep); drawPath(Shape.innerL, Pink) }
                    rotate(droop, Offset(87f, 43f)) { drawPath(Shape.earR, Deep); drawPath(Shape.innerR, Pink) }
                    drawPath(Shape.horns, Horn); drawPath(Shape.head, Blue); drawPath(Shape.hair, Navy)
                    oval(Pink, 33f, 57f, 5f, 5f); oval(Pink, 87f, 57f, 5f, 5f)
                    oval(Pale, 60f, 63f, 23f, 13f)
                    oval(Navy, 53f, 58f, 2.5f, 3f); oval(Navy, 67f, 58f, 2.5f, 3f)
                    if (glad) ink(Shape.shut) else scale(1f, eyes, Offset(60f, 42f)) {
                        oval(Color.White, 45f, 41f, 9f, 10f); oval(Color.White, 75f, 41f, 9f, 10f)
                        translate(if (mood == Mood.THINK) 2f else 0f, when (mood) { Mood.THINK -> -4f; Mood.SAD -> 3f; else -> 0f }) {
                            oval(Ink, 46f, 42f, 6f, 6f); oval(Ink, 74f, 42f, 6f, 6f)
                            oval(Color.White, 48f, 39.5f, 2f, 2f); oval(Color.White, 76f, 39.5f, 2f, 2f)
                        }
                    }
                    if (mood == Mood.SAD) {
                        ink(Shape.brow); ink(Shape.frown)
                        translate(0f, -2f + 18f * drip) { drawPath(Shape.tear, Color(0xFF8AC4FF), alpha = 1 - drip) }
                    } else if (glad || mouth.value > 0.05f) scale(1f, if (glad) 1f else mouth.value, Offset(60f, 65f)) {
                        drawPath(Shape.laugh, Ink); drawPath(Shape.tongue, Color(0xFFEF7F8D))
                    } else ink(Shape.smile)
                }
            }
            drawPath(Shape.scarf, Scarf)
            rotate(armL + wave, Offset(39f, 90f)) { arm(39f, 29f, 28f) }
            rotate(armR - wave, Offset(81f, 90f)) { arm(81f, 91f, 92f) }
        }
    }
}

private fun DrawScope.oval(c: Color, x: Float, y: Float, rx: Float, ry: Float) = drawOval(c, Offset(x - rx, y - ry), Size(rx * 2, ry * 2))
private fun DrawScope.ink(p: Path) = drawPath(p, Ink, style = Stroke(3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
private fun DrawScope.arm(from: Float, to: Float, tip: Float) {
    drawLine(Deep, Offset(from, 90f), Offset(to, 103f), 11f, StrokeCap.Round)
    drawLine(Navy, Offset(to, 103f), Offset(tip, 104f), 11f, StrokeCap.Round)
}
