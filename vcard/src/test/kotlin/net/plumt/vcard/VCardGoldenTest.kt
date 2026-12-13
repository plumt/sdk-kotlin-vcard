package net.plumt.vcard

import net.plumt.vcard.internal.VCardRules
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 대표 입력의 결과를 손으로 쓴 값으로 고정한다. 값은 RFC 2426·바이트 표를 보고 직접 셌다 — 코드 실행 결과를 베끼지 않았다.
 * 깨지면 연락처로 나가는 글이나 읽은 결과가 바뀐 것이다.
 * 의도한 변경이면 이 표와 README 의 규칙을 같이 고친다.
 */
class VCardGoldenTest {

    private fun lines(vararg line: String) = line.joinToString("") { "$it\r\n" }

    private fun single(text: String): VCard = (codec.decode(text) as VCardParseResult.Success).cards.single()

    // ---- 쓰기 ----

    @Test
    fun `필드마다 정해진 줄과 이스케이프로 쓴다`() {
        val card = VCard(
            familyName = "홍",
            givenName = "길동",
            company = "예시상사",
            title = "팀장",
            phones = listOf(VCardPhone("010-1234-5678"), VCardPhone("02-123-4567", VCardPhoneType.Work)),
            emails = listOf("hong@example.com"),
            address = "서울 중구 세종대로 110",
            website = "https://example.com/a?b=1,2;c",
            note = "a;b,c\\d\ne",
        )
        val expected = lines(
            "BEGIN:VCARD",
            "VERSION:3.0",
            "N:홍;길동;;;",
            "FN:홍길동",
            "ORG:예시상사",
            "TITLE:팀장",
            "TEL;TYPE=CELL:010-1234-5678",
            "TEL;TYPE=WORK:02-123-4567",
            "EMAIL;TYPE=INTERNET:hong@example.com",
            "ADR:;;서울 중구 세종대로 110;;;;",
            "URL:https://example.com/a?b=1,2;c",
            "NOTE:a\\;b\\,c\\\\d\\ne",
            "END:VCARD",
        )
        assertEquals(expected, codec.encode(card))
    }

    @Test
    fun `ASCII 는 75 옥텟에서 접고 이어지는 줄은 공백 하나로 시작한다`() {
        // "NOTE:" 5 옥텟 + x 70 개 = 75, 남은 x 10 개는 공백 뒤로
        val text = codec.encode(VCard(displayName = "A", note = "x".repeat(80)))
        assertEquals(
            lines("BEGIN:VCARD", "VERSION:3.0", "N:;;;;", "FN:A", "NOTE:" + "x".repeat(70), " " + "x".repeat(10), "END:VCARD"),
            text,
        )
    }

    @Test
    fun `한글 3 옥텟·이모지 4 옥텟은 글자 경계에서 접는다`() {
        // "FN:" 3 + 가 24 자 × 3 = 75. 25번째 가는 다음 줄
        assertEquals(
            lines("BEGIN:VCARD", "VERSION:3.0", "N:;;;;", "FN:" + "가".repeat(24), " " + "가".repeat(6), "END:VCARD"),
            codec.encode(VCard(displayName = "가".repeat(30))),
        )
        // "FN:a" 4 + 이모지 17 자 × 4 = 72. 18번째는 76 이 되어 다음 줄
        assertEquals(
            lines("BEGIN:VCARD", "VERSION:3.0", "N:;;;;", "FN:a" + "😀".repeat(17), " " + "😀".repeat(3), "END:VCARD"),
            codec.encode(VCard(displayName = "a" + "😀".repeat(20))),
        )
    }

    @Test
    fun `URL 은 역슬래시만 막고 쉼표·세미콜론은 그대로 쓴다`() {
        val text = codec.encode(VCard(displayName = "A", website = "http://a/b\\c?x=1,2;3"))
        assertEquals(true, text.contains("\r\nURL:http://a/b\\\\c?x=1,2;3\r\n"))
    }

    // ---- 읽기: 손으로 쓴 vCard ----

