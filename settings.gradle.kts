pluginManagement {
    repositories {
        google()
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "sdk-kotlin-vcard"

include(":vcard")
// 발행하지 않는 확인용 Android 앱 — R8 release 로 jar 동봉 규칙을 확인한다
include(":sample")
