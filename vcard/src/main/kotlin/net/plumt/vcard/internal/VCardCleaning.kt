package net.plumt.vcard.internal

import java.text.Normalizer

/** 칸 값 다듬기. [VCardRules.normalize] 가 쓴다. 다시 다듬어도 같은 값이 나와야 한다. */
internal object VCardCleaning {

    /** 여러 줄 글: CRLF·CR 을 LF 로 맞추고 앞뒤 공백을 지운다. 쓰기가 줄바꿈을 모두 `\n` 하나로 쓰기 때문이다. */
    fun text(value: String): String = value.replace("\r\n", "\n").replace('\r', '\n').trim()

    /** 한 줄 글: 줄바꿈(앞뒤 공백 포함)을 공백 하나로 바꾼다. */
    fun oneLine(value: String): String = replaceBreakRuns(value, " ").trim()

    /** 줄바꿈(앞뒤 공백 포함)을 지운다. */
    fun stripBreaks(value: String): String = replaceBreakRuns(value, "").trim()

    /**
     * 전화·이메일 한 줄. 서식 문자(방향 표시·폭 없는 공백·BOM)와 줄바꿈을 지운 뒤 NFKC 로 전각을 반각으로 바꾼다.
     * 지운 다음에 합쳐야 다시 다듬어도 같다. 연락처 앱에서 복사한 번호는 방향 표시로 감싸여 온다.
     */
    fun contactValue(value: String): String {
        val visible = buildString {
            value.codePoints().filter { Character.getType(it) != Character.FORMAT.toInt() }.forEach(::appendCodePoint)
        }
        return Normalizer.normalize(stripBreaks(visible), Normalizer.Form.NFKC).trim()
    }

    /** 정규식 `\s` 와 같은 공백(`[ \t\n\u000B\u000C\r]`). */
    private fun isBlankChar(c: Char): Boolean = c == ' ' || c == '\t' || c == '\n' || c == '\u000B' || c == '\u000C' || c == '\r'

    /**
     * 공백 연속 구간 가운데 줄바꿈(CR·LF)이 든 것을 [replacement] 로 바꾼다. 줄바꿈 없는 공백 구간은 그대로 둔다.
     * 문자를 한 번만 훑어 입력 길이에 비례하는 시간만 쓴다(정규식의 `\s*` 되돌림 폭증을 피한다).
     */
    private fun replaceBreakRuns(value: String, replacement: String): String {
        val out = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            if (!isBlankChar(value[i])) {
                out.append(value[i++])
                continue
            }
            val start = i
            var hasBreak = false
            while (i < value.length && isBlankChar(value[i])) {
                if (value[i] == '\r' || value[i] == '\n') hasBreak = true
                i++
            }
            if (hasBreak) out.append(replacement) else out.append(value, start, i)
        }
        return out.toString()
    }
}
