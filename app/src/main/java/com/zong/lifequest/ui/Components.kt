package com.zong.lifequest.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zong.lifequest.domain.dayName
import com.zong.lifequest.ui.theme.C
import com.zong.lifequest.ui.theme.body
import com.zong.lifequest.ui.theme.hud

/** 물결 없는 클릭 + 눌렀을 때 살짝 작아지는 손맛 */
@Composable
fun Modifier.press(enabled: Boolean = true, scaleTo: Float = 0.97f, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) scaleTo else 1f, spring(dampingRatio = 0.5f, stiffness = 900f), label = "press")
    return this.scale(sc).clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
}

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    color: Color = C.pn,
    pad: PaddingValues = PaddingValues(16.dp),
    radius: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(radius))
            .background(color)
            .padding(pad),
        content = content,
    )
}

@Composable
fun SecHeader(title: String, action: String? = null, trailing: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(title, style = body(16.sp, FontWeight.Bold, C.ink), modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = hud(13.sp, FontWeight.SemiBold, C.soft))
        if (action != null && onAction != null) {
            Text("$action ›", style = body(13.sp, color = C.soft), modifier = Modifier.press(onClick = onAction))
        }
    }
}

/** 차오르는 바. 빛줄기가 흐르고, 값이 바뀌면 튕기듯 차오른다 */
@Composable
fun HudBar(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 10.dp,
    track: Color = C.bg,
    sweep: Boolean = true,
) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), spring(dampingRatio = 0.55f, stiffness = 120f), label = "bar")
    val inf = rememberInfiniteTransition(label = "sweep")
    val sw by inf.animateFloat(-0.3f, 1.6f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "sw")
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(99.dp))
            .background(track),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(p)
                .clip(RoundedCornerShape(99.dp))
                .background(color)
                .drawWithContent {
                    drawContent()
                    if (sweep && p > 0.02f) {
                        val x = size.width * sw
                        drawRect(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, Color.White.copy(alpha = 0.5f), Color.Transparent),
                                startX = x - 60f, endX = x + 60f,
                            ),
                        )
                    }
                },
        )
    }
}

