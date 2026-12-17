package app.showhow.feature.library

/** Russian count forms: 1 инструкция, 3 инструкции, 5 инструкций, 21 инструкция. */
internal fun ruCount(n: Int, one: String, few: String, many: String): String {
    val m10 = n % 10; val m100 = n % 100
    val word = when {
        m10 == 1 && m100 != 11 -> one
        m10 in 2..4 && m100 !in 12..14 -> few
        else -> many
    }
    return "$n $word"
}

internal fun guidesCount(n: Int) = ruCount(n, "инструкция", "инструкции", "инструкций")
