package com.zong.lifequest.domain

/** 알림 글에서 뽑아낸 결제·입금 */
data class ParsedPay(
    val amount: Long,
    val merchant: String,
    val source: String,
    val kind: PayKind,
    val cancel: Boolean = false,
    /** 계좌 단서: 결제 수단 + 끝자리 (예: "우리 1234") */
    val acct: String = "",
    /** 알림에 찍힌 거래 후 잔액 */
    val balance: Long? = null,
)

/**
 * 카드사·은행·페이 앱의 알림 글을 읽어 금액, 가게, 결제 수단, 승인/취소/입금을 뽑는다.
 * 카드사마다 문구가 달라서 규칙 대신 '지울 것을 지우고 남은 말'을 가게 이름으로 본다.
 * 처리는 모두 폰 안에서 하고 어디로도 보내지 않는다.
 */
object PayParser {
    private val AMOUNT = Regex("""(?:₩\s*([0-9]{1,3}(?:,[0-9]{3})+|[0-9]+))|(?:([0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)\s*원)""")
    private val AMOUNT_ANY = Regex("""₩\s*[0-9,]+|[0-9][0-9,]*\s*원""")
    private val RUNNING = Regex("""(총\s*)?(누적|잔액|한도|잔여|사용가능|결제예정|이용가능)[^0-9₩]{0,8}(₩\s*[0-9,]+|[0-9][0-9,]*\s*원)""")
    private val BRACKET = Regex("""\[([^\]]{1,20})]""")
    private val DATE = Regex("""\d{1,4}[/.\-]\d{1,2}([/.\-]\d{1,2})?""")
    private val TIME = Regex("""\d{1,2}:\d{2}(:\d{2})?""")
    private val INSTALL = Regex("""\(?\s*(일시불|할부\s*\d*\s*개?월?|\d+\s*개월)\s*\)?""")
    private val MASKED = Regex("""\S*\*\S*""")
    private val CARDNO = Regex("""\(?\d{3,4}\)?""")
    private val ARROW = Regex("""[→>|·,]""")
    private val BALANCE = Regex("""잔액\s*[:：]?\s*₩?\s*([0-9][0-9,]*)\s*원?""")
    private val LAST_PAREN = Regex("""\((\d{3,4})\)""")
    private val LAST_MASK = Regex("""[0-9]*[*][0-9*\-]*?(\d{3,4})(?!\d)""")

    private val SPEND_WORDS = listOf("승인", "결제", "사용", "출금", "이체", "송금", "지불", "체크")
    private val INCOME_WORDS = listOf("입금", "받았", "보냄", "급여")
    private val PROMO_WORDS = listOf("광고", "혜택", "이벤트", "쿠폰", "할인", "적립", "캐시백", "추천", "최대", "당첨", "청구할인")

    private val STOP = setOf(
        "승인", "승인취소", "취소", "결제", "결제완료", "결제취소", "완료", "사용", "일시불", "체크", "체크카드", "신용", "신용카드", "국내", "해외",
        "입금", "출금", "이체", "송금", "입금완료", "출금완료", "님", "고객님", "누적", "잔액", "원", "알림", "카드", "승인알림", "결제알림",
        "내", "통장", "입출금통장", "계좌", "에서", "으로", "로", "보냄", "받음", "받았어요", "보냈어요", "했어요", "됐어요", "되었습니다",
        "승인되었습니다", "결제되었습니다", "입금되었습니다", "web발신", "[web발신]", "본인", "가족", "법인", "개인", "후불", "교통",
        // 카드사·은행 줄임말 ('우리(1234)승인' 같은 형식)
        "우리", "하나", "신한", "국민", "kb", "nh", "농협", "삼성", "현대", "롯데", "bc", "비씨", "씨티", "기업", "ibk", "sc", "수협", "광주", "전북", "경남", "부산", "대구", "제주",
    )
    /** '결제했어요', '입금됐어요' 처럼 핵심어로 시작하는 말은 가게 이름이 아니다 */
    private val KEY_PREFIX = listOf("승인", "결제", "입금", "출금", "사용", "취소", "이체", "송금", "일시불", "할부", "누적", "잔액")
    private val SOURCE_HINT = Regex("""(카드|은행|뱅크|Bank|bank|페이|Pay|pay|증권|토스|Toss|toss|캐피탈|저축|농협|신협|우체국|새마을)""")

