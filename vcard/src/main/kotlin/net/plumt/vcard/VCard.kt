package net.plumt.vcard

/**
 * 연락처 카드 한 장. 빈 문자열은 "없음" 이다. 불변이고 [builder] 로 만든다.
 *
 * ```kotlin
 * val card = VCard.builder().familyName("홍").givenName("길동").addPhone("010-1234-5678").build()
 * ```
 *
 * [displayName] 이 비면 [familyName]·[givenName] 으로 표시 이름을 만든다(쓸 때 `FN` 에 들어간다).
 * [address] 는 한 줄 주소다. 구조화 주소(시·구·우편번호)는 다루지 않는다.
 */
public class VCard internal constructor(
    /** 성. */
    public val familyName: String = "",
    /** 이름. */
    public val givenName: String = "",
    /** 표시 이름. 비면 성·이름으로 만든다. */
    public val displayName: String = "",
    /** 회사. */
    public val company: String = "",
    /** 직함. */
    public val title: String = "",
    /** 전화번호들(적은 순서). */
    public val phones: List<VCardPhone> = emptyList(),
    /** 이메일들(적은 순서). */
    public val emails: List<String> = emptyList(),
    /** 한 줄 주소. */
    public val address: String = "",
    /** 웹사이트. */
    public val website: String = "",
    /** 메모. 여러 줄일 수 있다. */
    public val note: String = "",
) {
    /** 이 카드의 값을 채운 빌더. 바꿀 칸만 고쳐 새 카드를 만든다. */
    public fun toBuilder(): Builder = Builder().also {
        it.familyName(familyName).givenName(givenName).displayName(displayName).company(company).title(title)
            .phones(phones).emails(emails).address(address).website(website).note(note)
    }

    internal fun copy(
        familyName: String = this.familyName,
        givenName: String = this.givenName,
        displayName: String = this.displayName,
        company: String = this.company,
        title: String = this.title,
        phones: List<VCardPhone> = this.phones,
        emails: List<String> = this.emails,
        address: String = this.address,
        website: String = this.website,
        note: String = this.note,
    ): VCard = VCard(familyName, givenName, displayName, company, title, phones, emails, address, website, note)

    override fun equals(other: Any?): Boolean = other is VCard &&
        familyName == other.familyName && givenName == other.givenName && displayName == other.displayName &&
        company == other.company && title == other.title && phones == other.phones && emails == other.emails &&
        address == other.address && website == other.website && note == other.note

    override fun hashCode(): Int = listOf(
        familyName, givenName, displayName, company, title, phones, emails, address, website, note,
    ).hashCode()

    override fun toString(): String =
        "VCard(familyName=$familyName, givenName=$givenName, displayName=$displayName, company=$company, " +
            "title=$title, phones=$phones, emails=$emails, address=$address, website=$website, note=$note)"

    /** [VCard] 빌더. 안 적은 칸은 빈 값이다. */
    public class Builder internal constructor() {
        private var familyName = ""
        private var givenName = ""
        private var displayName = ""
        private var company = ""
        private var title = ""
        private var phones: List<VCardPhone> = emptyList()
        private var emails: List<String> = emptyList()
        private var address = ""
        private var website = ""
        private var note = ""

        /** 성. */
        public fun familyName(value: String): Builder = apply { familyName = value }

        /** 이름. */
        public fun givenName(value: String): Builder = apply { givenName = value }

        /** 표시 이름. 비우면 성·이름으로 만든다. */
        public fun displayName(value: String): Builder = apply { displayName = value }

        /** 회사. */
        public fun company(value: String): Builder = apply { company = value }

        /** 직함. */
        public fun title(value: String): Builder = apply { title = value }

        /** 전화번호 목록을 통째로 정한다. */
        public fun phones(value: List<VCardPhone>): Builder = apply { phones = value.toList() }

        /** 휴대전화([VCardPhoneType.Mobile])로 한 줄 더한다. */
        public fun addPhone(number: String): Builder = addPhone(number, VCardPhoneType.Mobile)

        /** [type] 종류로 전화번호 한 줄을 더한다. */
        public fun addPhone(number: String, type: VCardPhoneType): Builder = apply { phones = phones + VCardPhone(number, type) }

        /** 이메일 목록을 통째로 정한다. */
        public fun emails(value: List<String>): Builder = apply { emails = value.toList() }

        /** 이메일 한 줄을 더한다. */
        public fun addEmail(email: String): Builder = apply { emails = emails + email }

        /** 한 줄 주소. */
        public fun address(value: String): Builder = apply { address = value }

        /** 웹사이트. */
        public fun website(value: String): Builder = apply { website = value }

        /** 메모. */
        public fun note(value: String): Builder = apply { note = value }

        /** 카드를 만든다. */
        public fun build(): VCard =
            VCard(familyName, givenName, displayName, company, title, phones, emails, address, website, note)
    }

    /** 빌더를 만드는 진입. */
    public companion object {
        /** 빈 빌더. */
        @JvmStatic
        public fun builder(): Builder = Builder()
    }
}

