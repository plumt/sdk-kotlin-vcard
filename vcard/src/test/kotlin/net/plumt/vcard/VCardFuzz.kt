package net.plumt.vcard

import kotlin.random.Random
import net.plumt.vcard.internal.VCardRules

/** 견고성·불변식 테스트가 같이 쓰는 시드 고정 무작위 입력. 깨진 예가 나오면 시드와 반복 번호로 다시 만든다. */
internal object VCardFuzz {

    /** vCard 문법·유니코드에서 사고가 잘 나는 조각. */
    val pieces = listOf(
        "\\", ",", ";", ":", "\n", "\r", "\r\n", "\t", " ", "=", "\"", "\\n", "\\,", "=0D=0A", "=ZZ",
        "😀", "👨\u200D👩\u200D👧", "🇰🇷", "한글", "홍길동", "𠀀", "e\u0301", "\u1112\u1161\u11AB", "\u3000", "\u00A0",
        "\u200B", "\u202A", "\uFEFF", "\u3164", "BEGIN:VCARD", "END:VCARD", "tel:", "TEL;TYPE=CELL:", "item1.",
        "QUOTED-PRINTABLE", "０１２", "＠", "@", ".", "+82", "-", "(", ")", "#", "a", "Z", "0", "9",
    )

    /** 서로게이트가 아닌 아무 코드 포인트. 미할당·사용자 정의 영역도 섞인다. */
    fun codePoint(random: Random): Int {
        while (true) {
            val cp = when (random.nextInt(4)) {
                0 -> random.nextInt(0x20, 0x7F)
                1 -> random.nextInt(0, 0x800)
                2 -> random.nextInt(0x800, 0x10000)
                else -> random.nextInt(0x10000, 0x110000)
            }
            if (cp !in Char.MIN_SURROGATE.code..Char.MAX_SURROGATE.code) return cp
        }
    }

    /** 조각·코드 포인트를 섞은 글. 가끔 아주 길다. */
    fun text(random: Random, maxParts: Int = 12): String = buildString {
        val parts = if (random.nextInt(50) == 0) random.nextInt(200, 3_000) else random.nextInt(0, maxParts)
        repeat(parts) {
            if (random.nextBoolean()) append(pieces.random(random)) else appendCodePoint(codePoint(random))
        }
    }

    fun card(random: Random): VCard = VCard(
        familyName = text(random),
        givenName = text(random),
        displayName = if (random.nextBoolean()) "" else text(random),
        company = text(random),
        title = text(random),
        phones = List(random.nextInt(0, 7)) {
            VCardPhone(text(random, maxParts = 6), VCardPhoneType.values.random(random))
        },
        emails = List(random.nextInt(0, 5)) { text(random, maxParts = 6) },
        address = text(random),
        website = text(random),
        note = if (random.nextInt(20) == 0) "x".repeat(10_000) + text(random) else text(random),
    )

    /**
     * `encode` 뒤 `decode` 가 돌려줘야 할 값. 정규화 정책(README "규칙과 근거")을 그대로 옮긴 것이다:
     * 다듬은 카드, `tel:` 접두어를 뗀 전화, 성·이름으로 만든 것과 같은 표시 이름은 비움, 모두 비면 `NoContent`.
     */
    fun expectedRoundTrip(card: VCard): VCardParseResult {
        val normalized = VCardRules.normalize(card)
        val withoutScheme = VCardRules.normalize(
            normalized.copy(
                phones = normalized.phones.map {
                    if (it.number.startsWith("tel:", ignoreCase = true)) it.copy(number = it.number.substring(4)) else it
                },
            ),
        )
        if (withoutScheme == VCard()) return VCardParseResult.Failure(VCardParseError.NoContent)
        val derived = VCardRules.joinName(withoutScheme.familyName, withoutScheme.givenName)
        val expected = if (withoutScheme.displayName == derived) withoutScheme.copy(displayName = "") else withoutScheme
        return VCardParseResult.Success(listOf(expected))
    }
}
