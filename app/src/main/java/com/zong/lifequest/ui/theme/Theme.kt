package com.zong.lifequest.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.zong.lifequest.domain.Cat

/** 프로젝트 헤일메리 톤: 우주 검정, 건메탈 패널, 타우 세티 앰버, HUD 시안, 골드 */
object C {
    val page = Color(0xFF06080B)
    val bg = Color(0xFF0A0E13)
    val pn = Color(0xFF121820)
    val pn2 = Color(0xFF18202A)
    val ln = Color(0xFF232D39)
    val ink = Color(0xFFF1ECE3)
    val soft = Color(0xFF8E99A6)
    val faint = Color(0xFF5D6875)
    val amb = Color(0xFFFFA940)
    val ambD = Color(0xFFC4721A)
    val onAmb = Color(0xFF1D1004)
    val cy = Color(0xFF5AD8E6)
    val gold = Color(0xFFFFCB5C)
    val goldD = Color(0xFFC48F1C)
    val aq = Color(0xFF6FE0BD)
    val stone = Color(0xFFC2A383)
    val red = Color(0xFFFF5A4E)
    val sun = Color(0xFFFF8A80)
    val sat = Color(0xFF8AB4FF)
}

val Cat.col: Color get() = Color(color)

fun hud(size: TextUnit, weight: FontWeight = FontWeight.Bold, color: Color = Color.Unspecified, spacing: TextUnit = 0.02.em) =
    TextStyle(fontFamily = HudFamily, fontWeight = weight, fontSize = size, color = color, letterSpacing = spacing)

fun body(size: TextUnit = 15.sp, weight: FontWeight = FontWeight.Normal, color: Color = Color.Unspecified) =
    TextStyle(fontSize = size, fontWeight = weight, color = color, letterSpacing = (-0.01).em)

@Composable
fun LifeQuestTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = C.amb, onPrimary = C.onAmb, secondary = C.cy, background = C.bg, onBackground = C.ink,
            surface = C.pn, onSurface = C.ink, surfaceVariant = C.pn2, onSurfaceVariant = C.soft, error = C.red, outline = C.ln,
        ),
        content = content,
    )
}
