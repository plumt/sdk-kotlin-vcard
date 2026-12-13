package net.plumt.vcard

import kotlin.random.Random
import net.plumt.vcard.internal.VCardRules
import net.plumt.vcard.internal.VCardText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 어떤 글·어떤 카드를 넣어도 죽거나 멈추지 않고, 실패는 값으로 나온다. 받은 `.vcf` 글은 아무 모양이나 올 수 있다.
 */
class VCardCodecRobustnessTest {

    private fun decode(text: String) = codec.decode(text)

    private fun card(text: String): VCard = (decode(text) as VCardParseResult.Success).card

    /** 성공이면 카드가 비지 않고 다듬은 상태다. 실패면 까닭이 있다. */
    private fun assertWellFormed(result: VCardParseResult, label: String) {
        when (result) {
            is VCardParseResult.Success -> {
                assertTrue(label, result.cards.isNotEmpty())
                result.cards.forEach {
                    assertTrue(label, it != VCard())
                    assertEquals(label, it, VCardRules.normalize(it))
                }
            }
            is VCardParseResult.Failure -> Unit
        }
    }

    @Test(timeout = 10_000)
    fun `무작위 바이트 1만 개를 어느 인코딩으로 읽어 넣어도 예외가 없다`() {
        val random = Random(SEED)
        repeat(10_000) { i ->
            val bytes = random.nextBytes(random.nextInt(0, 400))
            assertWellFormed(decode(String(bytes, Charsets.UTF_8)), "바이트 #$i utf8")
            assertWellFormed(decode(String(bytes, Charsets.ISO_8859_1)), "바이트 #$i latin1")
        }
    }

    @Test(timeout = 10_000)
    fun `vCard 조각을 무작위로 섞은 글 1만 개도 예외 없이 값으로 끝난다`() {
        val random = Random(SEED + 1)
        val grammar = VCardFuzz.pieces + listOf(
            "BEGIN:VCARD\r\n", "END:VCARD\r\n", "\r\n ", "\r\n\t", "N:", "FN:", "TEL:", "EMAIL:", "ORG:", "ADR:",
            "NOTE;ENCODING=QUOTED-PRINTABLE:", "N;CHARSET=EUC-KR;QUOTED-PRINTABLE:", ";TYPE=\"cell,voice\"", "=\r\n",
            "=E1=84", "=FF", "\\", "\r\n",
        )
        repeat(10_000) { i ->
            val text = buildString { repeat(random.nextInt(0, 60)) { append(grammar.random(random)) } }
            assertWellFormed(decode(text), "글 #$i")
        }
    }

    @Test(timeout = 10_000)
    fun `무작위 카드 쓰기는 예외가 없다`() {
        val random = Random(SEED + 2)
        repeat(3_000) { codec.encode(VCardFuzz.card(random)) }
    }

    @Test(timeout = 10_000)
    fun `짝이 깨진 서로게이트도 쓰기·읽기가 죽지 않는다`() {
        val broken = VCard(givenName = "a\uD83D", note = "\uDE00b\uD83D", phones = listOf(VCardPhone("1\uDC00")))
        val text = codec.encode(broken)
        assertWellFormed(decode(text), "외톨이 서로게이트")
        assertTrue(text.split("\r\n").all { it.toByteArray(Charsets.UTF_8).size <= VCardText.MAX_LINE_OCTETS })
    }

    @Test(timeout = 10_000)
    fun `BEGIN 만·END 만·중첩 BEGIN 은 까닭으로 나뉜다`() {
        assertEquals(VCardParseResult.Failure(VCardParseError.Unterminated), decode("BEGIN:VCARD\r\nFN:a\r\n"))
        assertEquals(VCardParseResult.Failure(VCardParseError.NoCard), decode("END:VCARD\r\nFN:a\r\n"))
        assertEquals(VCardParseResult.Failure(VCardParseError.NoCard), decode("FN:a"))
        assertEquals(VCardParseResult.Failure(VCardParseError.NoContent), decode("BEGIN:VCARD\r\nX-A:b\r\nEND:VCARD"))
        // 닫히기 전에 새 BEGIN 이 오면 앞 카드를 버린다. 짝 없는 바깥 END 는 무시한다
        val nested = "BEGIN:VCARD\r\nFN:a\r\nBEGIN:VCARD\r\nFN:b\r\nEND:VCARD\r\nEND:VCARD\r\n"
        assertEquals(VCardParseResult.Success(listOf(VCard(displayName = "b"))), decode(nested))
        assertEquals(VCardParseResult.Failure(VCardParseError.Empty), decode(" \r\n\t\u3000"))
    }

