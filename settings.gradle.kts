pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://maven.aliyun.com/repository/jcenter") }
        maven { url = uri("https://maven.aliyun.com/repository/public") }
        maven { url = uri("https://verve.jfrog.io/artifactory/verve-gradle-release/") }
        maven { url = uri("https://artifactory.appodeal.com/appodeal-public/") }
        maven { url = uri("https://jitpack.io") }
    }
}
rootProject.name = "AllInOne"
include(":app", ":virtualapp-lib")
