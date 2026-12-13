package net.plumt.vcard.internal

import net.plumt.vcard.VCard
import net.plumt.vcard.VCardCodec
import net.plumt.vcard.VCardParseError
import net.plumt.vcard.VCardParseResult
import net.plumt.vcard.VCardPhone
import net.plumt.vcard.VCardPhoneType

/** [VCardCodec] 의 기본 구현. 상태가 없다. */
internal class DefaultVCardCodec : VCardCodec {

    /**
     * [card] 를 다듬어(`VCardRules.normalize`) vCard 3.0 글로 쓴다. 끝 줄도 CRLF 로 끝난다.
     * 이름 검사는 하지 않는다. 이름이 비면 `FN:` 이 빈 채로 나간다.
     */
    override fun encode(card: VCard): String {
        val c = VCardRules.normalize(card)
        val esc = VCardText::escape
        val lines = buildList {
            add("BEGIN:VCARD")
            add("VERSION:${VCardCodec.VERSION}")
            add("N:${esc(c.familyName)};${esc(c.givenName)};;;")
            add("FN:${esc(VCardRules.formattedName(c))}")
            if (c.company.isNotEmpty()) add("ORG:${esc(c.company)}")
            if (c.title.isNotEmpty()) add("TITLE:${esc(c.title)}")
            c.phones.forEach { add("TEL;TYPE=${it.type.token()}:${esc(it.number)}") }
            c.emails.forEach { add("EMAIL;TYPE=INTERNET:${esc(it)}") }
            if (c.address.isNotEmpty()) add("ADR:;;${esc(c.address)};;;;")
            // URL 은 uri 값이라 `,` `;` 는 두고(RFC 2426 §3.6.8) 역슬래시만 막는다. 읽기가 모든 값의 이스케이프를
            // 풀기 때문이다(iOS·안드로이드 리더도 같다). 줄바꿈은 normalize 가 지웠다
            if (c.website.isNotEmpty()) add("URL:${c.website.replace("\\", "\\\\")}")
            if (c.note.isNotEmpty()) add("NOTE:${esc(c.note)}")
            add("END:VCARD")
        }
        return lines.joinToString(separator = "") { VCardText.fold(it) + VCardText.CRLF }
    }

    /**
     * vCard 글을 읽는다. `BEGIN:VCARD` ~ `END:VCARD` 로 닫힌 카드를 **모두** 글 순서대로 돌려준다.
     * 닫히지 않은 카드와 아는 필드가 모두 빈 카드는 버린다. 읽을 카드가 없으면 [VCardParseResult.Failure].
     */
    override fun decode(text: String): VCardParseResult {
        if (text.isBlank()) return VCardParseResult.Failure(VCardParseError.Empty)
        if (text.length > VCardCodec.MAX_INPUT_CHARS) return VCardParseResult.Failure(VCardParseError.TooLong)
        val scan = DeckScan().apply { ContentLines.unfold(text).forEach(::accept) }
        if (scan.cards.isNotEmpty()) return VCardParseResult.Success(scan.cards)
        val error = when {
            !scan.sawBegin -> VCardParseError.NoCard
            scan.closed == 0 -> VCardParseError.Unterminated
            else -> VCardParseError.NoContent
        }
        return VCardParseResult.Failure(error)
    }

    private fun VCardPhoneType.token(): String = when (this) {
        VCardPhoneType.Work -> "WORK"
        VCardPhoneType.Home -> "HOME"
        else -> "CELL"
    }
}

/** 논리 줄을 차례로 받아 `BEGIN`~`END` 사이를 카드로 모은다. 닫히기 전에 새 `BEGIN` 이 오면 앞 카드를 버린다. */
private class DeckScan {
    val cards = mutableListOf<VCard>()
    var sawBegin = false
        private set
    var closed = 0
        private set
    private var current: CardReader? = null

    fun accept(line: String) {
        val content = ContentLines.parseLine(line) ?: return
        val isCardMarker = content.value.trim().equals(CARD_MARKER, ignoreCase = true)
        val reader = current
        when {
            content.name == "BEGIN" && isCardMarker -> {
                sawBegin = true
                current = CardReader()
            }
            content.name == "END" && isCardMarker && reader != null -> {
                closed++
                reader.build()?.let(cards::add)
                current = null
            }
            else -> reader?.read(content)
        }
    }

    private companion object {
        const val CARD_MARKER = "VCARD"
    }
}

/** 카드 한 장을 내용 줄로 채운다. 한 값만 받는 필드는 처음 나온 값을 쓴다. */
private class CardReader {
    private var name: List<String>? = null
    private val firstValues = mutableMapOf<String, String>()
    private val phones = mutableListOf<VCardPhone>()
    private val emails = mutableListOf<String>()

    fun read(line: ContentLine) {
        when (line.name) {
            "N" -> if (name == null) name = components(line)
            "TEL" -> phones += VCardPhone(text(line).removeTelScheme(), phoneType(line.types))
            "EMAIL" -> emails += text(line)
            "ORG", "ADR" -> firstValues.putIfAbsent(line.name, joined(line))
            in SINGLE_TEXT -> firstValues.putIfAbsent(line.name, text(line))
        }
    }

    /** 다듬은 카드. 아는 필드가 모두 비면 null. 표시 이름이 성·이름으로 만든 이름과 같으면 비운다. */
    fun build(): VCard? {
        val card = VCardRules.normalize(
            VCard(
                familyName = name?.getOrNull(0).orEmpty(),
                givenName = name?.getOrNull(1).orEmpty(),
                displayName = value("FN"),
                company = value("ORG"),
                title = value("TITLE"),
                phones = phones,
                emails = emails,
                address = value("ADR"),
                website = value("URL"),
                note = value("NOTE"),
            ),
        )
        if (card == VCard()) return null
        val derived = VCardRules.joinName(card.familyName, card.givenName)
        return if (card.displayName == derived) card.copy(displayName = "") else card
    }

    private fun value(key: String): String = firstValues[key].orEmpty()

    private fun decoded(line: ContentLine, raw: String): String {
        val plain = if (line.quotedPrintable) ContentLines.decodeQuotedPrintable(raw, line.charset) else raw
        return VCardText.unescape(plain)
    }

    private fun text(line: ContentLine): String = decoded(line, line.value)

    private fun components(line: ContentLine): List<String> =
        VCardText.splitUnescaped(line.value, ';').map { decoded(line, it).trim() }

    private fun joined(line: ContentLine): String = components(line).filter { it.isNotEmpty() }.joinToString(" ")

    private fun phoneType(types: Set<String>): VCardPhoneType = when {
        "CELL" in types -> VCardPhoneType.Mobile
        "WORK" in types -> VCardPhoneType.Work
        "HOME" in types -> VCardPhoneType.Home
        else -> VCardPhoneType.Mobile
    }

    private fun String.removeTelScheme(): String =
        if (startsWith(TEL_SCHEME, ignoreCase = true)) substring(TEL_SCHEME.length) else this

    private companion object {
        const val TEL_SCHEME = "tel:"
        val SINGLE_TEXT = setOf("FN", "TITLE", "URL", "NOTE")
    }
}