    @Test
    fun `3점0 기본 카드 — 구조화 ORG·ADR, 여러 종류 TEL, 이스케이프`() {
        val text = lines(
            "BEGIN:VCARD",
            "VERSION:3.0",
            "N:홍;길동;;;",
            "FN:홍길동",
            "ORG:예시상사;영업부",
            "TITLE:팀장",
            "TEL;TYPE=CELL:010-1234-5678",
            "TEL;TYPE=WORK,VOICE:02-123-4567",
            "EMAIL;TYPE=INTERNET:hong@example.com",
            "ADR;TYPE=WORK:;;서울 중구 세종대로 110;;;;",
            "URL:https://example.com/a?b=1,2",
            "NOTE:첫 줄\\n둘째 줄\\, 쉼표\\; 세미콜론 \\\\ 역슬래시",
            "END:VCARD",
        )
        val expected = VCard(
            familyName = "홍",
            givenName = "길동",
            company = "예시상사 영업부",
            title = "팀장",
            phones = listOf(VCardPhone("010-1234-5678"), VCardPhone("02-123-4567", VCardPhoneType.Work)),
            emails = listOf("hong@example.com"),
            address = "서울 중구 세종대로 110",
            website = "https://example.com/a?b=1,2",
            note = "첫 줄\n둘째 줄, 쉼표; 세미콜론 \\ 역슬래시",
        )
        assertEquals(expected, single(text))
    }

    @Test
    fun `공백·탭으로 접힌 줄을 펴고 표시 이름이 다르면 남긴다`() {
        val text = lines(
            "BEGIN:VCARD",
            "VERSION:3.0",
            "N:Smith;John;;;",
            "FN:Johnny",
            "NOTE:This is a long note that has been fol",
            " ded across two lines and con",
            "\ttinues with a tab",
            "EMAIL:JOHN@EXAMPLE.COM",
            "END:VCARD",
        )
        val expected = VCard(
            familyName = "Smith",
            givenName = "John",
            displayName = "Johnny",
            emails = listOf("JOHN@EXAMPLE.COM"),
            note = "This is a long note that has been folded across two lines and continues with a tab",
        )
        assertEquals(expected, single(text))
    }

    @Test
    fun `이스케이프 한가운데서 접혀도 편 뒤에 푼다`() {
        val text = lines("BEGIN:VCARD", "FN:홍길", " 동", "NOTE:a\\", " nb\\", " ,c", "END:VCARD")
        assertEquals(VCard(displayName = "홍길동", note = "a\nb,c"), single(text))
    }

    @Test
    fun `2점1 QUOTED-PRINTABLE UTF-8 과 소프트 줄바꿈, 맨 타입`() {
        // 홍 = ED 99 8D, 길 = EA B8 B8, 동 = EB 8F 99, 안녕 = EC 95 88 EB 85 95, 하세요 = ED 95 98 EC 84 B8 EC 9A 94
        val text = lines(
            "BEGIN:VCARD",
            "VERSION:2.1",
            "N;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:=ED=99=8D;=EA=B8=B8=EB=8F=99;;;",
            "FN;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:=ED=99=8D=EA=B8=B8=EB=8F=99",
            "TEL;CELL;PREF:010-1111-2222",
            "TEL;WORK;FAX:02-333-4444",
            "NOTE;ENCODING=QUOTED-PRINTABLE:=EC=95=88=EB=85=95=",
            "=ED=95=98=EC=84=B8=EC=9A=94",
            "END:VCARD",
        )
        val expected = VCard(
            familyName = "홍",
            givenName = "길동",
            phones = listOf(VCardPhone("010-1111-2222"), VCardPhone("02-333-4444", VCardPhoneType.Work)),
            note = "안녕하세요",
        )
        assertEquals(expected, single(text))
    }

    @Test
    fun `2점1 QUOTED-PRINTABLE EUC-KR`() {
        // EUC-KR 홍 = C8 AB, 길 = B1 E6, 동 = B5 BF
        val text = lines(
            "BEGIN:VCARD",
            "VERSION:2.1",
            "N;CHARSET=EUC-KR;ENCODING=QUOTED-PRINTABLE:=C8=AB;=B1=E6=B5=BF",
            "END:VCARD",
        )
        assertEquals(VCard(familyName = "홍", givenName = "길동"), single(text))
    }

    @Test
    fun `4점0 따옴표 TYPE 과 tel URI`() {
        val text = lines(
            "BEGIN:VCARD",
            "VERSION:4.0",
            "FN:Jane Doe",
            "N:Doe;Jane;;;",
            "TEL;VALUE=uri;TYPE=\"cell,voice\":tel:+82-10-1234-5678",
            "TEL;VALUE=uri;TYPE=home:tel:+82-2-123-4567",
            "EMAIL;TYPE=work:jane@example.com",
            "END:VCARD",
        )
        val expected = VCard(
            familyName = "Doe",
            givenName = "Jane",
            phones = listOf(VCardPhone("+82-10-1234-5678"), VCardPhone("+82-2-123-4567", VCardPhoneType.Home)),
            emails = listOf("jane@example.com"),
        )
        assertEquals(expected, single(text))
    }

