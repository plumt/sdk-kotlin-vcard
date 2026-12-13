// Kotlin 은 AGP 9 내장 지원으로 컴파일한다(kotlin-android 플러그인을 따로 붙이지 않는다)
plugins {
    alias(libs.plugins.android.application)
}

// 발행하지 않는 확인용 앱. 소비 앱과 같은 조건(R8 전체 모드 + 리소스 축소, 앱 규칙은 기본 파일뿐)으로 release 를 만들어
// vcard jar 가 따로 적는 규칙 없이 동작하는지 본다. `./gradlew build` 가 assembleRelease 로 R8 을 돌린다.
// 기기에서는 버튼으로 공개 함수를 불러 본다
android {
    namespace = "net.plumt.vcard.sample"
    compileSdk = 36

    defaultConfig {
        applicationId = "net.plumt.vcard.sample"
        minSdk = 23
        targetSdk = 36
        versionCode = 1
        versionName = "1"
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            // 확인용이라 debug 키로 서명한다(CI 는 AGP 가 debug 키를 만든다)
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    lint {
        abortOnError = true
    }
}

dependencies {
    implementation(project(":vcard"))
}

// R8 이 release 를 실제로 만들었는지(난독화 매핑에 vcard 내부 클래스가 있는지) check 에서 확인한다
val verifyReleaseMinified = tasks.register("verifyReleaseMinified") {
    dependsOn("assembleRelease")
    val mapping = layout.buildDirectory.file("outputs/mapping/release/mapping.txt")
    inputs.file(mapping)
    doLast {
        val text = mapping.get().asFile.readText()
        check(text.contains("net.plumt.vcard.internal.DefaultVCardCodec")) { "release 매핑에 vcard 내부 클래스가 없다 — R8 이 돌지 않았다" }
    }
}
tasks.named("check") { dependsOn(verifyReleaseMinified) }
