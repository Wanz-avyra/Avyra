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

    val PlayFill: ImageVector by lazy {
        materialSymbol(
            name = "Ios.PlayFill",
            pathData = "M335 -725 L705 -495 Q750 -470 705 -445 L335 -215 Q290 -190 290 -245 L290 -695 Q290 -750 335 -725 Z",
        )
    }

    val PauseFill: ImageVector by lazy {
        materialSymbol(
            name = "Ios.PauseFill",
            pathData = "M325 -745 L410 -745 Q435 -745 435 -720 L435 -240 Q435 -215 410 -215 L325 -215 Q300 -215 300 -240 L300 -720 Q300 -745 325 -745 Z M550 -745 L635 -745 Q660 -745 660 -720 L660 -240 Q660 -215 635 -215 L550 -215 Q525 -215 525 -240 L525 -720 Q525 -745 550 -745 Z",
        )
    }

    val SkipNextFill: ImageVector by lazy {
        materialSymbol(
            name = "Ios.SkipNextFill",
            pathData = "M270 -725 L600 -495 Q645 -470 600 -445 L270 -215 Q225 -190 225 -245 L225 -695 Q225 -750 270 -725 Z M680 -745 L710 -745 Q735 -745 735 -720 L735 -240 Q735 -215 710 -215 L680 -215 Q655 -215 655 -240 L655 -720 Q655 -745 680 -745 Z",
        )
    }

    val SkipPreviousFill: ImageVector by lazy {
        materialSymbol(
            name = "Ios.SkipPreviousFill",
            pathData = "M250 -745 L280 -745 Q305 -745 305 -720 L305 -240 Q305 -215 280 -215 L250 -215 Q225 -215 225 -240 L225 -720 Q225 -745 250 -745 Z M690 -725 L360 -495 Q315 -470 360 -445 L690 -215 Q735 -190 735 -245 L735 -695 Q735 -750 690 -725 Z",
        )
    }

    val Heart: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Heart",
            pathData = "M480 -620 C430 -730 300 -790 215 -750 C130 -710 110 -600 150 -490 C195 -365 330 -240 480 -145 C630 -240 765 -365 810 -490 C850 -600 830 -710 745 -750 C660 -790 530 -730 480 -620 Z M480 -600 C515 -695 620 -750 685 -720 C750 -690 760 -600 725 -505 C690 -410 585 -310 480 -240 C375 -310 270 -410 235 -505 C210 -600 200 -690 275 -720 C340 -750 445 -695 480 -600 Z",
        )
    }

    val HeartFill: ImageVector by lazy {
        materialSymbol(
            name = "Ios.HeartFill",
            pathData = "M480 -620 C430 -730 300 -790 215 -750 C130 -710 110 -600 150 -490 C195 -365 330 -240 480 -145 C630 -240 765 -365 810 -490 C850 -600 830 -710 745 -750 C660 -790 530 -730 480 -620 Z",
        )
    }

    val Ellipsis: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Ellipsis",
            pathData = "M165 -480 A65 65 0 1 1 295 -480 A65 65 0 1 1 165 -480 Z M415 -480 A65 65 0 1 1 545 -480 A65 65 0 1 1 415 -480 Z M665 -480 A65 65 0 1 1 795 -480 A65 65 0 1 1 665 -480 Z",
        )
    }

    val ChevronRight: ImageVector by lazy {
        materialSymbol(
            name = "Ios.ChevronRight",
            pathData = "M360 -800 L700 -480 L360 -160 L270 -250 L520 -480 L270 -710 Z",
            autoMirror = true,
        )
    }

    val ChevronLeft: ImageVector by lazy {
        materialSymbol(
            name = "Ios.ChevronLeft",
            pathData = "M600 -800 L260 -480 L600 -160 L690 -250 L440 -480 L690 -710 Z",
            autoMirror = true,
        )
    }

    val ChevronDown: ImageVector by lazy {
        materialSymbol(
            name = "Ios.ChevronDown",
            pathData = "M150 -620 L480 -270 L810 -620 L895 -535 L480 -115 L65 -535 Z",
        )
    }

    val ChevronUp: ImageVector by lazy {
        materialSymbol(
            name = "Ios.ChevronUp",
            pathData = "M150 -340 L480 -690 L810 -340 L895 -425 L480 -845 L65 -425 Z",
        )
    }

    val Trash: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Trash",
            pathData = "M405 -765 L555 -765 L555 -710 L405 -710 Z M215 -680 L745 -680 L745 -625 L215 -625 Z M285 -590 L675 -590 L645 -235 Q640 -185 590 -185 L370 -185 Q320 -185 315 -235 Z M380 -535 L395 -265 L435 -265 L420 -535 Z M460 -535 L460 -265 L500 -265 L500 -535 Z M540 -535 L525 -265 L565 -265 L580 -535 Z",
        )
    }

    val XMarkCircleFill: ImageVector by lazy {
        materialSymbol(
            name = "Ios.XMarkCircleFill",
            pathData = "M140 -480 A340 340 0 1 1 820 -480 A340 340 0 1 1 140 -480 Z M345 -610 L305 -570 L440 -435 L305 -300 L345 -260 L480 -395 L615 -260 L655 -300 L520 -435 L655 -570 L615 -610 L480 -475 Z",
        )
    }

    val ArrowClockwise: ImageVector by lazy {
        materialSymbol(
            name = "Ios.ArrowClockwise",
            pathData = "M560 -770 A290 290 0 1 1 300 -690 L352 -634 A200 200 0 1 0 532 -673 Z M545 -795 L800 -640 L575 -545 L520 -650 Z",
        )
    }

    val Plus: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Plus",
            pathData = "M430 -810 L530 -810 L530 -530 L810 -530 L810 -430 L530 -430 L530 -150 L430 -150 L430 -430 L150 -430 L150 -530 L430 -530 Z",
        )
    }

    val Check: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Check",
            pathData = "M255 -385 L330 -460 L460 -330 L675 -545 Q705 -575 735 -545 L755 -525 Q785 -495 755 -465 L490 -200 Q460 -170 430 -200 Z",
        )
    }

    val XMark: ImageVector by lazy {
        materialSymbol(
            name = "Ios.XMark",
            pathData = "M210 -230 L420 -480 L210 -730 L290 -810 L480 -570 L670 -810 L750 -730 L540 -480 L750 -230 L670 -150 L480 -390 L290 -150 Z",
        )
    }

    val MusicNote: ImageVector by lazy {
        materialSymbol(
            name = "Ios.MusicNote",
            pathData = "M330 -770 L745 -705 L745 -585 L330 -650 Z M330 -650 L378 -650 L378 -320 L330 -320 Z M697 -585 L745 -585 L745 -360 L697 -360 Z M135 -290 A105 75 0 1 1 345 -290 A105 75 0 1 1 135 -290 Z M495 -330 A105 75 0 1 1 705 -330 A105 75 0 1 1 495 -330 Z",
        )
    }

    val ListBullet: ImageVector by lazy {
        materialSymbol(
            name = "Ios.ListBullet",
            pathData = "M147 -680 A58 58 0 1 1 263 -680 A58 58 0 1 1 147 -680 Z M147 -480 A58 58 0 1 1 263 -480 A58 58 0 1 1 147 -480 Z M147 -280 A58 58 0 1 1 263 -280 A58 58 0 1 1 147 -280 Z M360 -715 L770 -715 Q800 -715 800 -680 Q800 -645 770 -645 L360 -645 Q330 -645 330 -680 Q330 -715 360 -715 Z M360 -515 L770 -515 Q800 -515 800 -480 Q800 -445 770 -445 L360 -445 Q330 -445 330 -480 Q330 -515 360 -515 Z M360 -315 L770 -315 Q800 -315 800 -280 Q800 -245 770 -245 L360 -245 Q330 -245 330 -280 Q330 -315 360 -315 Z",
        )
    }
}
