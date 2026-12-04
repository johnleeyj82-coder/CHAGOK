package com.zong.lifequest.domain

/**
 * 역지오코딩 결과를 홈 날씨 위에 띄울 짧은 지역 이름으로 바꾼다.
 * 예: "대한민국 서울특별시 강남구 역삼동 123-4" → "서울 강남구 역삼동"
 *     "대한민국 경기도 성남시 분당구 정자동 1" → "경기 성남시 분당구"
 * 주소 한 줄을 먼저 쓰고, 못 읽으면 시·도 / 시·군·구 / 동 칸으로 만든다.
 */
fun placeName(
    addressLine: String?,
    adminArea: String? = null,
    locality: String? = null,
    subLocality: String? = null,
    thoroughfare: String? = null,
): String {
    val fromLine = addressLine?.let { line ->
        line.split(' ', ',').map { it.trim() }.filter { it.isNotEmpty() && it != "대한민국" && it != "South Korea" && it != "Korea" }
            .takeWhile { isRegion(it) }
    }.orEmpty()
    val parts = fromLine.ifEmpty {
        listOfNotNull(adminArea, locality, subLocality, thoroughfare).map { it.trim() }.filter { it.isNotEmpty() && isRegion(it) }.distinct()
    }
    if (parts.isEmpty()) return ""
    return parts.mapIndexed { i, p -> if (i == 0) shortProvince(p) else p }.take(3).joinToString(" ")
}

private val regionEnd = listOf("특별시", "광역시", "특별자치시", "특별자치도", "도", "시", "군", "구", "읍", "면", "동", "가", "리")

/** 행정 구역 이름인지 (도로명·번지는 아님) */
private fun isRegion(t: String) = !t.first().isDigit() && (t.none { it.isDigit() } || t.endsWith("동") || t.endsWith("가")) && regionEnd.any { t.endsWith(it) } && !t.endsWith("로") && !t.endsWith("길")

private val provinces = mapOf(
    "서울특별시" to "서울", "부산광역시" to "부산", "대구광역시" to "대구", "인천광역시" to "인천",
    "광주광역시" to "광주", "대전광역시" to "대전", "울산광역시" to "울산", "세종특별자치시" to "세종",
    "경기도" to "경기", "강원도" to "강원", "강원특별자치도" to "강원", "충청북도" to "충북", "충청남도" to "충남",
    "전라북도" to "전북", "전북특별자치도" to "전북", "전라남도" to "전남", "경상북도" to "경북", "경상남도" to "경남",
    "제주특별자치도" to "제주",
)

private fun shortProvince(p: String) = provinces[p] ?: p
