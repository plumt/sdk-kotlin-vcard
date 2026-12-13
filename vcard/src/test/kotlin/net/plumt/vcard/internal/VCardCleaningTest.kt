package net.plumt.vcard.internal

import net.plumt.vcard.VCardParseResult
import net.plumt.vcard.codec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VCardCleaningTest {

    /** 정규식 `\s*[\r\n]+\s*` 를 쓰던 때의 결과(기준). 짧은 입력에서만 대조한다. */
    private fun oldReplace(v: String, r: String) = v.replace(Regex("\\s*[\\r\\n]+\\s*"), r).trim()

    @Test fun `짧은 입력에서 옛 정규식과 결과가 같다`() {
        val alphabet = listOf(' ', '\t', '\n', '\r', '\u000B', '\u000C', 'a', ' ', '　')
        val random = kotlin.random.Random(7)
        repeat(20_000) {
            val s = String(CharArray(random.nextInt(0, 12)) { alphabet.random(random) })
            assertEquals(s, oldReplace(s, " "), VCardCleaning.oneLine(s))
            assertEquals(s, oldReplace(s, ""), VCardCleaning.stripBreaks(s))
        }
    }

    @Test(timeout = 20_000)
    fun `공백이 아주 긴 입력도 빠르게 끝난다`() {
        val spaces = " ".repeat(400_000)
        val started = System.nanoTime()
        assertEquals("a b", VCardCleaning.oneLine("a$spaces\n${spaces}b"))
        for (field in listOf("ADR:a", "URL:a", "TEL:a", "EMAIL:a")) {
            val text = "BEGIN:VCARD\r\n$field$spaces" + "b\r\nEND:VCARD\r\n"
            assertTrue(field, codec.decode(text) is VCardParseResult.Success)
        }
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        // 제곱 시간이면 수 분이 걸린다. 넉넉한 상한만 둔다
        assertTrue("너무 오래 걸렸다: ${elapsedMs}ms", elapsedMs < 5_000)
    }
}
