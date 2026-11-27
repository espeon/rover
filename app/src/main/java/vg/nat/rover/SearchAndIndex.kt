package vg.nat.rover

import java.text.Normalizer
import java.util.Locale

private fun searchKey(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFD)
    .filterNot {
        when (Character.getType(it)) {
            Character.NON_SPACING_MARK.toInt(), Character.COMBINING_SPACING_MARK.toInt(), Character.ENCLOSING_MARK.toInt() -> true
            else -> false
        }
    }
    .lowercase(Locale.ROOT)

internal fun matchesSearch(query: String, label: String, original: String): Boolean {
    val needle = searchKey(query.trim())
    return needle.isEmpty() || needle in searchKey(label) || needle in searchKey(original)
}

internal fun searchIncludes(hidden: Boolean, includeHidden: Boolean, query: String): Boolean =
    !hidden || (includeHidden && query.isNotBlank())

internal fun letterPages(labels: List<String>, pageSize: Int, locale: Locale): Map<String, Int> {
    val pages = linkedMapOf<String, Int>()
    labels.forEachIndexed { index, label ->
        val first = if (label.isEmpty()) -1 else label.codePointAt(0)
        val letter = if (first >= 0 && Character.isLetter(first)) String(Character.toChars(first)).uppercase(locale) else "#"
        pages.putIfAbsent(letter, index / pageSize)
    }
    return pages
}

internal fun filterDrawerApps(apps: List<android.content.pm.LauncherActivityInfo>, settings: AppSettings, query: String,
    locale: Locale = Locale.getDefault()): List<android.content.pm.LauncherActivityInfo> {
    val collator = java.text.Collator.getInstance(locale)
    return apps.asSequence().filter { app ->
        searchIncludes(app.key() in settings.hidden, settings.search.includeHidden, query) &&
            matchesSearch(query, app.displayLabel(settings), app.label.toString())
    }.sortedWith { a, b -> collator.compare(a.displayLabel(settings), b.displayLabel(settings)) }.toList()
}
