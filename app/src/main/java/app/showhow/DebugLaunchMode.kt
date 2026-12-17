package app.showhow

internal enum class DebugLaunchMode(val label: String, val minimumMs: Long) {
    FAST("Быстрая", 0),
    MEDIUM("Средняя", 2200),
    LONG("Длинная", 6500),
}