    @Test
    fun `iOS 식 그룹 접두어와 이스케이프된 콜론`() {
        val text = lines(
            "BEGIN:VCARD",
            "VERSION:3.0",
            "N:;;;;",
            "FN:Acme",
            "ORG:Acme;",
            "item1.URL;type=pref:http\\://acme.example",
            "item1.X-ABLabel:_\$!<HomePage>!\$_",
            "END:VCARD",
        )
        assertEquals(VCard(displayName = "Acme", company = "Acme", website = "http://acme.example"), single(text))
    }

    // ---- 입력 검사 ----

    @Test
    fun `전화번호 표 — 다듬은 값`() {
        // 원문 to (다듬은 번호, 입력 검사 통과 여부 — 검사는 앱 몫이라 값만 본다). 다듬은 번호가 null 이면 빈 줄로 버려진다
        val table = listOf(
            "010-1234-5678" to ("010-1234-5678" to true),
            "+82 10-1234-5678" to ("+82 10-1234-5678" to true),
            "(02) 123-4567" to ("(02) 123-4567" to true),
            "02.123.4567" to ("02.123.4567" to true),
            "010 1234 5678 #123" to ("010 1234 5678 #123" to true),
            "*77" to ("*77" to true),
            "０１０－１２３４－５６７８" to ("010-1234-5678" to true),
            "\u202A010-1234-5678\u202C" to ("010-1234-5678" to true),
            "010\u200B1234" to ("0101234" to true),
            "010\r\n1234" to ("0101234" to true),
            "١٢٣" to ("١٢٣" to true),
            "+82-10-1234-5678 ext 12" to ("+82-10-1234-5678 ext 12" to false),
            "+82-10-1234-5678;ext=12" to ("+82-10-1234-5678;ext=12" to false),
            "010\t1234" to ("010\t1234" to false),
            "abc" to ("abc" to false),
            "--" to ("--" to false),
            "+" to ("+" to false),
        )
        for ((raw, want) in table) {
            val card = VCardRules.normalize(VCard(givenName = "a", phones = listOf(VCardPhone(raw))))
            assertEquals(raw, listOf(VCardPhone(want.first)), card.phones)
        }
        for (blank in listOf("", "   ", "\u3000", "\u200B", "\r\n")) {
            assertEquals(blank, emptyList<VCardPhone>(), VCardRules.normalize(VCard(phones = listOf(VCardPhone(blank)))).phones)
        }
    }

    @Test
    fun `이메일 표 — 다듬은 값`() {
        val table = listOf(
            "hong@example.com" to ("hong@example.com" to true),
            "HONG@EXAMPLE.COM" to ("HONG@EXAMPLE.COM" to true),
            "홍@사례.한국" to ("홍@사례.한국" to true),
            "user@xn--3e0b707e.kr" to ("user@xn--3e0b707e.kr" to true),
            " a@b.co " to ("a@b.co" to true),
            "ａ＠ｂ．ｃｏ" to ("a@b.co" to true),
            "\u200Ba@b.co\uFEFF" to ("a@b.co" to true),
            "a@b.co." to ("a@b.co." to false),
            "a@@b.co" to ("a@@b.co" to false),
            "a@b@c.co" to ("a@b@c.co" to false),
            "@b.co" to ("@b.co" to false),
            "a@" to ("a@" to false),
            "a@b" to ("a@b" to false),
            "a @b.co" to ("a @b.co" to false),
            "a@.b.co" to ("a@.b.co" to false),
        )
        for ((raw, want) in table) {
            assertEquals(raw, listOf(want.first), VCardRules.normalize(VCard(emails = listOf(raw))).emails)
        }
    }

    @Test
    fun `이름·회사·직함·메모의 CR 은 LF 로 맞추고 쓰고 읽어도 같다`() {
        val card = VCard(familyName = "a\r\nb", givenName = "c\rd", company = "x\ry", title = "t\r\nu", note = "n\ro")
        val normalized = VCardRules.normalize(card)
        assertEquals(VCard(familyName = "a\nb", givenName = "c\nd", company = "x\ny", title = "t\nu", note = "n\no"), normalized)
        assertEquals(VCardParseResult.Success(listOf(normalized)), codec.decode(codec.encode(card)))
    }
}
