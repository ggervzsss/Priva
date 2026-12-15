pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "Priva"

// A fresh Linux checkout may inherit a partial system SDK from the distribution.
// Respect existing Android Studio settings and any complete SDK from the environment.
val localSettings = file("local.properties")
val desktopSdk = file(System.getProperty("user.home") + "/Android/Sdk")
fun hasAndroid36(sdk: File) = sdk.resolve("platforms/android-36/android.jar").isFile &&
    sdk.resolve("build-tools/36.0.0/apksigner").isFile
if (!localSettings.exists() && hasAndroid36(desktopSdk)) {
    val configured = listOf("ANDROID_HOME", "ANDROID_SDK_ROOT")
        .firstNotNullOfOrNull { System.getenv(it)?.takeIf(String::isNotBlank) }
    if (configured == null || !hasAndroid36(file(configured))) {
        val properties = java.util.Properties().apply { setProperty("sdk.dir", desktopSdk.path) }
        localSettings.outputStream().use { properties.store(it, "Detected local Android SDK") }
    }
}
include(":app")
