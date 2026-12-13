# 오류와 실패 신호

라이브러리가 던지는 예외와, 예외 대신 값으로 알리는 실패 신호를 모듈별로 적는다.

## vcard

예상되는 실패(읽을 수 없는 글)는 던지지 않고 결과 타입으로 알린다. `encode`·`decode` 는 예외를 던지지 않는다.

### 결과 타입

| 결과 | 언제 | 호출부가 할 일 |
|---|---|---|
| `VCardParseResult.Failure` | `decode` 가 읽을 카드를 찾지 못할 때. 원인은 아래 `VCardParseError` | 사유별로 사용자에게 알린다 |

`VCardParseError` 의 값:

| `VCardParseError` | 뜻 |
|---|---|
| `Empty` | 빈 글이거나 공백뿐이다 |
| `TooLong` | 글이 `VCardCodec.MAX_INPUT_CHARS`(2,000,000 문자)를 넘는다 |
| `NoCard` | `BEGIN:VCARD` 가 없다 |
| `Unterminated` | `BEGIN:VCARD` 는 있는데 `END:VCARD` 로 닫힌 카드가 없다 |
| `NoContent` | 닫힌 카드는 있는데 아는 필드에 값이 하나도 없다 |
