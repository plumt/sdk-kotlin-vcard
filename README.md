# sdk-kotlin-vcard

vCard(연락처 카드)를 읽고 쓰는 Kotlin 라이브러리다. 순수 JVM(jar)이고 런타임 의존은 `kotlin-stdlib` 하나라 Android·서버·데스크톱에서 같이 쓴다.
네트워크·파일·리소스·리플렉션을 쓰지 않는다. 기능은 vCard 읽기·쓰기 하나다.

| 모듈 | 좌표 | 상태 |
|---|---|---|
| `vcard` | `net.plumt.vcard:vcard` | 0.1.0 |

1.0 전에는 마이너 버전에서 공개 API 가 깨질 수 있다. 깨진 변경은 [CHANGELOG](CHANGELOG.md) 의 "깨짐" 절에 옮기는 법과 함께 적는다.

## 무엇을 하나

| 기능 | 대표 API |
|---|---|
| vCard 3.0 쓰기 — CRLF 줄끝, 75 옥텟 줄 접기, 값 이스케이프, 성·이름 분리(`N`·`FN`) | `encode(card)` |
| 2.1·3.0·4.0 읽기 — 여러 장, QUOTED-PRINTABLE, 모르는 필드는 버림 | `decode(text)` |
| 읽기 실패 사유 구분 | `VCardParseResult.Failure.error` |

## 설치

```kotlin
dependencies {
    implementation("net.plumt.vcard:vcard:0.1.0")
}
```

최소 요구: JVM 11 바이트코드. Android 는 minSdk 제한이 없다(Android 전용 API 를 쓰지 않는다). 빌드 JDK 는 무엇이든 된다.
소비자 Kotlin 은 1.9 이상이다 — Kotlin 2.0 메타데이터로 내고 `kotlin-stdlib` 2.0.21 이상을 요구한다. 런타임 의존은 `kotlin-stdlib` 하나다.
R8·ProGuard 규칙은 따로 적지 않아도 된다(jar 에 동봉한 규칙 파일이 비어 있는 것은 keep 할 것이 없어서다).

## 사용 예

```kotlin
val codec = VCardCodec.create()

val card = VCard.builder()
    .familyName("홍")
    .givenName("길동")
    .company("예시상사")
    .addPhone("010-1234-5678")
    .addPhone("02-123-4567", VCardPhoneType.Work)
    .addEmail("hong@example.com")
    .build()

val text = codec.encode(card)   // "BEGIN:VCARD\r\nVERSION:3.0\r\nN:홍;길동;;;\r\nFN:홍길동\r\n..."

when (val result = codec.decode(text)) {
    is VCardParseResult.Success -> result.cards.forEach { println(it.familyName) }
    is VCardParseResult.Failure -> when (result.error) {
        VCardParseError.Empty -> println("빈 글")
        VCardParseError.TooLong -> println("너무 길다")
        VCardParseError.NoCard -> println("vCard 가 아니다")
        VCardParseError.Unterminated -> println("END:VCARD 가 없다")
        VCardParseError.NoContent -> println("아는 필드가 없다")
    }
}
```

### 공개 함수

`VCardCodec` 의 `encode`·`decode` 두 개다. 진입점은 `VCardCodec.create()` 로 만들고 앱이 들고 DI 로 넘긴다.
카드는 `VCard.builder()` 로 만들고 `toBuilder()` 로 고친다. `VCardPhone`·`VCardPhoneType` 이 전화번호와 종류다.

### 시험

앱 단위 테스트에서는 `FakeVCardCodec` 을 넘긴다. 기본은 진짜와 같게 동작하고, `setDecodeResult(text, result)` 로 읽기 결과를 고정하고 `calls` 로 불린 함수를 본다.

## 규칙과 근거

- 쓰기는 vCard 3.0(RFC 2426), CRLF 줄끝, 75 옥텟 줄 접기(UTF-8 문자를 쪼개지 않는다), `CHARSET` 파라미터 없음
- 값 이스케이프: `\` `,` `;` 줄바꿈. `URL` 은 역슬래시만 이스케이프한다
- 쓰기 전에 다듬는다: 칸 앞뒤 공백 제거, 빈 전화·이메일 줄 버림, 주소 줄바꿈은 공백, 전화·이메일은 서식 문자 제거와 NFKC(전각 → 반각)
- 표시 이름이 비면 성·이름으로 `FN` 을 만든다. 한쪽이라도 한글·한자·가나면 "성이름", 아니면 "이름 성"
- 읽기는 닫힌 카드(`BEGIN:VCARD` ~ `END:VCARD`)를 글 순서대로 모두 돌려준다. 닫히지 않은 카드와 아는 필드가 모두 빈 카드는 버린다
- 읽은 표시 이름이 성·이름으로 만든 이름과 같으면 비운다(쓰고 읽어도 같은 카드)
- 읽기 입력 상한은 2,000,000 문자(`VCardCodec.MAX_INPUT_CHARS`)다

읽기 실패 사유는 [ERRORS.md](ERRORS.md) 에 있다.

## 스레드

`VCardCodec` 인스턴스는 상태가 없고 모든 함수는 입출력 없이 바로 끝나는 순수 계산이라 여러 스레드가 함께 써도 된다. 시간은 입력 길이에 비례한다(공백이 긴 입력도 선형이다).

## API 레벨별 동작

Android 전용 API 를 쓰지 않아 API 레벨마다 결과가 같다.

| API | 동작 | 비고 |
|---|---|---|
| 23 ~ 28 | 같다 | — |
| 29 | 같다 | — |
| 30 ~ 36 | 같다 | — |

새 Android 버전이 나오면 이 표부터 고친다.

## 알려진 한계

- 주소는 한 줄이다. 구조화 주소(시·구·우편번호)는 다루지 않는다
- 읽기는 이름·회사·직함·전화·이메일·주소·웹사이트·메모만 읽는다. 사진·생일 등 다른 필드는 버린다
- 같은 필드가 여러 번 나오면 전화·이메일은 모두, 나머지는 처음 값을 쓴다
- 전화 종류는 `CELL`·`WORK`·`HOME` 만 구분한다. 그 밖의 종류는 휴대전화로 읽는다
- 입력 검사(전화·이메일 형식, 이름 필수)는 하지 않는다. 앱이 먼저 확인한다

## 버전

모듈별 SemVer 이고 태그는 `vcard-v<버전>` 이다. 변경 내용은 [CHANGELOG](CHANGELOG.md).

## 라이선스

Apache License 2.0. [LICENSE](LICENSE).
