package net.plumt.vcard.internal

/** 값 이스케이프와 줄 접기. 쓰기·읽기가 같이 쓴다. */
internal object VCardText {

    const val CRLF = "\r\n"

    /** 한 물리 줄의 최대 옥텟(CRLF 제외, 이어지는 줄의 앞 공백 포함). RFC 2425 §5.8.1. */
    const val MAX_LINE_OCTETS = 75

    /** TEXT 값 이스케이프: `\` `,` `;` 줄바꿈. 줄바꿈은 CRLF·CR 도 `\n` 하나로 쓴다. */
    fun escape(value: String): String = buildString {
        for (c in value.replace("\r\n", "\n").replace('\r', '\n')) {
            when (c) {
                '\\' -> append("\\\\")
                ',' -> append("\\,")
                ';' -> append("\\;")
                '\n' -> append("\\n")
                else -> append(c)
            }
        }
    }

    /** [escape] 를 되돌린다. `\n`·`\N` 은 줄바꿈, 모르는 이스케이프와 끝의 `\` 는 그대로 둔다. */
    fun unescape(value: String): String = buildString {
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c != '\\' || i == value.length - 1) {
                append(c)
                i++
                continue
            }
            when (val next = value[i + 1]) {
                '\\', ',', ';', ':' -> append(next)
                'n', 'N' -> append('\n')
                else -> append(c).append(next)
            }
            i += 2
        }
    }

    /** 이스케이프되지 않은 [separator] 로 나눈다. 조각은 아직 이스케이프된 채다. */
    fun splitUnescaped(value: String, separator: Char): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var i = 0
        while (i < value.length) {
            val c = value[i]
            when {
                c == '\\' && i + 1 < value.length -> {
                    current.append(c).append(value[i + 1])
                    i++
                }
                c == separator -> {
                    parts += current.toString()
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }
        parts += current.toString()
        return parts
    }

    /**
     * 한 논리 줄을 [MAX_LINE_OCTETS] 옥텟 물리 줄로 접는다. 코드 포인트 경계에서만 끊어 UTF-8 다바이트 문자를
     * 쪼개지 않는다. 이어지는 줄은 CRLF + 공백 하나로 시작한다. 끝 CRLF 는 붙이지 않는다.
     */
    fun fold(line: String): String {
        val out = StringBuilder(line.length + line.length / MAX_LINE_OCTETS * 3)
        var used = 0
        var i = 0
        while (i < line.length) {
            val codePoint = line.codePointAt(i)
            val octets = utf8Octets(codePoint)
            if (used + octets > MAX_LINE_OCTETS) {
                out.append(CRLF).append(' ')
                used = 1
            }
            out.appendCodePoint(codePoint)
            used += octets
            i += Character.charCount(codePoint)
        }
        return out.toString()
    }

    private fun utf8Octets(codePoint: Int): Int = when {
        codePoint < 0x80 -> 1
        codePoint < 0x800 -> 2
        codePoint < 0x10000 -> 3
        else -> 4
    }
}
