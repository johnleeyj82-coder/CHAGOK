package com.zong.lifequest.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** 시안의 선 아이콘을 그대로 옮긴 것 (24×24, 선 굵기 2) */
object Ic {
    private fun line(name: String, d: String, w: Float = 2f): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
            pathData = addPathNodes(d),
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = w,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()

    val home = line("home", "M3 11 12 4l9 7v9h-6v-6H9v6H3z", 2.2f)
    val quest = line("quest", "M9 6h11M9 12h11M9 18h11M4 6h.01M4 12h.01M4 18h.01")
    val stat = line("stat", "M5 20V10M12 20V4M19 20v-7")
    val book = line("book", "M3 7h18v12H3zM3 11h18M7 15h4")
    val alarm = line("alarm", "M12 21a8 8 0 1 0 0-16 8 8 0 0 0 0 16zM12 9v4l2.5 2M4 4 2 6M20 4l2 2")
    val plus = line("plus", "M12 5v14M5 12h14", 2.4f)
    val check = line("check", "M5 12.5l4.5 4.5L19 7.5", 3.2f)
    val close = line("close", "M7 7l10 10M17 7 7 17", 3f)
    val me = line("me", "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4 21c1.2-4 4.2-6 8-6s6.8 2 8 6")
    val music = line("music", "M9 18V5l11-2v13M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0zM20 16a3 3 0 1 1-6 0 3 3 0 0 1 6 0z")
    val bell = line("bell", "M6 8a6 6 0 1 1 12 0c0 7 3 9 3 9H3s3-2 3-9M10 21h4")
    val spot = line("spot", "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM7.5 9.5c3-1 6.5-.7 9 .8M8 12.8c2.4-.7 5.2-.4 7.2.8M8.6 15.8c1.9-.5 4-.3 5.6.6")
    val info = line("info", "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 11v5M12 8h.01")
    val chev = line("chev", "M9 6l6 6-6 6")
    val back = line("back", "M15 6l-6 6 6 6")
    val pin = line("pin", "M12 21s7-6.2 7-11.5a7 7 0 0 0-14 0C5 14.8 12 21 12 21zM12 12a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z")
    val drop = line("drop", "M12 3s6 6.5 6 11a6 6 0 0 1-12 0c0-4.5 6-11 6-11z")
}
