package vg.nat.rover

enum class DrawerGesture { UP, DOWN, LEFT, RIGHT }
enum class GestureAxis { HORIZONTAL, VERTICAL }

internal fun pagingAxis(gesture: DrawerGesture): GestureAxis = when (gesture) {
    DrawerGesture.UP, DrawerGesture.DOWN -> GestureAxis.HORIZONTAL
    DrawerGesture.LEFT, DrawerGesture.RIGHT -> GestureAxis.VERTICAL
}

internal fun reflowPinnedPages(pages: List<List<String>>, pageSize: Int): List<List<String>> =
    pages.flatten().chunked(pageSize).ifEmpty { listOf(emptyList()) }

internal fun movePinnedItem(items: List<String>, key: String, offset: Int): List<String> {
    val index = items.indexOf(key)
    if (index < 0) return items
    val destination = (index + offset).coerceIn(0, items.lastIndex)
    return items.toMutableList().apply { add(destination, removeAt(index)) }
}

internal fun AppSettings.pin(key: String): AppSettings {
    if (pinnedPages.any { key in it }) return this
    return copy(pinnedPages = reflowPinnedPages(pinnedPages + listOf(listOf(key)), itemsPerPage))
}

internal fun AppSettings.unpin(key: String): AppSettings =
    copy(pinnedPages = reflowPinnedPages(pinnedPages.map { it.filterNot { item -> item == key } }, itemsPerPage))

internal fun AppSettings.hide(key: String): AppSettings = copy(hidden = hidden + key)

internal fun AppSettings.move(key: String, offset: Int): AppSettings =
    copy(pinnedPages = reflowPinnedPages(listOf(movePinnedItem(pinnedPages.flatten(), key, offset)), itemsPerPage))

internal fun AppSettings.moveToPage(key: String, target: Int): AppSettings {
    if (pinnedPages.none { key in it } || target !in pinnedPages.indices) return this
    val pages = pinnedPages.map { it.filterNot { item -> item == key }.toMutableList() }
    pages[target].add(key)
    return copy(pinnedPages = reflowPinnedPages(pages, itemsPerPage))
}

internal fun AppSettings.unhide(key: String): AppSettings = copy(hidden = hidden - key)
