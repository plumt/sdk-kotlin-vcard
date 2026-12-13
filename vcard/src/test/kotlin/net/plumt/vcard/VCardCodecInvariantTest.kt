package net.plumt.vcard

import kotlin.random.Random
import net.plumt.vcard.internal.VCardRules
import net.plumt.vcard.internal.VCardText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 어떤 카드를 넣어도 지켜야 하는 성질. 시드 고정 무작위 카드 수천 장으로 본다 —
 * 모든 칸에 `\` `,` `;` `:` 줄바꿈·CR·탭·이모지·한글·4바이트 문자·결합 문자·NFD·빈 값·1만 자가 섞인다.
 */
class VCardCodecInvariantTest {

    private fun forEachCard(count: Int, check: (Int, VCard) -> Unit) {
        val random = Random(SEED)
        repeat(count) { check(it, VCardFuzz.card(random)) }
    }

    @Test(timeout = 20_000)
    fun `쓰고 읽으면 정규화 정책 범위 안에서 원래 카드다`() {
        forEachCard(CARDS) { i, card ->
            assertEquals("카드 #$i", VCardFuzz.expectedRoundTrip(card), codec.decode(codec.encode(card)))
        }
    }

    @Test(timeout = 20_000)
    fun `모든 물리 줄이 75 옥텟 이하이고 CRLF 만 쓴다`() {
        forEachCard(CARDS) { i, card ->
            val text = codec.encode(card)
            assertTrue("카드 #$i 끝 CRLF", text.endsWith("\r\n"))
            assertEquals("카드 #$i 외톨이 CR·LF", text.count { it == '\r' }, text.split("\r\n").size - 1)
            assertEquals("카드 #$i 외톨이 LF", text.count { it == '\n' }, text.count { it == '\r' })
            text.removeSuffix("\r\n").split("\r\n").forEachIndexed { n, line ->
                val octets = line.toByteArray(Charsets.UTF_8).size
                assertTrue("카드 #$i 줄 $n = $octets 옥텟", octets <= VCardText.MAX_LINE_OCTETS)
            }
        }
    }

    @Test(timeout = 20_000)
    fun `줄을 접어도 서로게이트 쌍과 UTF-8 다바이트 문자를 쪼개지 않는다`() {
        forEachCard(CARDS) { i, card ->
            for (line in codec.encode(card).split("\r\n")) {
                assertTrue("카드 #$i 줄 끝 상위 서로게이트", line.isEmpty() || !line.last().isHighSurrogate())
                assertTrue("카드 #$i 줄 머리 하위 서로게이트", line.isEmpty() || !line.first().isLowSurrogate())
                // 줄 하나만 UTF-8 로 보냈다 읽어도 같다 = 그 줄 안에서 문자가 온전하다
                assertEquals("카드 #$i", line, String(line.toByteArray(Charsets.UTF_8), Charsets.UTF_8))
            }
        }
    }

    @Test(timeout = 20_000)
    fun `이어지는 줄은 공백 하나로 시작하고 내용 줄 머리는 공백이 아니다`() {
        forEachCard(CARDS / 2) { i, card ->
            val lines = codec.encode(card).removeSuffix("\r\n").split("\r\n")
            assertEquals("카드 #$i", "BEGIN:VCARD", lines.first())
            assertEquals("카드 #$i", "END:VCARD", lines.last())
            val heads = lines.filterNot { it.startsWith(' ') }
            assertTrue("카드 #$i", heads.all { it.substringBefore(':').matches(PROPERTY_HEAD) })
        }
    }

    @Test(timeout = 20_000)
    fun `다듬기는 두 번 해도 같고 읽은 카드는 이미 다듬은 카드다`() {
        forEachCard(CARDS) { i, card ->
            val once = VCardRules.normalize(card)
            assertEquals("카드 #$i", once, VCardRules.normalize(once))
            val decoded = codec.decode(codec.encode(card))
            if (decoded is VCardParseResult.Success) assertEquals("카드 #$i", decoded.card, VCardRules.normalize(decoded.card))
        }
    }

    @Test(timeout = 20_000)
    fun `쓰기는 결정적이고 다듬은 카드를 써도 같은 글이다`() {
        forEachCard(CARDS / 2) { i, card ->
            val text = codec.encode(card)
            assertEquals("카드 #$i", text, codec.encode(card))
            assertEquals("카드 #$i", text, codec.encode(VCardRules.normalize(card)))
        }
    }

    @Test(timeout = 20_000)
    fun `읽은 카드를 다시 쓰고 읽으면 그대로다`() {
        forEachCard(CARDS / 2) { i, card ->
            val first = codec.decode(codec.encode(card)) as? VCardParseResult.Success ?: return@forEachCard
            // 읽기는 읽을 때마다 tel: 접두어를 하나 뗀다(README 규칙). 그런 번호는 앱이 입력 단계에서 막는 것으로 본다
            if (first.card.phones.any { it.number.startsWith("tel:", ignoreCase = true) }) return@forEachCard
            assertEquals("카드 #$i", first, codec.decode(codec.encode(first.card)))
        }
    }

    @Test(timeout = 20_000)
    fun `여러 장을 이어 붙이면 순서대로 모두 읽는다`() {
        val random = Random(SEED + 1)
        repeat(DECKS) { i ->
            val cards = List(random.nextInt(1, 6)) { VCardFuzz.card(random) }
            val expected = cards.mapNotNull { (VCardFuzz.expectedRoundTrip(it) as? VCardParseResult.Success)?.card }
            val decoded = codec.decode(cards.joinToString("") { codec.encode(it) })
            if (expected.isEmpty()) {
                assertEquals("묶음 #$i", VCardParseResult.Failure(VCardParseError.NoContent), decoded)
            } else {
                assertEquals("묶음 #$i", VCardParseResult.Success(expected), decoded)
            }
        }
    }

    private companion object {
        const val SEED = 20_261_208
        const val CARDS = 3_000
        const val DECKS = 500
        val PROPERTY_HEAD = Regex("[A-Z]+(;TYPE=[A-Z]+)?")
    }
}
