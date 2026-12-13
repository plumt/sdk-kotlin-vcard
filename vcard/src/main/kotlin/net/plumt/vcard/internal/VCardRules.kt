package net.plumt.vcard.internal

import net.plumt.vcard.VCard
import net.plumt.vcard.VCardPhone

/** 표시 이름과 쓰기·읽기 전 다듬기 규칙. 순수 함수만 둔다. */
internal object VCardRules {

    /** 표시 이름. [VCard.displayName] 이 있으면 그것, 없으면 성·이름으로 만든다. */
    fun formattedName(card: VCard): String =
        card.displayName.trim().ifEmpty { joinName(card.familyName.trim(), card.givenName.trim()) }

    /**
     * 성·이름을 잇는다. 한쪽이라도 한글·한자·가나가 있으면 붙여 "성이름", 아니면 "이름 성".
     * 한쪽이 비면 다른 쪽만 돌려준다.
     */
    fun joinName(family: String, given: String): String = when {
        family.isEmpty() -> given
        given.isEmpty() -> family
        hasCjk(family) || hasCjk(given) -> family + given
        else -> "$given $family"
    }

    /**
     * 직렬화 전에 다듬는다. 모든 칸 앞뒤 공백을 지우고, 빈 전화·이메일 줄을 버리고,
     * 주소·웹사이트·전화·이메일의 줄바꿈을 지운다(주소는 공백으로 바꾼다). 이름·회사·직함·메모의 줄바꿈은
     * LF 하나로 맞춘다 — 쓰기가 CRLF·CR 을 `\n` 으로 쓰므로 그래야 쓰고 읽은 값이 같다.
     * 전화·이메일은 보이지 않는 서식 문자(방향 표시·폭 없는 공백 등)를 지우고 NFKC 로 전각 문자를 반각으로 바꾼다.
     */
    fun normalize(card: VCard): VCard = VCard(
        familyName = VCardCleaning.text(card.familyName),
        givenName = VCardCleaning.text(card.givenName),
        displayName = VCardCleaning.text(card.displayName),
        company = VCardCleaning.text(card.company),
        title = VCardCleaning.text(card.title),
        phones = card.phones
            .map { VCardPhone(VCardCleaning.contactValue(it.number), it.type) }
            .filter { it.number.isNotEmpty() },
        emails = card.emails.map(VCardCleaning::contactValue).filter { it.isNotEmpty() },
        address = VCardCleaning.oneLine(card.address),
        website = VCardCleaning.stripBreaks(card.website),
        note = VCardCleaning.text(card.note),
    )

    private fun hasCjk(text: String): Boolean = text.codePoints().anyMatch { codePoint ->
        when (Character.UnicodeScript.of(codePoint)) {
            Character.UnicodeScript.HANGUL,
            Character.UnicodeScript.HAN,
            Character.UnicodeScript.HIRAGANA,
            Character.UnicodeScript.KATAKANA,
            -> true
            else -> false
        }
    }
}
