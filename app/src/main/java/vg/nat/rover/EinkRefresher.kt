package vg.nat.rover

import android.view.View

internal interface EinkRefresher {
    fun fullRefresh(view: View)
}

internal object NoOpEinkRefresher : EinkRefresher {
    override fun fullRefresh(view: View) = Unit
}

internal class PageRefreshCounter {
    private var interval = 0
    private var count = 0

    fun changed(previous: Int, next: Int, every: Int): Boolean {
        if (every != interval) { interval = every; count = 0 }
        if (every <= 0 || previous == next) return false
        count++
        if (count < every) return false
        count = 0
        return true
    }
}
