package app.showhow.model

import java.text.Collator
import java.util.Locale

/** Search and sort of library cards; done in memory because SQLite LIKE ignores case only for ASCII. */
object LibraryFilter {
    fun apply(
        items: List<GuideSummary>,
        folderId: String? = null,
        query: String = "",
        sort: LibrarySort = LibrarySort.RECENT,
        locale: Locale = Locale.forLanguageTag("ru"),
    ): List<GuideSummary> {
        val q = query.trim().lowercase(locale)
        val filtered = items.filter { (folderId == null || it.folderId == folderId) && (q.isEmpty() || it.title.lowercase(locale).contains(q)) }
        return when (sort) {
            LibrarySort.RECENT -> filtered.sortedByDescending { it.updatedAt }
            LibrarySort.TITLE -> {
                val collator = Collator.getInstance(locale)
                // Untitled drafts go last, newest first among them.
                filtered.sortedWith(compareBy<GuideSummary> { it.title.isBlank() }
                    .thenComparator { a, b -> collator.compare(a.title, b.title) }
                    .thenByDescending { it.updatedAt })
            }
        }
    }
}