    @Test(timeout = 10_000)
    fun `접힌 줄이 파일 끝에서 끝나도 앞 줄에 붙는다`() {
        assertEquals(VCardParseResult.Failure(VCardParseError.Unterminated), decode("BEGIN:VCARD\r\nFN:a\r\n b"))
        assertEquals("ab", card("BEGIN:VCARD\r\nFN:a\r\n b\r\nEND:VCARD\r\n ").displayName)
        // 글 첫 줄이 공백으로 시작하면 이을 앞 줄이 없으니 그냥 한 줄이다
        assertEquals("a", card(" \r\nBEGIN:VCARD\r\nFN:a\r\nEND:VCARD").displayName)
    }

    @Test(timeout = 10_000)
    fun `줄 끝의 역슬래시는 글자로 남고 접혀 이어지면 이스케이프가 된다`() {
        assertEquals("a\\", card("BEGIN:VCARD\r\nFN:a\\\r\nEND:VCARD").displayName)
        assertEquals("a\nb", card("BEGIN:VCARD\r\nNOTE:a\\\r\n nb\r\nFN:x\r\nEND:VCARD").note)
        assertEquals("a\\q", card("BEGIN:VCARD\r\nFN:a\\q\r\nEND:VCARD").displayName)
    }

    @Test(timeout = 10_000)
    fun `깨진 QUOTED-PRINTABLE 은 글자로 남기거나 대체 문자로 푼다`() {
        val qp = { value: String -> card("BEGIN:VCARD\r\nNOTE;ENCODING=QUOTED-PRINTABLE:$value\r\nFN:x\r\nEND:VCARD").note }
        assertEquals("=ZZa", qp("=ZZa"))
        assertEquals("a=4", qp("a=4"))
        assertTrue(qp("=E1=84").let { it.isNotEmpty() && it.all { c -> c == '\uFFFD' } })
        assertTrue(qp("=C0=AF=FF").let { it.isNotEmpty() && it.all { c -> c == '\uFFFD' } })
        assertEquals("abc", qp("a=\r\n=\r\nb=\r\n=\r\nc"))
        // 원문 그대로 둔 이모지(서로게이트 쌍)가 ? 로 깨지지 않는다
        assertEquals("a😀A", qp("a😀=41"))
        // 끝의 = 은 소프트 줄바꿈이라 다음 줄(END)을 삼킨다 — 2.1 규칙대로다
        assertEquals(
            VCardParseResult.Failure(VCardParseError.Unterminated),
            decode("BEGIN:VCARD\r\nNOTE;QUOTED-PRINTABLE:a=\r\nEND:VCARD\r\n"),
        )
    }

    @Test(timeout = 10_000)
    fun `모르는 CHARSET 은 UTF-8, 아는 CHARSET 은 그대로, QP 가 아니면 무시한다`() {
        val qp = { charset: String -> card("BEGIN:VCARD\r\nN;CHARSET=$charset;QUOTED-PRINTABLE:=ED=99=8D;\r\nEND:VCARD") }
        assertEquals("홍", qp("NO-SUCH-CHARSET").familyName)
        assertEquals("홍", qp("\"\"").familyName)
        assertEquals("홍", qp("../../etc").familyName)
        assertEquals("홍", card("BEGIN:VCARD\r\nN;CHARSET=EUC-KR;QUOTED-PRINTABLE:=C8=AB;\r\nEND:VCARD").familyName)
        assertEquals("홍", card("BEGIN:VCARD\r\nN;CHARSET=EUC-KR:홍;\r\nEND:VCARD").familyName)
    }

