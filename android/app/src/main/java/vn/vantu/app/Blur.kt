package vn.vantu.app

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Mờ theo một chiều, bán kính tăng dần từ 0 tới mép trên hoặc mép dưới. Chạy hai lần: ngang rồi dọc. */
private const val SHADER = """
uniform shader content;
uniform float2 dir;
uniform float2 area;
uniform float top;
uniform float bottom;
uniform float radius;

half4 main(float2 p) {
    float k = max(1.0 - p.y / max(top, 1.0), (p.y - area.y + bottom) / max(bottom, 1.0));
    float r = smoothstep(0.0, 1.0, k) * radius;
    if (r < 0.5) return content.eval(p);
    half4 sum = half4(0.0);
    float weight = 0.0;
    for (int i = -10; i <= 10; i++) {
        float x = float(i) / 10.0;
        float w = exp(-3.0 * x * x);
        sum += content.eval(clamp(p + dir * x * r, float2(0.5), area - 0.5)) * w;
        weight += w;
    }
    return sum / weight;
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class EdgeBlur {
    private val passes = listOf(RuntimeShader(SHADER), RuntimeShader(SHADER))

    fun effect(width: Float, height: Float, top: Float, bottom: Float, radius: Float): RenderEffect {
        passes.forEachIndexed { i, s ->
            s.setFloatUniform("dir", if (i == 0) 1f else 0f, if (i == 0) 0f else 1f)
            s.setFloatUniform("area", width, height)
            s.setFloatUniform("top", top)
            s.setFloatUniform("bottom", bottom)
            s.setFloatUniform("radius", radius)
        }
        val (across, down) = passes.map { RenderEffect.createRuntimeShaderEffect(it, "content") }
        return RenderEffect.createChainEffect(down, across)
    }
}

internal val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/** Nội dung mờ dần về phía mép trên và mép dưới. Cần Android 13; máy cũ hơn chỉ có lớp phủ màu nền. */
fun Modifier.edgeBlur(top: Dp, bottom: Dp): Modifier = composed {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@composed this
    val blur = remember { runCatching { EdgeBlur() }.getOrNull() } ?: return@composed this
    graphicsLayer {
        if (size.width > 0 && size.height > 0) renderEffect = blur.effect(size.width, size.height, top.toPx(), bottom.toPx(), 24.dp.toPx()).asComposeRenderEffect()
    }
}
