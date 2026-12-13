package net.plumt.vcard

import net.plumt.vcard.internal.VCardRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VCardCodecTest {

    private val full = VCard(
        familyName = "홍",
        givenName = "길동",
        displayName = "홍 대리",
        company = "예시상사; 본사",
        title = "개발팀장",
        phones = listOf(
            VCardPhone("010-1234-5678"),
            VCardPhone("02-123-4567", VCardPhoneType.Work),
            VCardPhone("031-000-0000", VCardPhoneType.Home),
        ),
        emails = listOf("gildong@example.com", "hong@example.co.kr"),
        address = "서울 중구 세종대로 110, 3층",
        website = "https://example.com/a?b=1",
        note = "첫 줄\n둘째 줄 \\ 끝",
    )

    private fun success(text: String) = codec.decode(text) as VCardParseResult.Success

    private fun failure(text: String) = (codec.decode(text) as VCardParseResult.Failure).error

    @Test
    fun `쓰기는 3점0 필수 줄과 CRLF 줄끝을 갖는다`() {
        val text = codec.encode(VCard(givenName = "John", familyName = "Smith"))
        assertEquals(
            "BEGIN:VCARD\r\nVERSION:3.0\r\nN:Smith;John;;;\r\nFN:John Smith\r\nEND:VCARD\r\n",
            text,
        )
    }

    @Test
    fun `쓰기는 필드별 줄과 이스케이프를 쓰고 CHARSET 을 넣지 않는다`() {
        val lines = codec.encode(full).split("\r\n")
        assertTrue("ORG:예시상사\\; 본사" in lines)
        assertTrue("TEL;TYPE=CELL:010-1234-5678" in lines)
        assertTrue("TEL;TYPE=WORK:02-123-4567" in lines)
        assertTrue("TEL;TYPE=HOME:031-000-0000" in lines)
        assertTrue("EMAIL;TYPE=INTERNET:gildong@example.com" in lines)
        assertTrue("ADR:;;서울 중구 세종대로 110\\, 3층;;;;" in lines)
        assertTrue("URL:https://example.com/a?b=1" in lines)
        assertTrue("NOTE:첫 줄\\n둘째 줄 \\\\ 끝" in lines)
        assertTrue(lines.none { "CHARSET" in it })
    }

    @Test
    fun `긴 값은 75 옥텟으로 접혀 나가고 읽으면 같은 값이다`() {
        val card = VCard(givenName = "가", note = "나".repeat(100))
        val text = codec.encode(card)
        assertTrue(text.split("\r\n").all { it.toByteArray(Charsets.UTF_8).size <= 75 })
        assertEquals(card, success(text).card)
    }

    @Test
    fun `쓴 것을 읽으면 다듬은 카드와 같다`() {
        assertEquals(VCardRules.normalize(full), success(codec.encode(full)).card)
    }

    @Test
    fun `표시 이름이 성·이름으로 만든 것과 같으면 읽을 때 비운다`() {
        val card = success(codec.encode(VCard(familyName = "홍", givenName = "길동"))).card
        assertEquals("", card.displayName)
        assertEquals("홍길동", VCardRules.formattedName(card))
    }

    @Test
    fun `2점1 QUOTED-PRINTABLE 과 맨 타입을 읽는다`() {
        val text = listOf(
            "BEGIN:VCARD",
            "VERSION:2.1",
            "N;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:=ED=99=8D;=EA=B8=B8=EB=8F=99;;;",
            "FN;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:=ED=99=8D=EA=B8=B8=EB=8F=99",
            "TEL;CELL;PREF:010-1111-2222",
            "TEL;WORK;VOICE:02-111-2222",
            "NOTE;ENCODING=QUOTED-PRINTABLE:=EC=B2=AB=",
            "=EC=A4=84=0A=EB=91=98",
            "PHOTO;ENCODING=BASE64;TYPE=JPEG:/9j/4AAQ",
            "",
            "END:VCARD",
        ).joinToString("\r\n")
        val card = success(text).card
        assertEquals("홍", card.familyName)
        assertEquals("길동", card.givenName)
        assertEquals("", card.displayName)
        assertEquals(
            listOf(VCardPhone("010-1111-2222"), VCardPhone("02-111-2222", VCardPhoneType.Work)),
            card.phones,
        )
        assertEquals("첫줄\n둘", card.note)
    }

    @Test
    fun `4점0 의 따옴표 타입과 tel URI 를 읽는다`() {
        val text = "BEGIN:VCARD\nVERSION:4.0\nFN:Jane Doe\nTEL;VALUE=uri;TYPE=\"home,voice\":tel:+1-555-0100\n" +
            "EMAIL;TYPE=work:jane@example.com\nEND:VCARD\n"
        val card = success(text).card
        assertEquals("Jane Doe", card.displayName)
        assertEquals(listOf(VCardPhone("+1-555-0100", VCardPhoneType.Home)), card.phones)
        assertEquals(listOf("jane@example.com"), card.emails)
    }

    @Test
    fun `종류가 없거나 모르는 전화는 휴대폰, CELL 이 WORK 보다 앞선다`() {
        val text = "BEGIN:VCARD\nFN:a\nTEL:1\nTEL;TYPE=FAX:2\nTEL;TYPE=WORK,CELL:3\nEND:VCARD"
        assertEquals(
            listOf(VCardPhone("1"), VCardPhone("2"), VCardPhone("3")),
            success(text).card.phones,
        )
    }

    @Test
    fun `구조화 ORG·ADR 는 빈 칸을 빼고 공백으로 잇는다`() {
        val text = "BEGIN:VCARD\nFN:a\nORG:회사;개발팀\nADR;TYPE=work:;;세종대로 110;중구;서울;04524;\nEND:VCARD"
        val card = success(text).card
        assertEquals("회사 개발팀", card.company)
        assertEquals("세종대로 110 중구 서울 04524", card.address)
    }

    @Test
    fun `한 값 필드는 처음 것을 쓰고 모르는 필드는 버린다`() {
        val text = "BEGIN:VCARD\nFN:첫째\nFN:둘째\nX-CUSTOM:무시\nBDAY:2000-01-01\nNOTE:a\nNOTE:b\nEND:VCARD"
        val card = success(text).card
        assertEquals(VCard(displayName = "첫째", note = "a"), card)
    }

    @Test
    fun `여러 장은 순서대로 모두 읽고 첫 장을 card 로 준다`() {
        val text = codec.encode(VCard(givenName = "A")) + codec.encode(VCard(givenName = "B"))
        val result = success(text)
        assertEquals(listOf("A", "B"), result.cards.map { it.givenName })
        assertEquals("A", result.card.givenName)
    }

    @Test
    fun `닫히지 않은 뒷장과 빈 장은 버리고 나머지를 돌려준다`() {
        val text = "BEGIN:VCARD\nEND:VCARD\nBEGIN:VCARD\nFN:A\nEND:VCARD\nBEGIN:VCARD\nFN:B"
        assertEquals(listOf(VCard(displayName = "A")), success(text).cards)
    }

    @Test
    fun `읽을 카드가 없으면 까닭을 값으로 준다`() {
        assertEquals(VCardParseError.Empty, failure("  \r\n"))
        assertEquals(VCardParseError.NoCard, failure("MECARD:N:홍;;"))
        assertEquals(VCardParseError.Unterminated, failure("BEGIN:VCARD\nFN:A"))
        assertEquals(VCardParseError.NoContent, failure("BEGIN:VCARD\nVERSION:3.0\nX-A:b\nEND:VCARD"))
    }

    @Test
    fun `길이 상한을 넘으면 TooLong 이고 상한까지는 읽는다`() {
        val head = "BEGIN:VCARD\nFN:A\nEND:VCARD\n"
        val atLimit = head + " ".repeat(VCardCodec.MAX_INPUT_CHARS - head.length)
        assertEquals(1, success(atLimit).cards.size)
        assertEquals(VCardParseError.TooLong, failure("$atLimit "))
    }
}