@Composable
fun Toggle(on: Boolean, onClick: () -> Unit) {
    val x by animateFloatAsState(if (on) 1f else 0f, tween(180, easing = FastOutSlowInEasing), label = "tg")
    Box(
        Modifier
            .size(50.dp, 30.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(if (on) C.amb else C.pn2)
            .press(onClick = onClick),
    ) {
        Box(
            Modifier
                .padding(3.dp)
                .offset(x = 20.dp * x)
                .size(24.dp)
                .clip(CircleShape)
                .background(if (on) Color.White else C.faint),
        )
    }
}

/** 두께가 있어서 누르면 실제로 눌려 내려가는 주 버튼 */
@Composable
fun PressButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = C.amb,
    shadow: Color = C.ambD,
    textColor: Color = C.onAmb,
    big: Boolean = false,
    icon: ImageVector? = null,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val depth = 4.dp
    val down by animateFloatAsState(if (pressed) 1f else 0f, tween(60), label = "down")
    Box(
        modifier
            .padding(bottom = depth)
            .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
            .drawWithContent {
                // 아래 두께 (버튼이 눌리면 이 위로 내려앉는다)
                drawRoundRect(
                    color = if (enabled) shadow else C.pn2,
                    topLeft = Offset(0f, depth.toPx()),
                    size = size,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(if (big) 16.dp.toPx() else 14.dp.toPx()),
                )
                drawContent()
            }
            .offset(y = depth * down)
            .clip(RoundedCornerShape(if (big) 16.dp else 14.dp))
            .background(if (enabled) color else C.pn2)
            .padding(horizontal = if (compact) 0.dp else if (big) 16.dp else 20.dp, vertical = if (compact) 8.dp else if (big) 16.dp else 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (icon != null) {
                Icon(icon, null, tint = if (enabled) textColor else C.faint, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text,
                style = if (compact) hud(22.sp, FontWeight.Bold, if (enabled) textColor else C.faint) else body(if (big) 17.sp else 16.sp, FontWeight.Bold, if (enabled) textColor else C.faint),
                maxLines = 1,
            )
        }
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, color: Color = C.pn2, textColor: Color = C.ink, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(color)
            .press(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = body(14.sp, FontWeight.Bold, textColor), maxLines = 1) }
}

@Composable
fun Chip(
    text: String,
    on: Boolean,
    dot: Color? = null,
    sub: String? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (on) C.amb else C.pn2)
            .press(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = body(13.5.sp, FontWeight.Bold, if (on) C.onAmb else C.ink))
        if (sub != null) {
            Spacer(Modifier.width(5.dp))
            Text(sub, style = hud(11.sp, FontWeight.SemiBold, if (on) C.onAmb else C.soft))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipRow(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
}

/** 월~일 요일 고르기 + 매일·평일·주말 단축 버튼 */
@Composable
fun DaysPicker(days: Set<Int>, allowEmpty: Boolean = false, onChange: (Set<Int>) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
        for (d in 1..7) {
            val on = d in days
            Box(
                Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (on) C.amb else C.pn2)
                    .press {
                        val n = if (on) days - d else days + d
                        if (n.isNotEmpty() || allowEmpty) onChange(n)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    dayName(d),
                    style = body(14.sp, FontWeight.Bold, if (on) C.onAmb else if (d == 7) C.sun else if (d == 6) C.sat else C.soft),
                )
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    ChipRow {
        Chip("매일", days.size == 7) { onChange((1..7).toSet()) }
        Chip("평일", days == setOf(1, 2, 3, 4, 5)) { onChange(setOf(1, 2, 3, 4, 5)) }
        Chip("주말", days == setOf(6, 7)) { onChange(setOf(6, 7)) }
        if (allowEmpty) Chip("한 번", days.isEmpty()) { onChange(emptySet()) }
    }
}

@Composable
fun FieldLabel(text: String, optional: Boolean = false, trailing: String? = null) {
    Row(Modifier.padding(top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.Bottom) {
        Text(text, style = body(13.sp, FontWeight.Bold, C.soft))
        if (optional) Text("  선택", style = body(11.sp, color = C.faint))
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            Text(trailing, style = hud(13.sp, FontWeight.Bold, C.amb))
        }
    }
}

@Composable
fun Field(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    number: Boolean = false,
    enabled: Boolean = true,
) {
    BasicTextField(
        value = value,
        onValueChange = { v -> onChange(if (number) v.filter { it.isDigit() }.take(12) else v) },
        enabled = enabled,
        singleLine = true,
        textStyle = TextStyle(fontSize = 16.sp, color = if (enabled) C.ink else C.faint),
        cursorBrush = SolidColor(C.amb),
        keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(C.bg)
            .border(1.dp, C.ln, RoundedCornerShape(12.dp))
            .padding(12.dp),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = body(16.sp, color = C.faint), maxLines = 1, overflow = TextOverflow.Ellipsis)
                inner()
            }
        },
    )
}

/** 누르면 시계·달력이 뜨는 칸 */
@Composable
fun PickerBox(text: String, modifier: Modifier = Modifier, placeholder: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(C.bg)
            .border(1.dp, C.ln, RoundedCornerShape(12.dp))
            .press(onClick = onClick)
            .padding(12.dp),
    ) { Text(text, style = hud(17.sp, FontWeight.SemiBold, if (placeholder) C.faint else C.ink)) }
}

@Composable
fun ListRow(text: String, value: String = "", danger: Boolean = false, onClick: () -> Unit) {
    Column {
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.ln))
        Row(
            Modifier
                .fillMaxWidth()
                .press(scaleTo = 0.99f, onClick = onClick)
                .padding(vertical = 13.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, style = body(15.sp, color = if (danger) C.red else C.ink), modifier = Modifier.weight(1f))
            if (value.isNotEmpty()) Text(value, style = body(13.sp, color = C.soft))
            Text(" ›", style = body(13.sp, color = C.soft))
        }
    }
}

@Composable
fun Preview(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .padding(top = 14.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(C.bg)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        content = content,
    )
}

@Composable
fun Dot(color: Color, size: Dp = 8.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

@Composable
fun CenterText(text: String, color: Color = C.soft) {
    Text(
        text, style = body(14.sp, color = color), textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 6.dp),
    )
}

@Composable
fun Divider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(C.ln))
}

@Composable
fun BoxScope.Badge(n: Int) {
    if (n <= 0) return
    Box(
        Modifier
            .align(Alignment.TopCenter)
            .offset(x = 12.dp, y = (-2).dp)
            .clip(RoundedCornerShape(99.dp))
            .background(C.red)
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) { Text("$n", style = body(10.5.sp, FontWeight.Bold, Color.White)) }
}
