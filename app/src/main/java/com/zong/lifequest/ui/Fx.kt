package com.zong.lifequest.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zong.lifequest.ui.theme.C
import com.zong.lifequest.ui.theme.HudFamily
import com.zong.lifequest.ui.theme.body
import com.zong.lifequest.ui.theme.hud
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** 화면 위에 그리는 연출: 날아가는 동전, 떠오르는 숫자, 불꽃 */
sealed class FxItem(val born: Long, val life: Long) {
    class Coin(born: Long, val from: Offset, val to: Offset, val delay: Long) : FxItem(born, 650 + delay)
    class Pop(born: Long, val at: Offset, val text: String, val color: Color) : FxItem(born, 1000)
    class Spark(born: Long, val at: Offset, val angle: Float, val dist: Float, val color: Color, life: Long) : FxItem(born, life)
    class Ring(born: Long, val at: Offset, val color: Color) : FxItem(born, 550)
}

class FxState {
    val items = mutableStateListOf<FxItem>()
    val anchors = HashMap<String, Rect>()
    var now by mutableLongStateOf(0L)
    var levelUp by mutableStateOf<Int?>(null)
    /** 큰 연출 (퍼펙트 데이, 주간 퀘스트 완료) */
    var banner by mutableStateOf<Pair<String, String>?>(null)

    private fun t() = System.currentTimeMillis()

    fun anchor(key: String): Offset? = anchors[key]?.center

    fun coins(from: Offset, to: Offset, n: Int) {
        val b = t()
        repeat(n) { i -> items += FxItem.Coin(b, from, to, i * 90L) }
    }

    fun pop(at: Offset, text: String, color: Color) {
        items += FxItem.Pop(t(), at, text, color)
    }

    fun sparks(at: Offset, colors: List<Color>, n: Int = 12, spread: Float = 60f) {
        val b = t()
        repeat(n) { i ->
            items += FxItem.Spark(
                b, at, (Random.nextFloat() * 2 * PI).toFloat(), 24f + Random.nextFloat() * spread,
                colors[i % colors.size], 550L + Random.nextLong(250),
            )
        }
        items += FxItem.Ring(b, at, colors.first())
    }
}

/** 이 화면 조각의 위치를 연출용으로 기억한다 (예: 저금통, 완료 버튼) */
fun Modifier.fxAnchor(fx: FxState, key: String): Modifier =
    this.onGloballyPositioned { fx.anchors[key] = it.boundsInRoot() }