    fun parse(title: String?, text: String?, appLabel: String = ""): ParsedPay? {
        val raw = listOfNotNull(title, text).joinToString("\n").trim()
        if (raw.isEmpty()) return null
        // '입출금통장'의 '출금'을 출금으로 잘못 읽지 않게
        val flat = raw.replace("입출금", "")
        val hasSpend = SPEND_WORDS.any { flat.contains(it) }
        val hasIncome = INCOME_WORDS.any { flat.contains(it) } && !flat.contains("출금")
        if (!hasSpend && !hasIncome) return null
        val cancel = raw.contains("취소")
        // 광고성 알림은 '승인'처럼 확실한 말이 없으면 건너뛴다
        if (PROMO_WORDS.any { raw.contains(it) } && !raw.contains("승인") && !raw.contains("입금") && !cancel) return null

        // 금액: 누적·잔액 금액은 빼고 첫 번째
        val noRunning = RUNNING.replace(raw, " ")
        val m = AMOUNT.find(noRunning) ?: return null
        val amount = (m.groupValues[1].ifEmpty { m.groupValues[2] }).replace(",", "").toLongOrNull() ?: return null
        if (amount <= 0) return null

        val kind = if (hasIncome && !raw.contains("승인") && !raw.contains("결제")) PayKind.INCOME else PayKind.SPEND

        // 결제 수단: [신한카드] 처럼 괄호 안, 없으면 '카드/은행'이 들어간 첫 낱말, 없으면 앱 이름
        val bracket = BRACKET.find(raw)?.groupValues?.get(1)?.takeIf { !it.equals("Web발신", true) }
        val hintWord = raw.split(Regex("""\s+""")).firstOrNull { SOURCE_HINT.containsMatchIn(it) && !AMOUNT_ANY.containsMatchIn(it) }
            ?.replace(Regex("""\d{3,4}.*$"""), "")
            ?.replace(Regex("""(승인|결제|취소|입금|출금).*$"""), "")
        val source = (bracket ?: hintWord ?: appLabel).trim().ifEmpty { appLabel }

        // 가게 이름은 본문에서 먼저 찾고, 없으면 제목에서 찾는다
        val body = text?.let { RUNNING.replace(it, " ") }.orEmpty()
        val merchant = extractMerchant(body, kind, appLabel).ifEmpty { extractMerchant(RUNNING.replace(title.orEmpty(), " "), kind, appLabel) }
        val balance = BALANCE.find(raw)?.groupValues?.get(1)?.replace(",", "")?.toLongOrNull()
        val last = LAST_PAREN.find(raw)?.groupValues?.get(1) ?: LAST_MASK.find(raw)?.groupValues?.get(1)
        val acct = listOfNotNull(source.takeIf { it.isNotBlank() }, last).joinToString(" ")
        return ParsedPay(amount, merchant, source, kind, cancel, acct, balance)
    }

    private fun extractMerchant(src: String, kind: PayKind, appLabel: String): String {
        var s = src.replace("(주)", " ").replace("㈜", " ")
        if (appLabel.isNotBlank()) s = s.replace(appLabel, " ")
        s = BRACKET.replace(s, " ")
        s = AMOUNT_ANY.replace(s, " ")
        s = DATE.replace(s, " ")
        s = TIME.replace(s, " ")
        s = INSTALL.replace(s, " ")
        s = MASKED.replace(s, " ")
        s = ARROW.replace(s, " ")
        s = s.replace("(", " ").replace(")", " ")
        val tokens = s.split(Regex("""\s+""")).map { cleanToken(it) }.filter { t ->
            t.length >= 2 || (t.isNotEmpty() && t.first().isLetter() && t.first().code > 0x3130)
        }.filter { t ->
            t.lowercase() !in STOP && KEY_PREFIX.none { k -> t.startsWith(k) } && !SOURCE_HINT.containsMatchIn(t) && !CARDNO.matches(t) && t.any { it.isLetter() }
        }
        if (tokens.isEmpty()) return ""
        // 입금은 보낸 사람이 앞에 오는 경우가 많고, 결제는 가게가 날짜 뒤에 붙는 경우가 많다
        return tokens.take(if (kind == PayKind.INCOME) 2 else 3).joinToString(" ").take(30)
    }

    private fun cleanToken(t0: String): String {
        var t = t0.trim().trim('.', ':', '-', '"', '\'', '!', '?')
        // '스타벅스에서' → '스타벅스', '홍길동님이' → '홍길동'
        for (suf in listOf("에서", "님이", "님께서", "님", "으로부터", "로부터", "에게서", "에게", "으로"))
            if (t.length > suf.length + 1 && t.endsWith(suf)) { t = t.dropLast(suf.length); break }
        // '6,500원결제' 같이 붙어 있는 꼬리말
        for (w in listOf("승인취소", "결제취소", "승인", "결제", "사용", "입금", "출금"))
            if (t.length > w.length && t.endsWith(w)) t = t.dropLast(w.length)
        return t
    }
}