    @Test(timeout = LINEAR_BUDGET_MS)
    fun `200만 자 경계 — 상한까지는 빨리 읽고 하나 넘으면 TooLong`() {
        val head = "BEGIN:VCARD\r\nNOTE:"
        val tail = "\r\nEND:VCARD\r\n"
        // 한 글자씩 접힌 줄 66만 개 — 이어 붙이기가 제곱 시간이면 여기서 시간이 넘는다
        val body = "\n a".repeat((VCardCodec.MAX_INPUT_CHARS - head.length - tail.length) / 3)
        val padded = head + body + "x".repeat(VCardCodec.MAX_INPUT_CHARS - head.length - body.length - tail.length) + tail
        assertEquals(VCardCodec.MAX_INPUT_CHARS, padded.length)
        assertTrue(decode(padded) is VCardParseResult.Success)
        assertEquals(VCardParseResult.Failure(VCardParseError.TooLong), decode(padded + "x"))
    }

    @Test(timeout = LINEAR_BUDGET_MS)
    fun `머리가 안 닫힌 QP 소프트 줄바꿈 수십만 개도 선형 시간에 끝난다`() {
        // 따옴표가 안 닫혀 머리 끝(:)을 못 찾는 줄이 = 로 끝나기를 45만 번 — 매번 처음부터 훑으면 여기서 멈춘다
        val text = "BEGIN:VCARD\r\nNOTE;X=\"" + "\r\n =".repeat(450_000) + "\r\nEND:VCARD"
        assertTrue(text.length < VCardCodec.MAX_INPUT_CHARS)
        assertEquals(VCardParseResult.Failure(VCardParseError.NoContent), decode(text))
        val qp = "BEGIN:VCARD\r\nNOTE;QUOTED-PRINTABLE:" + "a=\r\n".repeat(400_000) + "\r\nFN:x\r\nEND:VCARD"
        assertEquals(400_000, card(qp).note.length)
    }

    @Test(timeout = 10_000)
    fun `4점0 tel URI 의 이상한 값도 접두어 하나만 떼고 받는다`() {
        val tel = { value: String -> card("BEGIN:VCARD\r\nFN:x\r\nTEL;VALUE=uri:$value\r\nEND:VCARD").phones }
        assertEquals(listOf(VCardPhone("+82-10-1234-5678;ext=12")), tel("tel:+82-10-1234-5678;ext=12"))
        assertEquals(emptyList<VCardPhone>(), tel("tel:"))
        assertEquals(emptyList<VCardPhone>(), tel("TEL:  "))
        assertEquals(listOf(VCardPhone("tel:1")), tel("tel:tel:1"))
        assertEquals(listOf(VCardPhone("sip:a@b.co")), tel("sip:a@b.co"))
        assertEquals(listOf(VCardPhone("010")), tel("Tel:010"))
    }

    @Test(timeout = 10_000)
    fun `TEL 줄 10만 개도 모두 읽는다`() {
        val text = "BEGIN:VCARD\r\nFN:x\r\n" + "TEL;TYPE=WORK:1\r\n".repeat(100_000) + "END:VCARD\r\n"
        val phones = card(text).phones
        assertEquals(100_000, phones.size)
        assertTrue(phones.all { it == VCardPhone("1", VCardPhoneType.Work) })
    }

    @Test(timeout = 10_000)
    fun `속성 이름·파라미터·BEGIN 값의 대소문자를 가리지 않는다`() {
        val read = card(
            "begin:vcard\r\nVersion:3.0\r\nfN:x\r\nTel;type=Cell,voice:1\r\ntel;Type=work:2\r\n" +
                "Item1.Email;type=internet:a@b.co\r\nnote;encoding=quoted-printable:=41\r\nEnd:VCard\r\n",
        )
        assertEquals("x", read.displayName)
        assertEquals(listOf(VCardPhone("1"), VCardPhone("2", VCardPhoneType.Work)), read.phones)
        assertEquals(listOf("a@b.co"), read.emails)
        assertEquals("A", read.note)
    }

    @Test(timeout = 10_000)
    fun `콜론 없는 줄·이름 빈 줄·따옴표가 안 닫힌 줄은 건너뛴다`() {
        val read = card("BEGIN:VCARD\r\nFN\r\n:x\r\nTEL;TYPE=\"cell:010\r\n;;:y\r\nFN:ok\r\nEND:VCARD")
        assertEquals(VCard(displayName = "ok"), read)
    }

    private companion object {
        const val SEED = 20_261_208

        /** 선형이면 0.1 초 안팎, 고치기 전 제곱 시간 펴기는 8 초·100 초가 걸렸다. */
        const val LINEAR_BUDGET_MS = 2_000L
    }
}
