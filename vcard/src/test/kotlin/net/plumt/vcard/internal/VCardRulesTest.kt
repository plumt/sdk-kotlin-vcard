package net.plumt.vcard.internal

import net.plumt.vcard.VCard
import net.plumt.vcard.VCardPhone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VCardRulesTest {

    @Test
    fun `표시 이름이 있으면 그대로 쓰고 없으면 성과 이름으로 만든다`() {
        assertEquals("길동이", VCardRules.formattedName(VCard(familyName = "홍", givenName = "길동", displayName = " 길동이 ")))
        assertEquals("홍길동", VCardRules.formattedName(VCard(familyName = "홍", givenName = "길동")))
        assertEquals("John Smith", VCardRules.formattedName(VCard(familyName = "Smith", givenName = "John")))
    }

    @Test
    fun `한쪽이라도 한중일 문자면 붙이고 한쪽이 비면 다른 쪽만 쓴다`() {
        assertEquals("Kim민수", VCardRules.joinName("Kim", "민수"))
        assertEquals("山田太郎", VCardRules.joinName("山田", "太郎"))
        assertEquals("길동", VCardRules.joinName("", "길동"))
        assertEquals("Smith", VCardRules.joinName("Smith", ""))
        assertEquals("", VCardRules.joinName("", ""))
    }

    @Test
    fun `다듬기는 빈 줄을 버리고 주소 줄바꿈은 공백, 메모 줄바꿈은 둔다`() {
        val card = VCard(
            familyName = " 홍 ",
            phones = listOf(VCardPhone(" 010-1\n234 "), VCardPhone("   ")),
            emails = listOf("", " a@b.co "),
            address = "서울\r\n중구 ",
            website = " https://a.b\n/c ",
            note = " 첫 줄\r\n둘째 줄 ",
        )
        val normalized = VCardRules.normalize(card)
        assertEquals("홍", normalized.familyName)
        assertEquals(listOf(VCardPhone("010-1234")), normalized.phones)
        assertEquals(listOf("a@b.co"), normalized.emails)
        assertEquals("서울 중구", normalized.address)
        assertEquals("https://a.b/c", normalized.website)
        assertEquals("첫 줄\n둘째 줄", normalized.note)
    }
}
