package vg.nat.rover

internal fun pageCount(itemCount: Int, pageSize: Int): Int =
    maxOf(1, (itemCount + pageSize - 1) / pageSize)

internal fun movePage(current: Int, offset: Int, pages: Int): Int =
    (current + offset).coerceIn(0, pages - 1)