@Composable
fun FxLayer(fx: FxState) {
    val measurer = rememberTextMeasurer()
    val active = fx.items.isNotEmpty()
    LaunchedEffect(active) {
        while (fx.items.isNotEmpty()) {
            withFrameMillis { }
            val n = System.currentTimeMillis()
            fx.now = n
            fx.items.removeAll { n - it.born > it.life }
        }
    }
    if (!active) return
    val now = fx.now
    val popStyle = TextStyle(fontFamily = HudFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    Canvas(Modifier.fillMaxSize()) {
        for (it in fx.items.toList()) {
            val age = (now - it.born).coerceAtLeast(0)
            when (it) {
                is FxItem.Coin -> {
                    val tt = ((age - it.delay) / 650f)
                    if (tt < 0f) continue
                    val k = easeInOut(min(1f, tt))
                    val dx = it.to.x - it.from.x
                    val dy = it.to.y - it.from.y
                    val h = -50f - min(80f, kotlin.math.abs(dy) * 0.25f)
                    val p = Offset(it.from.x + dx * k, it.from.y + dy * k + h * 4 * k * (1 - k))
                    val r = 9.dp.toPx() * (1.1f - 0.4f * k)
                    drawCircle(C.gold, r, p)
                    drawCircle(C.goldD, r, p, style = Stroke(2.dp.toPx()))
                    drawCircle(Color.White.copy(alpha = 0.55f), r * 0.35f, p + Offset(-r * 0.3f, -r * 0.35f))
                }
                is FxItem.Pop -> {
                    val k = age / 1000f
                    val alpha = if (k < 0.25f) k / 0.25f else 1f - (k - 0.25f) / 0.75f
                    val rise = if (k < 0.25f) 0.5f + 2f * k else 1f
                    val y = it.at.y - 40f * (k * 2.4f)
                    val layout = measurer.measure(it.text, popStyle.copy(color = it.color.copy(alpha = alpha.coerceIn(0f, 1f))))
                    val sc = if (k < 0.25f) 0.5f + rise * 0.5f else 1f
                    drawText(
                        layout,
                        topLeft = Offset(it.at.x - layout.size.width * sc / 2f, y - layout.size.height / 2f),
                    )
                }
                is FxItem.Spark -> {
                    val k = (age.toFloat() / it.life).coerceIn(0f, 1f)
                    val e = 1f - (1f - k) * (1f - k)
                    val p = it.at + Offset(cos(it.angle) * it.dist * e, sin(it.angle) * it.dist * e)
                    drawCircle(it.color.copy(alpha = 1f - k), 2.5.dp.toPx(), p)
                }
                is FxItem.Ring -> {
                    val k = (age / 550f).coerceIn(0f, 1f)
                    drawCircle(it.color.copy(alpha = 0.6f * (1f - k)), 14.dp.toPx() + 30.dp.toPx() * k, it.at, style = Stroke(3.dp.toPx() * (1f - k) + 0.5f))
                }
            }
        }
    }
}

private fun easeInOut(t: Float): Float = if (t < 0.5f) 2 * t * t else 1 - (-2 * t + 2) * (-2 * t + 2) / 2

/** 레벨업: 화면 가득 빛 + LEVEL UP */
@Composable
fun LevelUpModal(fx: FxState, onClose: () -> Unit) {
    val lv = fx.levelUp ?: return
    var shown by remember(lv) { mutableStateOf(false) }
    LaunchedEffect(lv) { shown = true }
    val sc by animateFloatAsState(if (shown) 1f else 0.6f, spring(dampingRatio = 0.45f, stiffness = 300f), label = "lv")
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.75f))
            .press(scaleTo = 1f, onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .scale(sc)
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.radialGradient(listOf(Color(0xFF3A2408), C.pn), radius = 600f))
                .padding(horizontal = 40.dp, vertical = 28.dp)
                .fxAnchor(fx, "levelbox"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("LEVEL UP", style = hud(14.sp, FontWeight.SemiBold, C.amb, 0.2.sp))
            Text("LV $lv", style = hud(60.sp, FontWeight.Bold, C.ink), modifier = Modifier.padding(vertical = 8.dp))
            Text("스탯 포인트 +1", style = body(14.sp, color = C.soft))
            Text("눌러서 닫기", style = body(12.sp, color = C.faint), modifier = Modifier.padding(top = 14.dp))
        }
    }
}

/** 퍼펙트 데이, 주간 퀘스트 완료처럼 가끔 오는 큰 순간 */
@Composable
fun BannerModal(fx: FxState, onClose: () -> Unit) {
    val b = fx.banner ?: return
    var shown by remember(b) { mutableStateOf(false) }
    LaunchedEffect(b) { shown = true; kotlinx.coroutines.delay(2600); onClose() }
    val sc by animateFloatAsState(if (shown) 1f else 0.6f, spring(dampingRatio = 0.5f, stiffness = 300f), label = "bn")
    Box(Modifier.fillMaxSize().press(scaleTo = 1f, onClick = onClose), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .scale(sc)
                .clip(RoundedCornerShape(24.dp))
                .background(C.pn2)
                .padding(horizontal = 30.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(b.first, style = hud(26.sp, FontWeight.Bold, C.amb, 0.1.sp))
            Text(b.second, style = body(14.sp, color = C.ink), modifier = Modifier.padding(top = 6.dp))
        }
    }
}
