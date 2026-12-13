package net.plumt.vcard

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Modifier

/**
 * 값을 하나 더할 때 고치는 곳은 정의 한 곳이다. 그 정의에서 파생되는 문서(ERRORS.md·README·CHANGELOG)가
 * 어긋나면 여기서 실패한다.
 */
class DocsConsistencyTest {

    private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").isFile }
    private val errors = File(root, "ERRORS.md").readText()
    private val readme = File(root, "README.md").readText()
    private val changelog = File(root, "CHANGELOG.md").readText()
    private val version = File(root, "vcard/gradle.properties").readLines()
        .first { it.startsWith("VERSION_NAME=") }.substringAfter('=')

    @Test fun `ERRORS 의 VCardParseError 표와 코드가 같다`() {
        val section = errors.substringAfter("| `VCardParseError` | 뜻 |").substringBefore("\n\n")
        val table = section.lines().filter { it.startsWith("| `") }.map { it.removePrefix("| `").substringBefore('`') }.toSet()
        val code = VCardParseError.values.map { it.toString() }.toSet()
        assertTrue("ERRORS.md 에 없는 원인: ${code - table}", (code - table).isEmpty())
        assertTrue("코드에 없는 원인이 ERRORS.md 에 있다: ${table - code}", (table - code).isEmpty())
    }

    @Test fun `README 는 VCardCodec 의 모든 공개 함수를 한 번 이상 보인다`() {
        val names = VCardCodec::class.java.declaredMethods
            .filter { Modifier.isPublic(it.modifiers) && !Modifier.isStatic(it.modifiers) && !it.isSynthetic }
            .map { it.name }
            .toSet()
        assertTrue("공개 함수를 찾지 못했다", names.isNotEmpty())
        val missing = names.filterNot { readme.contains(it) }
        assertTrue("README 에 없는 함수: $missing", missing.isEmpty())
    }

    @Test fun `README 설치 줄과 빌드 버전이 같다`() {
        val line = "net.plumt.vcard:vcard:$version"
        assertTrue("README 에 설치 줄이 없다: $line", readme.contains(line))
        assertTrue("README 모듈 표의 상태가 $version 이 아니다", readme.contains("| `net.plumt.vcard:vcard` | $version |"))
    }

    @Test fun `README 는 API 레벨 표와 알려진 한계를 둔다`() {
        assertTrue(readme.contains("## API 레벨별 동작"))
        assertTrue(readme.contains("## 알려진 한계"))
        assertTrue(readme.contains("| 23 ~ 28 |"))
        assertTrue(readme.contains("| 29 |"))
    }

    @Test fun `CHANGELOG 는 비어 있는 Unreleased 와 현재 버전을 정해진 절 이름으로 적는다`() {
        assertTrue("CHANGELOG 에 [Unreleased] 가 없다", changelog.contains("### [Unreleased]"))
        assertTrue("CHANGELOG 에 $version 이 없다", changelog.contains("### [$version]"))
        val headings = changelog.lines().filter { it.startsWith("#### ") }.map { it.removePrefix("#### ").trim() }.toSet()
        val allowed = setOf("추가", "바뀜", "깨짐", "고침")
        assertTrue("허용하지 않는 절 이름: ${headings - allowed}", (headings - allowed).isEmpty())
    }

    @Test fun `gradle properties 의 좌표가 문서와 같다`() {
        val props = File(root, "gradle.properties").readText()
        assertTrue(props.contains("GROUP=net.plumt.vcard"))
        assertTrue(File(root, "vcard/build.gradle.kts").readText().contains("artifactId = \"vcard\""))
    }
}
