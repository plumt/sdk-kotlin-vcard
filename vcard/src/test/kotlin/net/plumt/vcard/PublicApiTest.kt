package net.plumt.vcard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PublicApiTest {

    private fun sample(): VCard = VCard.builder()
        .familyName("홍").givenName("길동").displayName("길동이").company("예시상사").title("팀장")
        .addPhone("010-1234-5678").addPhone("02-123-4567", VCardPhoneType.Work)
        .addEmail("hong@example.com").address("서울").website("https://example.com").note("메모")
        .build()

    @Test fun `빌더는 모든 칸을 채우고 안 적은 칸은 빈 값이다`() {
        val card = sample()
        assertEquals("홍", card.familyName)
        assertEquals("길동", card.givenName)
        assertEquals("길동이", card.displayName)
        assertEquals("예시상사", card.company)
        assertEquals("팀장", card.title)
        assertEquals(listOf(VCardPhone("010-1234-5678"), VCardPhone("02-123-4567", VCardPhoneType.Work)), card.phones)
        assertEquals(listOf("hong@example.com"), card.emails)
        assertEquals("서울", card.address)
        assertEquals("https://example.com", card.website)
        assertEquals("메모", card.note)
        assertEquals(VCard(), VCard.builder().build())
    }

    @Test fun `phones·emails 는 목록을 통째로 정하고 복사해 둔다`() {
        val phones = mutableListOf(VCardPhone("1"))
        val emails = mutableListOf("a@b.co")
        val card = VCard.builder().phones(phones).emails(emails).build()
        phones += VCardPhone("2")
        emails += "c@d.co"
        assertEquals(listOf(VCardPhone("1")), card.phones)
        assertEquals(listOf("a@b.co"), card.emails)
    }

    @Test fun `toBuilder 는 같은 카드를 만들고 고친 칸만 바뀐다`() {
        val card = sample()
        assertEquals(card, card.toBuilder().build())
        val changed = card.toBuilder().givenName("영희").build()
        assertEquals("영희", changed.givenName)
        assertEquals(card.familyName, changed.familyName)
        assertEquals(card.phones, changed.phones)
    }

    @Test fun `카드 동등성·해시·문자열은 모든 칸을 본다`() {
        assertEquals(sample(), sample())
        assertEquals(sample().hashCode(), sample().hashCode())
        assertNotEquals(sample(), sample().toBuilder().note("다름").build())
        assertNotEquals(sample(), "x")
        assertTrue(sample().toString().contains("familyName=홍"))
    }

    @Test fun `전화번호 동등성·해시·문자열`() {
        assertEquals(VCardPhone("1"), VCardPhone("1", VCardPhoneType.Mobile))
        assertEquals(VCardPhone("1").hashCode(), VCardPhone("1").hashCode())
        assertNotEquals(VCardPhone("1"), VCardPhone("1", VCardPhoneType.Home))
        assertNotEquals(VCardPhone("1"), VCardPhone("2"))
        assertNotEquals(VCardPhone("1"), "1")
        assertEquals("VCardPhone(number=1, type=Work)", VCardPhone("1", VCardPhoneType.Work).toString())
    }

    @Test fun `전화 종류는 같은 인스턴스이고 목록은 정의 순서다`() {
        assertEquals(listOf(VCardPhoneType.Mobile, VCardPhoneType.Work, VCardPhoneType.Home), VCardPhoneType.values)
        assertEquals(listOf("Mobile", "Work", "Home"), VCardPhoneType.values.map { it.name })
        assertEquals("Home", VCardPhoneType.Home.toString())
    }

    @Test fun `결과 동등성·해시·문자열`() {
        val card = sample()
        assertEquals(VCardParseResult.Success(listOf(card)), VCardParseResult.Success(listOf(card)))
        assertEquals(VCardParseResult.Success(listOf(card)).hashCode(), VCardParseResult.Success(listOf(card)).hashCode())
        assertNotEquals(VCardParseResult.Success(listOf(card)), VCardParseResult.Failure(VCardParseError.Empty))
        assertEquals(card, VCardParseResult.Success(listOf(card, VCard())).card)
        assertTrue(VCardParseResult.Success(listOf(card)).toString().startsWith("Success(cards="))
        assertEquals(VCardParseResult.Failure(VCardParseError.NoCard), VCardParseResult.Failure(VCardParseError.NoCard))
        assertEquals(VCardParseResult.Failure(VCardParseError.NoCard).hashCode(), VCardParseResult.Failure(VCardParseError.NoCard).hashCode())
        assertNotEquals(VCardParseResult.Failure(VCardParseError.NoCard), VCardParseResult.Failure(VCardParseError.Empty))
        assertNotEquals(VCardParseResult.Failure(VCardParseError.NoCard), "x")
        assertEquals("Failure(error=NoCard)", VCardParseResult.Failure(VCardParseError.NoCard).toString())
    }

    @Test fun `실패 사유 문자열과 목록`() {
        assertEquals(
            listOf("Empty", "TooLong", "NoCard", "Unterminated", "NoContent"),
            VCardParseError.values.map { it.toString() },
        )
        // when 이 else 없이 다룬다 — 새 사유를 빠뜨리면 컴파일 오류다
        for (error in VCardParseError.values) {
            val label = when (error) {
                VCardParseError.Empty -> "e"
                VCardParseError.TooLong -> "t"
                VCardParseError.NoCard -> "n"
                VCardParseError.Unterminated -> "u"
                VCardParseError.NoContent -> "c"
            }
            assertTrue(label.isNotEmpty())
        }
    }

    @Test fun `FakeVCardCodec 은 진짜와 같게 동작하고 호출을 기록한다`() {
        val fake = FakeVCardCodec()
        val real = VCardCodec.create()
        val card = sample()
        assertEquals(real.encode(card), fake.encode(card))
        assertEquals(real.decode(real.encode(card)), fake.decode(real.encode(card)))
        assertEquals(listOf("encode", "decode"), fake.calls)
    }

    @Test fun `FakeVCardCodec 은 읽기 결과를 글별로 고정한다`() {
        val fake = FakeVCardCodec()
        val fixed = VCardParseResult.Failure(VCardParseError.TooLong)
        fake.setDecodeResult("abc", fixed)
        assertSame(fixed, fake.decode("abc"))
        assertEquals(VCardParseResult.Failure(VCardParseError.NoCard), fake.decode("other"))
    }

    @Test fun `상수는 문서와 같다`() {
        assertEquals("3.0", VCardCodec.VERSION)
        assertEquals(2_000_000, VCardCodec.MAX_INPUT_CHARS)
    }
}
