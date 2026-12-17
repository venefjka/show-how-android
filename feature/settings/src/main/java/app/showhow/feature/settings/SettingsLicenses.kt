package app.showhow.feature.settings

internal const val APACHE = "Apache License 2.0"
internal const val APACHE_ASSET = "apache-2.0.txt"
internal const val APACHE_LIBRARIES_ID = "apache-libraries"
private const val CC = "CC BY-SA 4.0"

internal enum class LicenseGroup(val title: String) {
    ASSETS("Графика"), FONT("Шрифт"), LIBRARIES("Библиотеки")
}

internal val apacheLibraries = ComponentLicense.entries.filter {
    it.group == LicenseGroup.LIBRARIES && it.asset == APACHE_ASSET
}

/** Components shipped in the app. Test tooling is excluded from the runtime inventory. */
internal enum class ComponentLicense(
    val title: String,
    val group: LicenseGroup = LicenseGroup.LIBRARIES,
    val license: String = APACHE,
    val asset: String = APACHE_ASSET,
    val attribution: String? = null,
) {
    ONEST("Onest", LicenseGroup.FONT, "SIL Open Font License 1.1", "onest-ofl.txt"),
    COMPOSE("Jetpack Compose"),
    CAMERA_X("CameraX"),
    ROOM("Room"),
    CORE("AndroidX Core, Activity и Lifecycle"),
    SPLASH("AndroidX Core SplashScreen"),
    NAVIGATION("AndroidX Navigation Compose"),
    DATASTORE("AndroidX DataStore"),
    EXIF("AndroidX ExifInterface"),
    HILT("Dagger Hilt и AndroidX Hilt Navigation Compose"),
    KOTLIN("Kotlin Standard Library"),
    COROUTINES("kotlinx.coroutines"),
    SERIALIZATION("kotlinx.serialization"),
    COIL("Coil 3"),
    LUCIDE("Lucide", LicenseGroup.ASSETS, "ISC и MIT (Feather)", "lucide.txt"),
    SAECO_FRONT("Saeco (LRM 20250919 142532)", LicenseGroup.ASSETS, CC, "cc-by-sa-4.0.txt",
        "Matti Blume · Wikimedia Commons\n\nФото уменьшено для знакомства с приложением.\n\n" +
            "https://commons.wikimedia.org/wiki/File:Saeco_(LRM_20250919_142532).jpg"),
    SAECO_DETAIL("Saeco (LRM 20250919 142538)", LicenseGroup.ASSETS, CC, "cc-by-sa-4.0.txt",
        "Matti Blume · Wikimedia Commons\n\nФото уменьшено для знакомства с приложением.\n\n" +
            "https://commons.wikimedia.org/wiki/File:Saeco_(LRM_20250919_142538).jpg"),
}
