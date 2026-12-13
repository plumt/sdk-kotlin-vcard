# Changelog

모듈별로 적는다. 형식은 [Keep a Changelog](https://keepachangelog.com/ko/1.1.0/), 버전은 [SemVer](https://semver.org/lang/ko/) 이다.
절 이름은 추가·바뀜·깨짐·고침이다. 1.0 전에는 마이너 상승이 호환을 깨뜨릴 수 있고, 깨진 것은 "깨짐" 절에 옮기는 법과 함께 적는다.

## vcard

### [Unreleased]

### [0.1.0] - 2026-12-14

첫 공개 버전.

#### 추가
- `VCardCodec` — `create()` 로 만드는 진입점. `encode(card)` 는 vCard 3.0 글(CRLF·75 옥텟 줄 접기·이스케이프·성/이름 `N`·`FN`)을 쓰고, `decode(text)` 는 2.1·3.0·4.0 글에서 닫힌 카드를 모두 읽는다
- `VCard`(빌더)·`VCardPhone`·`VCardPhoneType`(`Mobile`·`Work`·`Home`)
- `VCardParseResult`(`Success`·`Failure`)와 실패 사유 `VCardParseError`(`Empty`·`TooLong`·`NoCard`·`Unterminated`·`NoContent`)
- `FakeVCardCodec` — 읽기 결과 고정·호출 기록
