package net.plumt.vcard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 공개 API 덤프(`.api`)가 SDK 규칙을 어기지 않는지 본다 — 공개 enum·`DefaultImpls`·data class 의 `copy`/`componentN`·
 * 구현 클래스 노출이 다시 생기면 여기서 실패한다. 닫힌 집합은 sealed 인터페이스, 열린 집합은 값 클래스다.
 */
class ApiRulesTest {

    private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").isFile }

    private val lines: List<String> = File(root, "vcard/api/vcard.api").readLines()

    private fun publicTypes(): List<String> = lines.filter { it.startsWith("public ") && it.endsWith("{") }

    @Test fun `공개 enum 이 없다`() {
        val enums = publicTypes().filter { it.contains(": java/lang/Enum") }
        assertTrue("공개 enum: $enums", enums.isEmpty())
    }

    @Test fun `DefaultImpls 가 공개되지 않는다`() {
        val impls = publicTypes().filter { it.contains("\$DefaultImpls") }
        assertTrue("DefaultImpls 노출(jvm-default 확인): $impls", impls.isEmpty())
    }

    @Test fun `공개 data class 의 copy·componentN 이 없다`() {
        val members = lines.filter { Regex("""public (final )?fun (copy|component[0-9]+) """).containsMatchIn(it) }
        assertTrue("copy·componentN: $members", members.isEmpty())
    }

    @Test fun `닫힌 결과 타입은 공개 인터페이스다`() {
        for (name in listOf("VCardParseResult", "VCardParseError")) {
            val line = publicTypes().firstOrNull { it.contains("net/plumt/vcard/$name ") || it.contains("net/plumt/vcard/$name:") }
            assertTrue("$name 이 공개 인터페이스가 아니다: $line", line != null && line.startsWith("public abstract interface class"))
        }
    }

    @Test fun `구현 클래스가 공개되지 않는다`() {
        val leaked = publicTypes().filter { Regex("""/(Default|Real)[A-Za-z0-9_]*[ :]|Impl[ :]""").containsMatchIn(it) }
        assertTrue("구현 클래스 노출: $leaked", leaked.isEmpty())
        assertTrue("internal 패키지 노출", lines.none { it.contains("net/plumt/vcard/internal/") })
    }

    @Test fun `진입점 인터페이스에는 가짜 구현과 팩토리가 있다`() {
        assertTrue(publicTypes().any { it.startsWith("public abstract interface class net/plumt/vcard/VCardCodec ") })
        assertTrue(publicTypes().any { it.startsWith("public final class net/plumt/vcard/FakeVCardCodec : net/plumt/vcard/VCardCodec ") })
        val companion = lines.dropWhile { !it.startsWith("public final class net/plumt/vcard/VCardCodec\$Companion") }.takeWhile { it != "}" }
        assertTrue(companion.any { it.contains("fun create ()Lnet/plumt/vcard/VCardCodec;") })
    }

    @Test fun `진입점을 구현하는 공개 클래스는 가짜뿐이다`() {
        val implementers = publicTypes()
            .filter { it.contains(" : ") && it.substringAfter(" : ").removeSuffix(" {").split(", ").contains("net/plumt/vcard/VCardCodec") }
        assertEquals(1, implementers.size)
        assertTrue(implementers.single().contains("net/plumt/vcard/FakeVCardCodec"))
    }

    @Test fun `VCardParseError 의 모든 하위 타입이 values 에 있다`() {
        val nested = publicTypes().count { Regex("""net/plumt/vcard/VCardParseError\$[A-Za-z]+ : net/plumt/vcard/VCardParseError \{""").containsMatchIn(it) }
        // Companion 은 인터페이스를 구현하지 않으므로 위 식에 잡히지 않는다
        assertEquals(VCardParseError.values.size, nested)
    }

    // ---- 서드파티 타입: 허용 목록 ----

    private val allowedPrefixes = listOf("java/", "kotlin/", "net/plumt/vcard/")

    /** `.api` 의 클래스 이름·상위 타입·멤버 서술자에 나오는 타입 가운데 허용 목록 밖의 것. */
    private fun foreignTypes(dump: List<String>): List<String> {
        val found = LinkedHashSet<String>()
        for (line in dump) {
            if (line.startsWith("public ") && line.endsWith("{") && line.contains(" class ")) {
                found += line.substringAfter(" class ").substringBefore(" ")
                line.substringAfter(" : ", "").removeSuffix(" {").split(", ").filter { it.isNotEmpty() }.forEach { found += it }
            } else {
                Regex("L([A-Za-z0-9_/$]+);").findAll(line).forEach { found += it.groupValues[1] }
            }
        }
        return found.filter { type -> allowedPrefixes.none { type.startsWith(it) } }
    }

    @Test fun `공개 API 의 모든 타입은 표준 라이브러리·이 SDK 것이다`() {
        assertTrue("허용 목록 밖 타입: ${foreignTypes(lines)}", foreignTypes(lines).isEmpty())
    }

    @Test fun `허용 목록 검사는 다른 벤더 타입을 잡는다`() {
        val synthetic = listOf(
            "public final class net/plumt/vcard/Thing : okhttp3/Callback {",
            "\tpublic fun <init> (Lcom/example/Config;Lorg/vendor/Client;)V",
            "}",
        )
        assertEquals(listOf("okhttp3/Callback", "com/example/Config", "org/vendor/Client"), foreignTypes(synthetic))
    }
}
