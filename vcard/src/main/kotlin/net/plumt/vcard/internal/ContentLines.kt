package net.plumt.vcard.internal

import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.Locale

/** vCard 내용 줄 하나를 이름·파라미터·값으로 나눈 것. [name] 은 그룹 접두어를 뗀 대문자다. */
internal data class ContentLine(
    val name: String,
    /** `TYPE=` 값과 2.1 의 맨 파라미터(`TEL;CELL:`)를 대문자로 모은 것. */
    val types: Set<String>,
    val quotedPrintable: Boolean,
    val charset: String?,
    val value: String,
)

/** 논리 줄 펴기, 내용 줄 해석, QUOTED-PRINTABLE 풀기. */
internal object ContentLines {

    private const val QUOTED_PRINTABLE = "QUOTED-PRINTABLE"
    private const val HEX_RADIX = 16

    /**
     * 글을 논리 줄로 편다. CRLF·LF·CR 줄끝을 모두 받는다. 공백·탭으로 시작하는 줄은 앞 줄에 이어 붙이고(첫 공백은 뺀다),
     * QUOTED-PRINTABLE 값이 `=` 로 끝나면 다음 줄을 그대로 이어 붙인다(2.1 소프트 줄바꿈).
     * 이어 붙이기는 [LogicalLine] 버퍼에 해 글 길이에 비례하는 시간만 쓴다.
     */
    fun unfold(text: String): List<String> {
        val lines = mutableListOf<String>()
        var current: LogicalLine? = null
        for (raw in text.replace("\r\n", "\n").replace('\r', '\n').split('\n')) {
            val line = current
            when {
                line != null && line.endsInSoftBreak() -> line.joinSoftBreak(raw)
                line != null && (raw.startsWith(' ') || raw.startsWith('\t')) -> line.append(raw, from = 1)
                else -> {
                    line?.let { lines += it.toString() }
                    current = LogicalLine(raw)
                }
            }
        }
        current?.let { lines += it.toString() }
        return lines
    }

    /** 내용 줄 하나를 나눈다. 따옴표 밖 첫 `:` 가 없거나 이름이 비면 null. */
    fun parseLine(line: String): ContentLine? {
        val colon = indexOutsideQuotes(line, ':')
        val head = if (colon > 0) splitOutsideQuotes(line.substring(0, colon), ';') else emptyList()
        val name = head.firstOrNull()?.substringAfterLast('.')?.trim()?.uppercase(Locale.ROOT).orEmpty()
        if (name.isEmpty()) return null
        val types = mutableSetOf<String>()
        var quotedPrintable = false
        var charset: String? = null
        for (param in head.drop(1)) {
            val key = param.substringBefore('=', missingDelimiterValue = "").trim().uppercase(Locale.ROOT)
            val raw = if ('=' in param) param.substringAfter('=') else param
            // 4.0 의 TYPE="cell,voice" 도 쉼표마다 한 값이다 — 따옴표를 떼고 모든 쉼표로 나눈다
            val values = raw.split(',').map { it.trim().trim('"').uppercase(Locale.ROOT) }
            when (key) {
                "", "TYPE" -> types += values.filter { it.isNotEmpty() }
                "ENCODING" -> quotedPrintable = quotedPrintable || QUOTED_PRINTABLE in values
                "CHARSET" -> charset = raw.trim().trim('"')
            }
        }
        if (QUOTED_PRINTABLE in types) {
            quotedPrintable = true
            types -= QUOTED_PRINTABLE
        }
        return ContentLine(name, types, quotedPrintable, charset, line.substring(colon + 1))
    }

    /**
     * QUOTED-PRINTABLE 을 푼다. `=XX` 는 바이트, 그 밖은 그대로. 문자 집합을 모르면 UTF-8 로 읽는다.
     * 그 문자 집합으로 풀 수 없는 바이트는 대체 문자(U+FFFD)가 된다.
     */
    fun decodeQuotedPrintable(value: String, charset: String?): String {
        val bytes = ByteArrayOutputStream(value.length)
        var i = 0
        while (i < value.length) {
            val byte = if (value[i] == '=' && i + 2 < value.length) hexByte(value[i + 1], value[i + 2]) else null
            if (byte != null) {
                bytes.write(byte)
                i += 3
            } else {
                // 코드 포인트 단위로 옮긴다 — 문자 하나씩 바꾸면 서로게이트 쌍(이모지)이 `?` 둘로 깨진다
                val codePoint = value.codePointAt(i)
                bytes.write(String(Character.toChars(codePoint)).toByteArray(Charsets.UTF_8))
                i += Character.charCount(codePoint)
            }
        }
        val decoder = charset?.let { runCatching { Charset.forName(it) }.getOrNull() } ?: Charsets.UTF_8
        return bytes.toString(decoder.name())
    }

    private fun hexByte(high: Char, low: Char): Int? {
        val h = Character.digit(high, HEX_RADIX)
        val l = Character.digit(low, HEX_RADIX)
        return if (h < 0 || l < 0) null else h * HEX_RADIX + l
    }

    private fun indexOutsideQuotes(text: String, target: Char): Int {
        var quoted = false
        text.forEachIndexed { index, c ->
            if (c == '"') quoted = !quoted
            if (c == target && !quoted) return index
        }
        return -1
    }

    private fun splitOutsideQuotes(text: String, separator: Char): List<String> {
        val parts = mutableListOf<String>()
        var quoted = false
        var start = 0
        text.forEachIndexed { index, c ->
            if (c == '"') quoted = !quoted
            if (c == separator && !quoted) {
                parts += text.substring(start, index)
                start = index + 1
            }
        }
        parts += text.substring(start)
        return parts
    }
}

/**
 * 펴는 중인 논리 줄 하나. 이어 붙일 때마다 문자열을 새로 만들지 않도록 버퍼에 모으고,
 * 머리(따옴표 밖 첫 `:` 앞)는 한 번만 훑어 QUOTED-PRINTABLE 여부를 기억한다.
 */
private class LogicalLine(first: String) {
    private val text = StringBuilder(first)
    private var scanned = 0
    private var quoted = false
    private var headEnd = -1
    private var quotedPrintable = false

    fun append(raw: String, from: Int) {
        text.append(raw, from, raw.length)
    }

    /** QUOTED-PRINTABLE 값이 `=` 로 끝나 다음 줄이 이어진다. */
    fun endsInSoftBreak(): Boolean {
        if (text.isEmpty() || text[text.length - 1] != '=') return false
        scanHead()
        return quotedPrintable
    }

    /** 끝 `=` 를 떼고 [raw] 를 그대로 잇는다. */
    fun joinSoftBreak(raw: String) {
        text.setLength(text.length - 1)
        text.append(raw)
    }

    override fun toString(): String = text.toString()

    private fun scanHead() {
        while (headEnd < 0 && scanned < text.length) {
            val c = text[scanned]
            if (c == '"') quoted = !quoted
            if (c == ':' && !quoted) {
                headEnd = scanned
                quotedPrintable = headEnd > 0 &&
                    QUOTED_PRINTABLE_PARAM in text.substring(0, headEnd).uppercase(Locale.ROOT)
            }
            scanned++
        }
    }

    private companion object {
        const val QUOTED_PRINTABLE_PARAM = "QUOTED-PRINTABLE"
    }
}
