plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.maven.publish)
    alias(libs.plugins.kover)
}

// Android(D8)·서버 양쪽에서 읽히도록 바이트코드는 Java 11 로 낸다. 빌드 JDK 는 무엇이든 된다
java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
        // 소비자 하한을 Kotlin 1.9 로 둔다 — 컴파일러는 한 단계 위 메타데이터까지 읽으므로 2.0 메타데이터는 1.9 가 읽는다
        apiVersion.set(org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_2_0)
        languageVersion.set(org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_2_0)
        // 공개 인터페이스의 기본 구현을 Java 기본 메서드로만 낸다(DefaultImpls 없음) — 인터페이스에 함수를 더해도 구현체가 깨지지 않는다
        jvmDefault.set(org.jetbrains.kotlin.gradle.dsl.JvmDefaultMode.NO_COMPATIBILITY)
    }
    // POM 의 kotlin-stdlib 의존을 2.0 계열로 — 소비자의 stdlib 를 끌어올리지 않는다
    coreLibrariesVersion = libs.versions.kotlin.stdlib.min.get()
    // 가시성을 적지 않은 선언은 컴파일 오류 — 공개 API 는 의도한 것만 연다
    explicitApi()
}

dependencies {
    testImplementation(libs.junit)
}

// DocsConsistencyTest·ApiRulesTest 가 읽는 문서·덤프를 test 입력으로 선언한다 — 바뀌면 캐시된 결과를 쓰지 않는다
tasks.withType<Test>().configureEach {
    inputs.files(
        rootProject.file("README.md"),
        rootProject.file("CHANGELOG.md"),
        rootProject.file("ERRORS.md"),
        rootProject.file("vcard/gradle.properties"),
        rootProject.file("vcard/api/vcard.api"),
    ).withPropertyName("docsConsistencyInputs").withPathSensitivity(PathSensitivity.RELATIVE)
}

mavenPublishing {
    coordinates(artifactId = "vcard", version = property("VERSION_NAME").toString())
    publishToMavenCentral()
    signAllPublications()
    pom {
        name.set("vcard")
        description.set("vCard 3.0 읽기·쓰기 Kotlin 라이브러리 — 성·이름 분리, 여러 장 읽기, 실패 사유 구분, 줄 접기·이스케이프")
        inceptionYear.set("2026")
    }
}

kover {
    reports {
        verify {
            rule {
                // 라인 커버리지 90퍼센트 미만이면 koverVerify 가 실패한다
                minBound(90)
            }
        }
    }
}

tasks.named("check") { dependsOn("koverVerify") }
