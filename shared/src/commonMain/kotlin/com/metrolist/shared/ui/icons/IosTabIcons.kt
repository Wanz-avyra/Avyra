@file:Suppress("ktlint:standard:max-line-length")

package com.metrolist.shared.ui.icons

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * SF Symbols-style icons for the bottom tab bar (iOS look): house, magnifying glass,
 * music note list (library) and person in a circle. Outline variants are used for the
 * unselected tab and filled variants for the selected tab, like an iOS tab bar.
 * Paths use non-zero fill winding (outer contours clockwise, holes counter-clockwise
 * in the 960x960 material coordinate space) so overlapping shapes union correctly.
 */
object IosTabIcons {
    val House: ImageVector by lazy {
        materialSymbol(
            name = "Ios.House",
            pathData = "M480 -830 L755 -565 Q815 -510 815 -440 L815 -150 Q815 -120 785 -120 L175 -120 Q145 -120 145 -150 L145 -440 Q145 -510 205 -565 Z M480 -705 L255 -500 Q235 -480 235 -430 L235 -240 Q235 -215 260 -215 L700 -215 Q725 -215 725 -240 L725 -430 Q725 -480 705 -500 Z",
        )
    }

    val HouseFill: ImageVector by lazy {
        materialSymbol(
            name = "Ios.HouseFill",
            pathData = "M480 -830 L755 -565 Q815 -510 815 -440 L815 -150 Q815 -120 785 -120 L175 -120 Q145 -120 145 -150 L145 -440 Q145 -510 205 -565 Z M405 -110 L555 -110 L555 -265 Q555 -350 480 -350 Q405 -350 405 -265 Z",
        )
    }

    val Magnifier: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Magnifier",
            pathData = "M150 -540 A270 270 0 1 1 690 -540 A270 270 0 1 1 150 -540 Z M235 -540 A185 185 0 1 0 605 -540 A185 185 0 1 0 235 -540 Z M593 -451 L755 -289 Q755 -205 671 -205 L509 -367 Z",
        )
    }

    val MusicNoteList: ImageVector by lazy {
        materialSymbol(
            name = "Ios.MusicNoteList",
            pathData = "M205 -660 L445 -725 L445 -655 L205 -590 Z M205 -630 L239 -630 L239 -295 L205 -295 Z M411 -690 L445 -690 L445 -355 L411 -355 Z M97 -260 A88 64 0 1 1 273 -260 A88 64 0 1 1 97 -260 Z M267 -320 A88 64 0 1 1 443 -320 A88 64 0 1 1 267 -320 Z M531 -710 L799 -710 Q825 -710 825 -684 L825 -684 Q825 -658 799 -658 L531 -658 Q505 -658 505 -684 L505 -684 Q505 -710 531 -710 Z M531 -582 L799 -582 Q825 -582 825 -556 L825 -556 Q825 -530 799 -530 L531 -530 Q505 -530 505 -556 L505 -556 Q505 -582 531 -582 Z M531 -454 L669 -454 Q695 -454 695 -428 L695 -428 Q695 -402 669 -402 L531 -402 Q505 -402 505 -428 L505 -428 Q505 -454 531 -454 Z",
        )
    }

    val PersonCircle: ImageVector by lazy {
        materialSymbol(
            name = "Ios.PersonCircle",
            pathData = "M140 -480 A340 340 0 1 1 820 -480 A340 340 0 1 1 140 -480 Z M228 -480 A252 252 0 1 0 732 -480 A252 252 0 1 0 228 -480 Z M380 -562 A100 100 0 1 1 580 -562 A100 100 0 1 1 380 -562 Z M330 -288 L330 -312 Q330 -398 480 -410 Q630 -398 630 -312 L630 -288 Q480 -248 330 -288 Z",
        )
    }

    val PersonCircleFill: ImageVector by lazy {
        materialSymbol(
            name = "Ios.PersonCircleFill",
            pathData = "M140 -480 A340 340 0 1 1 820 -480 A340 340 0 1 1 140 -480 Z M380 -562 A100 100 0 1 0 580 -562 A100 100 0 1 0 380 -562 Z M330 -288 Q480 -248 630 -288 L630 -312 Q630 -398 480 -410 Q330 -398 330 -312 Z",
        )
    }
}
