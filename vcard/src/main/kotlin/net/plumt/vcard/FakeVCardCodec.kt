package net.plumt.vcard

import net.plumt.vcard.internal.DefaultVCardCodec
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * 시험용 [VCardCodec]. 앱 단위 테스트에서 진짜 대신 넘긴다.
 *
 * 기본은 진짜 구현과 같은 결과를 낸다. 그 위에
 * - [setDecodeResult] 로 글별 읽기 결과를 고정하고
 * - [calls] 로 어떤 함수가 불렸는지 본다.
 *
 * 여러 스레드에서 불러도 된다.
 */
public class FakeVCardCodec : VCardCodec {
    private val real: VCardCodec = DefaultVCardCodec()
    private val results = ConcurrentHashMap<String, VCardParseResult>()
    private val log = CopyOnWriteArrayList<String>()

    /** 불린 함수 기록(`"encode"`·`"decode"`, 부른 순서). */
    public val calls: List<String> get() = log.toList()

    /** [text] 를 읽으면 [result] 가 나오게 정한다. */
    public fun setDecodeResult(text: String, result: VCardParseResult) {
        results[text] = result
    }

    override fun encode(card: VCard): String {
        log += "encode"
        return real.encode(card)
    }

    override fun decode(text: String): VCardParseResult {
        log += "decode"
        return results[text] ?: real.decode(text)
    }
}
