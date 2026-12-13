package net.plumt.vcard

import net.plumt.vcard.internal.DefaultVCardCodec

/**
 * vCard 쓰기·읽기의 진입점. [create] 로 만든 인스턴스를 앱이 들고 DI 로 넘긴다. 시험에서는 [FakeVCardCodec] 로 바꾼다.
 *
 * ```kotlin
 * val codec = VCardCodec.create()
 * val text = codec.encode(VCard.builder().familyName("홍").givenName("길동").addPhone("010-1234-5678").build())
 * when (val result = codec.decode(text)) {
 *     is VCardParseResult.Success -> result.cards
 *     is VCardParseResult.Failure -> result.error
 * }
 * ```
 *
 * - 쓰기는 vCard 3.0(RFC 2426) 한 장, CRLF 줄끝, 75 옥텟 줄 접기, UTF-8 이고 `CHARSET` 파라미터를 넣지 않는다
 * - 읽기는 2.1·3.0·4.0 의 기본 필드를 읽는다. 2.1 QUOTED-PRINTABLE 을 푼다. 모르는 필드는 버린다
 *
 * 모든 함수는 입출력 없이 바로 끝나는 순수 계산이고 인스턴스는 상태가 없어 여러 스레드가 함께 써도 된다.
 * 예외를 던지지 않는다 — 읽기 실패는 [VCardParseResult.Failure] 로 알린다.
 */
public interface VCardCodec {

    /**
     * [card] 를 다듬어 vCard 3.0 글로 쓴다. 끝 줄도 CRLF 로 끝난다.
     * 이름 검사는 하지 않는다 — 이름이 비면 `FN:` 이 빈 채로 나간다.
     */
    public fun encode(card: VCard): String

    /**
     * vCard 글을 읽는다. `BEGIN:VCARD` ~ `END:VCARD` 로 닫힌 카드를 **모두** 글 순서대로 돌려준다.
     * 닫히지 않은 카드와 아는 필드가 모두 빈 카드는 버린다. 읽을 카드가 없으면 [VCardParseResult.Failure].
     */
    public fun decode(text: String): VCardParseResult

    /** 만들기와 상수. */
    public companion object {
        /** 읽기가 받는 글 길이 상한(문자). 사진이 든 여러 장 `.vcf` 를 받되 메모리를 지킨다. */
        public const val MAX_INPUT_CHARS: Int = 2_000_000

        /** 쓰는 vCard 버전. */
        public const val VERSION: String = "3.0"

        /** 코덱을 만든다. */
        @JvmStatic
        public fun create(): VCardCodec = DefaultVCardCodec()
    }
}
