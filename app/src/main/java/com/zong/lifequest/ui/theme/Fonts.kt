package com.zong.lifequest.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.zong.lifequest.R

/** 계기판 숫자용 글꼴 (Chakra Petch, OFL). 한글은 폰 기본 글꼴을 쓴다 */
val HudFamily = FontFamily(
    Font(R.font.chakra_petch_medium, FontWeight.Medium),
    Font(R.font.chakra_petch_semibold, FontWeight.SemiBold),
    Font(R.font.chakra_petch_bold, FontWeight.Bold),
)