/** 전화번호 하나와 그 종류. 불변. */
public class VCardPhone @JvmOverloads public constructor(
    /** 번호(받은 글 그대로). */
    public val number: String,
    /** 종류. 모르는 종류를 읽으면 [VCardPhoneType.Mobile] 이다. */
    public val type: VCardPhoneType = VCardPhoneType.Mobile,
) {
    internal fun copy(number: String = this.number, type: VCardPhoneType = this.type): VCardPhone = VCardPhone(number, type)

    override fun equals(other: Any?): Boolean = other is VCardPhone && other.number == number && other.type == type

    override fun hashCode(): Int = number.hashCode() * 31 + type.hashCode()

    override fun toString(): String = "VCardPhone(number=$number, type=$type)"
}

/**
 * 전화 종류. vCard `TEL` 의 `CELL`·`WORK`·`HOME` 에 대응한다. 같은 종류는 같은 인스턴스라 `==` 로 비교한다.
 * 값이 늘 수 있다 — `when` 에는 `else` 를 둔다.
 */
public class VCardPhoneType private constructor(
    /** 상수 이름. 로그·분석에 쓴다. */
    public val name: String,
) {
    override fun toString(): String = name

    /** 정의된 값과 목록. */
    public companion object {
        /** 휴대전화(`CELL`). */
        @JvmField public val Mobile: VCardPhoneType = VCardPhoneType("Mobile")

        /** 직장(`WORK`). */
        @JvmField public val Work: VCardPhoneType = VCardPhoneType("Work")

        /** 집(`HOME`). */
        @JvmField public val Home: VCardPhoneType = VCardPhoneType("Home")

        /** 정의된 모든 값(정의 순서). */
        @JvmStatic
        public val values: List<VCardPhoneType> get() = listOf(Mobile, Work, Home)
    }
}

/** vCard 글 해석 결과. 실패도 예외가 아니라 값이다. */
public sealed interface VCardParseResult {

    /** 읽은 카드들. 글에 나온 순서이고 비어 있지 않다. */
    public class Success(
        /** 읽은 카드들. */
        public val cards: List<VCard>,
    ) : VCardParseResult {
        /** 첫 장. 한 장만 쓰는 호출부는 이것을 읽는다. */
        public val card: VCard get() = cards.first()

        override fun equals(other: Any?): Boolean = other is Success && other.cards == cards

        override fun hashCode(): Int = cards.hashCode()

        override fun toString(): String = "Success(cards=$cards)"
    }

    /** 읽을 카드가 없다. */
    public class Failure(
        /** 읽지 못한 까닭. */
        public val error: VCardParseError,
    ) : VCardParseResult {
        override fun equals(other: Any?): Boolean = other is Failure && other.error == error

        override fun hashCode(): Int = error.hashCode()

        override fun toString(): String = "Failure(error=$error)"
    }
}

/** vCard 글을 읽지 못한 까닭. 닫힌 집합이라 `when` 이 빠짐없이 다룬다. */
public sealed interface VCardParseError {

    /** 빈 글이다. */
    public object Empty : VCardParseError {
        override fun toString(): String = "Empty"
    }

    /** [VCardCodec.MAX_INPUT_CHARS] 를 넘는다. */
    public object TooLong : VCardParseError {
        override fun toString(): String = "TooLong"
    }

    /** `BEGIN:VCARD` 가 없다. */
    public object NoCard : VCardParseError {
        override fun toString(): String = "NoCard"
    }

    /** `BEGIN:VCARD` 는 있는데 `END:VCARD` 로 닫힌 카드가 없다. */
    public object Unterminated : VCardParseError {
        override fun toString(): String = "Unterminated"
    }

    /** 닫힌 카드는 있는데 아는 필드에 값이 하나도 없다. */
    public object NoContent : VCardParseError {
        override fun toString(): String = "NoContent"
    }

    /** 정의된 모든 값과 목록. */
    public companion object {
        /** 정의된 모든 까닭(정의 순서). */
        @JvmStatic
        public val values: List<VCardParseError> get() = listOf(Empty, TooLong, NoCard, Unterminated, NoContent)
    }
}
