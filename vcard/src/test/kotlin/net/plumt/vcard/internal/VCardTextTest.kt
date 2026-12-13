package net.plumt.vcard.internal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VCardTextTest {

    private fun octets(line: String) = line.toByteArray(Charsets.UTF_8).size

    @Test
    fun `이스케이프는 역슬래시·쉼표·세미콜론·줄바꿈을 막고 되돌리면 같다`() {
        val raw = "a\\b,c;d\ne\r\nf"
        val escaped = VCardText.escape(raw)
        assertEquals("a\\\\b\\,c\\;d\\ne\\nf", escaped)
        assertEquals("a\\b,c;d\ne\nf", VCardText.unescape(escaped))
    }

    @Test
    fun `모르는 이스케이프와 끝 역슬래시는 그대로 둔다`() {
        assertEquals("\\x\n\\", VCardText.unescape("\\x\\N\\"))
        assertEquals("a:b", VCardText.unescape("a\\:b"))
    }

    @Test
    fun `이스케이프된 구분자로는 나누지 않는다`() {
        assertEquals(listOf("a\\;b", "c", "", ""), VCardText.splitUnescaped("a\\;b;c;;", ';'))
        assertEquals(listOf("a\\\\", "b"), VCardText.splitUnescaped("a\\\\;b", ';'))
    }

    @Test
    fun `75 옥텟 이하는 접지 않고 76 옥텟부터 접는다`() {
        val exact = "A".repeat(75)
        assertEquals(exact, VCardText.fold(exact))
        val folded = VCardText.fold("A".repeat(76))
        assertEquals("A".repeat(75) + "\r\n " + "A", folded)
    }

    @Test
    fun `이어지는 줄은 앞 공백을 포함해 75 옥텟을 넘지 않는다`() {
        val folded = VCardText.fold("B".repeat(300))
        val lines = folded.split("\r\n")
        assertTrue(lines.all { octets(it) <= 75 })
        assertTrue(lines.drop(1).all { it.startsWith(" ") })
        assertEquals("B".repeat(300), lines.first() + lines.drop(1).joinToString("") { it.substring(1) })
    }

    @Test
    fun `한글 3 옥텟 문자를 쪼개지 않는다`() {
        // 'N:' 2 옥텟 + 한글 24자 72 옥텟 = 74, 다음 글자는 77 이 되어 접는다
        val line = "N:" + "가".repeat(30)
        val lines = VCardText.fold(line).split("\r\n")
        assertEquals("N:" + "가".repeat(24), lines[0])
        assertEquals(" " + "가".repeat(6), lines[1])
        lines.forEach { assertTrue(String(it.toByteArray(Charsets.UTF_8), Charsets.UTF_8) == it) }
    }

    @Test
    fun `4 옥텟 문자(서로게이트 쌍)를 쪼개지 않는다`() {
        val smile = String(Character.toChars(0x1F600))
        val line = "A".repeat(73) + smile
        assertEquals("A".repeat(73) + "\r\n " + smile, VCardText.fold(line))
    }

    @Test
    fun `펴기는 CRLF·LF·CR 과 공백·탭 이어짐을 모두 받는다`() {
        val lines = ContentLines.unfold("A:1\r\n 2\n\t3\rB:4")
        assertEquals(listOf("A:123", "B:4"), lines)
    }

    @Test
    fun `QUOTED-PRINTABLE 소프트 줄바꿈을 잇는다`() {
        val lines = ContentLines.unfold("NOTE;ENCODING=QUOTED-PRINTABLE:=EA=B0=80=\r\n=EB=82=98\r\nEND:VCARD")
        assertEquals(listOf("NOTE;ENCODING=QUOTED-PRINTABLE:=EA=B0=80=EB=82=98", "END:VCARD"), lines)
    }

    @Test
    fun `내용 줄은 그룹을 떼고 TYPE 과 맨 파라미터를 모은다`() {
        val line = ContentLines.parseLine("item1.tel;type=\"cell,voice\";PREF:010")!!
        assertEquals("TEL", line.name)
        assertEquals(setOf("CELL", "VOICE", "PREF"), line.types)
        assertEquals("010", line.value)
    }

    @Test
    fun `2점1 맨 QUOTED-PRINTABLE 과 CHARSET 을 읽는다`() {
        val line = ContentLines.parseLine("N;CHARSET=EUC-KR;QUOTED-PRINTABLE:=C8=AB")!!
        assertTrue(line.quotedPrintable)
        assertEquals("EUC-KR", line.charset)
        assertEquals(emptySet<String>(), line.types)
    }

    @Test
    fun `콜론이 없거나 이름이 비면 내용 줄이 아니다`() {
        assertNull(ContentLines.parseLine("abc"))
        assertNull(ContentLines.parseLine(":value"))
    }

    @Test
    fun `QUOTED-PRINTABLE 은 문자 집합대로 풀고 모르는 집합은 UTF-8 이다`() {
        assertEquals("가나", ContentLines.decodeQuotedPrintable("=EA=B0=80=EB=82=98", null))
        assertEquals("홍", ContentLines.decodeQuotedPrintable("=C8=AB", "EUC-KR"))
        assertEquals("가", ContentLines.decodeQuotedPrintable("=EA=B0=80", "NO-SUCH-CHARSET"))
        assertEquals("a=zz=", ContentLines.decodeQuotedPrintable("a=zz=", null))
    }
}
