package com.metrolist.shared.ui.navigation

enum class NavigationPattern { Default, Expressive }

/** Switching between top-level tabs crossfades with a gentle zoom instead of sliding like a page push. */
fun isTabSwitch(
    source: Screen?,
    destination: Screen?,
): Boolean = source.isTopLevelTab() && destination.isTopLevelTab() && source != destination

private fun Screen?.isTopLevelTab(): Boolean =
    this == Screen.Home || this == Screen.Search || this == Screen.Library || this == Screen.Profile

/** +1 when the destination tab sits to the right of the source tab, -1 to the left, 0 when not a tab switch. */
fun tabSwitchDirection(
    source: Screen?,
    destination: Screen?,
): Int {
    if (!isTabSwitch(source, destination)) return 0
    val order = listOf(Screen.Home, Screen.Search, Screen.Library, Screen.Profile)
    return (order.indexOf(destination) - order.indexOf(source)).coerceIn(-1, 1)
}

fun navigationPattern(
    source: Screen?,
    destination: Screen?,
): NavigationPattern =
    when {
        destination is Screen.Album && source != null &&
            source != Screen.Library && source != Screen.Downloads && source !is Screen.AutoPlaylist &&
            !(source is Screen.Playlist && source.id.startsWith("LP")) -> NavigationPattern.Expressive

        source is Screen.Artist && destination is Screen.AboutArtist && source.id == destination.id -> NavigationPattern.Expressive

        else -> NavigationPattern.Default
    }

data class NavigationChange(
    val source: Screen,
    val destination: Screen,
    val isPop: Boolean = false,
) {
    val pattern: NavigationPattern
        get() = if (isPop) navigationPattern(destination, source) else navigationPattern(source, destination)
}
