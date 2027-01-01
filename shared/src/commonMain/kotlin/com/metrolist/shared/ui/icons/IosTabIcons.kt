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
    val Shuffle: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Shuffle",
            pathData = "M173 -604 L203 -603 L229 -600 L254 -594 L277 -588 L300 -579 L322 -569 L343 -558 L364 -545 L384 -532 L404 -518 L424 -503 L444 -488 L463 -472 L483 -457 L504 -441 L525 -426 L546 -412 L568 -398 L591 -386 L616 -375 L641 -366 L668 -360 L696 -355 L723 -354 L727 -436 L704 -437 L684 -440 L665 -445 L646 -452 L627 -460 L609 -470 L590 -481 L571 -493 L552 -507 L533 -522 L514 -537 L494 -552 L473 -568 L452 -584 L430 -600 L407 -615 L383 -629 L358 -643 L331 -655 L303 -665 L273 -674 L242 -681 L209 -685 L177 -686 Z M177 -274 L209 -275 L242 -279 L273 -286 L303 -295 L331 -305 L358 -317 L383 -331 L407 -345 L430 -360 L452 -376 L473 -392 L494 -408 L514 -423 L533 -438 L552 -453 L571 -467 L590 -479 L609 -490 L627 -500 L646 -508 L665 -515 L684 -520 L704 -523 L727 -524 L723 -606 L696 -605 L668 -600 L641 -594 L616 -585 L591 -574 L568 -562 L546 -548 L525 -534 L504 -519 L483 -503 L463 -488 L444 -472 L424 -457 L404 -442 L384 -428 L364 -415 L343 -402 L322 -391 L300 -381 L277 -372 L254 -366 L229 -360 L203 -357 L173 -356 Z M815 -395 L715 -495 L715 -295 Z M815 -565 L715 -665 L715 -465 Z",
        )
    }

    val Share: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Share",
            pathData = "M205 -545 L205 -155 L755 -155 L755 -545 L665 -545 L665 -245 L295 -245 L295 -545 Z M438 -720 L522 -720 L522 -420 L438 -420 Z M480 -840 L325 -660 L635 -660 Z",
        )
    }

    val Download: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Download",
            pathData = "M205 -715 L295 -715 L295 -245 L665 -245 L665 -715 L755 -715 L755 -155 L205 -155 Z M438 -840 L522 -840 L522 -480 L438 -480 Z M480 -230 L320 -405 L640 -405 Z",
        )
    }

    val SlidersHorizontal: ImageVector by lazy {
        materialSymbol(
            name = "Ios.SlidersHorizontal",
            pathData = "M219 -660 L741 -660 A34 34 0 0 1 775 -626 L775 -626 A34 34 0 0 1 741 -592 L219 -592 A34 34 0 0 1 185 -626 L185 -626 A34 34 0 0 1 219 -660 Z M528 -626 A92 92 0 1 1 712 -626 A92 92 0 1 1 528 -626 Z M568 -626 A52 52 0 1 0 672 -626 A52 52 0 1 0 568 -626 Z M219 -515 L741 -515 A34 34 0 0 1 775 -481 L775 -481 A34 34 0 0 1 741 -447 L219 -447 A34 34 0 0 1 185 -481 L185 -481 A34 34 0 0 1 219 -515 Z M248 -481 A92 92 0 1 1 432 -481 A92 92 0 1 1 248 -481 Z M288 -481 A52 52 0 1 0 392 -481 A52 52 0 1 0 288 -481 Z M219 -370 L741 -370 A34 34 0 0 1 775 -336 L775 -336 A34 34 0 0 1 741 -302 L219 -302 A34 34 0 0 1 185 -336 L185 -336 A34 34 0 0 1 219 -370 Z M448 -336 A92 92 0 1 1 632 -336 A92 92 0 1 1 448 -336 Z M488 -336 A52 52 0 1 0 592 -336 A52 52 0 1 0 488 -336 Z",
        )
    }

    val SlidersVertical: ImageVector by lazy {
        materialSymbol(
            name = "Ios.SlidersVertical",
            pathData = "M334 -775 L334 -775 A34 34 0 0 1 368 -741 L368 -219 A34 34 0 0 1 334 -185 L334 -185 A34 34 0 0 1 300 -219 L300 -741 A34 34 0 0 1 334 -775 Z M242 -400 A92 92 0 1 1 426 -400 A92 92 0 1 1 242 -400 Z M282 -400 A52 52 0 1 0 386 -400 A52 52 0 1 0 282 -400 Z M479 -775 L479 -775 A34 34 0 0 1 513 -741 L513 -219 A34 34 0 0 1 479 -185 L479 -185 A34 34 0 0 1 445 -219 L445 -741 A34 34 0 0 1 479 -775 Z M387 -610 A92 92 0 1 1 571 -610 A92 92 0 1 1 387 -610 Z M427 -610 A52 52 0 1 0 531 -610 A52 52 0 1 0 427 -610 Z M624 -775 L624 -775 A34 34 0 0 1 658 -741 L658 -219 A34 34 0 0 1 624 -185 L624 -185 A34 34 0 0 1 590 -219 L590 -741 A34 34 0 0 1 624 -775 Z M532 -330 A92 92 0 1 1 716 -330 A92 92 0 1 1 532 -330 Z M572 -330 A52 52 0 1 0 676 -330 A52 52 0 1 0 572 -330 Z",
        )
    }

    val Pencil: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Pencil",
            pathData = "M200 -200 L359 -253 L253 -359 Z M253 -359 L647 -753 L753 -647 L359 -253 Z M647 -753 L704 -810 L810 -704 L753 -647 Z",
        )
    }

    val Gear: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Gear",
            pathData = "M195 -480 A285 285 0 1 1 765 -480 A285 285 0 1 1 195 -480 Z M340 -480 A140 140 0 1 0 620 -480 A140 140 0 1 0 340 -480 Z M695 -418 L695 -542 L815 -542 L815 -418 Z M588 -284 L676 -372 L761 -287 L673 -199 Z M418 -265 L542 -265 L542 -145 L418 -145 Z M284 -372 L372 -284 L287 -199 L199 -287 Z M265 -542 L265 -418 L145 -418 L145 -542 Z M372 -676 L284 -588 L199 -673 L287 -761 Z M542 -695 L418 -695 L418 -815 L542 -815 Z M676 -588 L588 -676 L673 -761 L761 -673 Z",
        )
    }

    val Person2: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Person2",
            pathData = "M283 -605 A112 112 0 1 1 507 -605 A112 112 0 1 1 283 -605 Z M250 -235 L250 -315 Q250 -440 395 -455 Q540 -440 540 -315 L540 -235 Z M537 -580 A88 88 0 1 1 713 -580 A88 88 0 1 1 537 -580 Z M495 -235 L495 -305 Q495 -400 625 -412 Q755 -400 755 -305 L755 -235 Z",
        )
    }

    val Person: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Person",
            pathData = "M348 -610 A132 132 0 1 1 612 -610 A132 132 0 1 1 348 -610 Z M268 -175 L268 -295 Q268 -425 480 -442 Q692 -425 692 -295 L692 -175 Z",
        )
    }

    val PersonPlus: ImageVector by lazy {
        materialSymbol(
            name = "Ios.PersonPlus",
            pathData = "M348 -610 A132 132 0 1 1 612 -610 A132 132 0 1 1 348 -610 Z M268 -175 L268 -295 Q268 -425 480 -442 Q692 -425 692 -295 L692 -175 Z M570 -272 A118 118 0 1 1 806 -272 A118 118 0 1 1 570 -272 Z M671 -289 L616 -289 L616 -255 L671 -255 L671 -200 L705 -200 L705 -255 L760 -255 L760 -289 L705 -289 L705 -344 L671 -344 Z",
        )
    }

    val PersonMinus: ImageVector by lazy {
        materialSymbol(
            name = "Ios.PersonMinus",
            pathData = "M348 -610 A132 132 0 1 1 612 -610 A132 132 0 1 1 348 -610 Z M268 -175 L268 -295 Q268 -425 480 -442 Q692 -425 692 -295 L692 -175 Z M570 -272 A118 118 0 1 1 806 -272 A118 118 0 1 1 570 -272 Z M616 -255 L760 -255 L760 -289 L616 -289 Z",
        )
    }

    val ListPlus: ImageVector by lazy {
        materialSymbol(
            name = "Ios.ListPlus",
            pathData = "M213 -690 L577 -690 A33 33 0 0 1 610 -657 L610 -657 A33 33 0 0 1 577 -624 L213 -624 A33 33 0 0 1 180 -657 L180 -657 A33 33 0 0 1 213 -690 Z M213 -555 L577 -555 A33 33 0 0 1 610 -522 L610 -522 A33 33 0 0 1 577 -489 L213 -489 A33 33 0 0 1 180 -522 L180 -522 A33 33 0 0 1 213 -555 Z M213 -420 L497 -420 A33 33 0 0 1 530 -387 L530 -387 A33 33 0 0 1 497 -354 L213 -354 A33 33 0 0 1 180 -387 L180 -387 A33 33 0 0 1 213 -420 Z M654 -405 L716 -405 L716 -336 L785 -336 L785 -274 L716 -274 L716 -205 L654 -205 L654 -274 L585 -274 L585 -336 L654 -336 Z",
        )
    }

    val Headphones: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Headphones",
            pathData = "M168 -440 A312 312 0 0 1 792 -440 L702 -440 A222 222 0 0 0 258 -440 Z M203 -540 L235 -540 A55 55 0 0 1 290 -485 L290 -320 A55 55 0 0 1 235 -265 L203 -265 A55 55 0 0 1 148 -320 L148 -485 A55 55 0 0 1 203 -540 Z M725 -540 L757 -540 A55 55 0 0 1 812 -485 L812 -320 A55 55 0 0 1 757 -265 L725 -265 A55 55 0 0 1 670 -320 L670 -485 A55 55 0 0 1 725 -540 Z",
        )
    }

    val Lock: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Lock",
            pathData = "M330 -535 L630 -535 A62 62 0 0 1 692 -473 L692 -267 A62 62 0 0 1 630 -205 L330 -205 A62 62 0 0 1 268 -267 L268 -473 A62 62 0 0 1 330 -535 Z M288 -525 A192 192 0 0 1 672 -525 L598 -525 A118 118 0 0 0 362 -525 Z M462 -382 L462 -275 L498 -275 L498 -382 L528 -382 L526 -370 L522 -358 L514 -348 L504 -340 L492 -336 L480 -334 L468 -336 L456 -340 L446 -348 L438 -358 L434 -370 L432 -382 Z",
        )
    }

    val LockOpen: ImageVector by lazy {
        materialSymbol(
            name = "Ios.LockOpen",
            pathData = "M330 -535 L630 -535 A62 62 0 0 1 692 -473 L692 -267 A62 62 0 0 1 630 -205 L330 -205 A62 62 0 0 1 268 -267 L268 -473 A62 62 0 0 1 330 -535 Z M288 -525 A192 192 0 0 1 590 -682 L548 -622 A118 118 0 0 0 362 -525 Z M262 -600 L367 -600 L367 -490 L262 -490 Z M462 -382 L462 -275 L498 -275 L498 -382 L528 -382 L526 -370 L522 -358 L514 -348 L504 -340 L492 -336 L480 -334 L468 -336 L456 -340 L446 -348 L438 -358 L434 -370 L432 -382 Z",
        )
    }

    val History: ImageVector by lazy {
        materialSymbol(
            name = "Ios.History",
            pathData = "M640 -736 A302 302 0 1 1 242 -666 L313 -611 A212 212 0 1 0 592 -660 Z M148 -668 L262 -755 L285 -575 Z M454 -638 L506 -638 L506 -470 L454 -470 Z M480 -506 L648 -506 L648 -454 L480 -454 Z",
        )
    }

    val VolumeUp: ImageVector by lazy {
        materialSymbol(
            name = "Ios.VolumeUp",
            pathData = "M175 -565 L345 -565 L545 -730 L545 -230 L345 -395 L175 -395 Z M651 -632 A185 185 0 0 1 651 -328 L615 -380 A122 122 0 0 0 615 -580 Z M741 -714 A305 305 0 0 1 741 -246 L701 -295 A242 242 0 0 0 701 -665 Z",
        )
    }

    val VolumeOff: ImageVector by lazy {
        materialSymbol(
            name = "Ios.VolumeOff",
            pathData = "M175 -565 L345 -565 L545 -730 L545 -230 L345 -395 L175 -395 Z M758 -366 L809 -417 L632 -594 L581 -543 Z M809 -543 L758 -594 L581 -417 L632 -366 Z",
        )
    }

    val InfoFill: ImageVector by lazy {
        materialSymbol(
            name = "Ios.InfoFill",
            pathData = "M148 -480 A332 332 0 1 1 812 -480 A332 332 0 1 1 148 -480 Z M436 -612 A44 44 0 1 0 524 -612 A44 44 0 1 0 436 -612 Z M444 -290 L516 -290 L516 -502 L444 -502 Z",
        )
    }

    val Expand: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Expand",
            pathData = "M165 -795 L400 -795 L400 -707 L253 -707 L253 -560 L165 -560 Z M795 -795 L560 -795 L560 -707 L707 -707 L707 -560 L795 -560 Z M795 -165 L560 -165 L560 -253 L707 -253 L707 -400 L795 -400 Z M165 -165 L400 -165 L400 -253 L253 -253 L253 -400 L165 -400 Z",
        )
    }

    val Compress: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Compress",
            pathData = "M305 -655 L470 -655 L470 -573 L387 -573 L387 -490 L305 -490 Z M655 -655 L490 -655 L490 -573 L573 -573 L573 -490 L655 -490 Z M655 -305 L490 -305 L490 -387 L573 -387 L573 -470 L655 -470 Z M305 -305 L470 -305 L470 -387 L387 -387 L387 -470 L305 -470 Z",
        )
    }

    val Sparkles: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Sparkles",
            pathData = "M395 -800 L457 -627 L630 -565 L457 -503 L395 -330 L333 -503 L160 -565 L333 -627 Z M655 -470 L689 -379 L780 -345 L689 -311 L655 -220 L621 -311 L530 -345 L621 -379 Z M685 -747 L705 -695 L757 -675 L705 -655 L685 -603 L665 -655 L613 -675 L665 -695 Z",
        )
    }

    val Photo: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Photo",
            pathData = "M207 -735 L753 -735 A42 42 0 0 1 795 -693 L795 -267 A42 42 0 0 1 753 -225 L207 -225 A42 42 0 0 1 165 -267 L165 -693 A42 42 0 0 1 207 -735 Z M274 -650 A24 24 0 0 0 250 -626 L250 -334 A24 24 0 0 0 274 -310 L686 -310 A24 24 0 0 0 710 -334 L710 -626 A24 24 0 0 0 686 -650 Z M539 -545 A56 56 0 1 0 651 -545 A56 56 0 1 0 539 -545 Z M705 -320 L612 -462 L530 -385 L420 -495 L255 -320 Z",
        )
    }

    val TvPlay: ImageVector by lazy {
        materialSymbol(
            name = "Ios.TvPlay",
            pathData = "M207 -705 L753 -705 A52 52 0 0 1 805 -653 L805 -307 A52 52 0 0 1 753 -255 L207 -255 A52 52 0 0 1 155 -307 L155 -653 A52 52 0 0 1 207 -705 Z M258 -628 A26 26 0 0 0 232 -602 L232 -358 A26 26 0 0 0 258 -332 L702 -332 A26 26 0 0 0 728 -358 L728 -602 A26 26 0 0 0 702 -628 Z M445 -545 L445 -415 L580 -480 Z M440 -255 L520 -255 L520 -200 L440 -200 Z M345 -200 L615 -200 L615 -158 L345 -158 Z",
        )
    }

    val Minus: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Minus",
            pathData = "M240 -520 L720 -520 A40 40 0 0 1 760 -480 L760 -480 A40 40 0 0 1 720 -440 L240 -440 A40 40 0 0 1 200 -480 L200 -480 A40 40 0 0 1 240 -520 Z",
        )
    }

    val Globe: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Globe",
            pathData = "M148 -480 A332 332 0 1 1 812 -480 A332 332 0 1 1 148 -480 Z M218 -480 A262 262 0 1 0 742 -480 A262 262 0 1 0 218 -480 Z M212 -497 L748 -497 L748 -461 L212 -461 Z M325 -480 A155 262 0 1 1 0 635 -480 A155 262 0 1 1 0 325 -480 Z M372 -480 A108 212 0 1 0 0 588 -480 A108 212 0 1 0 0 372 -480 Z",
        )
    }

    val QuestionMark: ImageVector by lazy {
        materialSymbol(
            name = "Ios.QuestionMark",
            pathData = "M268 -558 A212 212 0 1 1 524 -358 L506 -442 A126 126 0 1 0 354 -561 Z M444 -435 L516 -435 L516 -270 L444 -270 Z M430 -238 A50 50 0 1 1 530 -238 A50 50 0 1 1 430 -238 Z",
        )
    }

    val Repeat: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Repeat",
            pathData = "M227 -515 A255 255 0 0 1 733 -515 L656 -505 A178 178 0 0 0 304 -505 Z M818 -442 L698 -562 L662 -415 Z M733 -445 A255 255 0 0 1 227 -445 L304 -455 A178 178 0 0 0 656 -455 Z M142 -518 L262 -398 L298 -545 Z",
        )
    }

    val RepeatOne: ImageVector by lazy {
        materialSymbol(
            name = "Ios.RepeatOne",
            pathData = "M227 -515 A255 255 0 0 1 733 -515 L656 -505 A178 178 0 0 0 304 -505 Z M818 -442 L698 -562 L662 -415 Z M733 -445 A255 255 0 0 1 227 -445 L304 -455 A178 178 0 0 0 656 -455 Z M142 -518 L262 -398 L298 -545 Z M466 -562 L496 -562 L496 -417 L466 -417 Z M466 -562 L418 -512 L466 -512 Z",
        )
    }

    val ChartBars: ImageVector by lazy {
        materialSymbol(
            name = "Ios.ChartBars",
            pathData = "M245 -485 L360 -485 L360 -225 L245 -225 Z M422 -625 L537 -625 L537 -225 L422 -225 Z M599 -415 L714 -415 L714 -225 L599 -225 Z",
        )
    }

    val Ban: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Ban",
            pathData = "M148 -480 A332 332 0 1 1 812 -480 A332 332 0 1 1 148 -480 Z M232 -480 A248 248 0 1 0 728 -480 A248 248 0 1 0 232 -480 Z M748 -679 L679 -748 L212 -281 L281 -212 Z",
        )
    }

    val Moon: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Moon",
            pathData = "M168 -480 A312 312 0 1 1 792 -480 A312 312 0 1 1 168 -480 Z M346 -562 A272 272 0 1 0 890 -562 A272 272 0 1 0 346 -562 Z",
        )
    }

    val Mic: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Mic",
            pathData = "M480 -785 L480 -785 A78 78 0 0 1 558 -707 L558 -468 A78 78 0 0 1 480 -390 L480 -390 A78 78 0 0 1 402 -468 L402 -707 A78 78 0 0 1 480 -785 Z M695 -535 A215 215 0 0 1 265 -535 L338 -535 A142 142 0 0 0 622 -535 Z M456 -365 L504 -365 L504 -210 L456 -210 Z M371 -212 L589 -212 A23 23 0 0 1 612 -189 L612 -189 A23 23 0 0 1 589 -166 L371 -166 A23 23 0 0 1 348 -189 L348 -189 A23 23 0 0 1 371 -212 Z",
        )
    }

    val ArrowUpRightSquare: ImageVector by lazy {
        materialSymbol(
            name = "Ios.ArrowUpRightSquare",
            pathData = "M205 -612 L205 -155 L805 -155 L805 -402 L712 -402 L712 -248 L298 -248 L298 -519 L348 -519 L348 -612 Z M710 -588 L648 -650 L380 -382 L442 -320 Z M798 -798 L578 -778 L778 -578 Z",
        )
    }

    val ChartLineUp: ImageVector by lazy {
        materialSymbol(
            name = "Ios.ChartLineUp",
            pathData = "M210 -237 L389 -404 L544 -323 L778 -633 L718 -677 L506 -387 L371 -476 L160 -293 Z M848 -755 L672 -718 L762 -578 Z",
        )
    }

    val ArrowCounterclockwise: ImageVector by lazy {
        materialSymbol(
            name = "Ios.ArrowCounterclockwise",
            pathData = "M400 -770 A290 290 0 0 0 660 -690 L608 -634 A200 200 0 1 1 428 -673 Z M415 -795 L160 -640 L385 -545 L440 -650 Z",
        )
    }

    val CloudUpload: ImageVector by lazy {
        materialSymbol(
            name = "Ios.CloudUpload",
            pathData = "M255 -435 A175 175 0 1 1 605 -435 A175 175 0 1 1 255 -435 Z M450 -485 A145 145 0 1 1 740 -485 A145 145 0 1 1 450 -485 Z M200 -375 A125 125 0 1 1 450 -375 A125 125 0 1 1 200 -375 Z M295 -420 L665 -420 A60 60 0 0 1 725 -360 L725 -290 A60 60 0 0 1 665 -230 L295 -230 A60 60 0 0 1 235 -290 L235 -360 A60 60 0 0 1 295 -420 Z M444 -640 L516 -640 L516 -390 L444 -390 Z M480 -755 L355 -585 L605 -585 Z",
        )
    }

    val Pin: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Pin",
            pathData = "M560 -782 L742 -600 L622 -480 L440 -662 Z M440 -662 L622 -480 L542 -400 L360 -582 Z M360 -582 L542 -400 L278 -235 Z",
        )
    }

    val Bookmark: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Bookmark",
            pathData = "M298 -785 L662 -785 L662 -195 L480 -342 L298 -195 Z",
        )
    }

    val Trophy: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Trophy",
            pathData = "M328 -752 L632 -752 L614 -562 Q602 -478 538 -458 L538 -382 L422 -382 L422 -458 Q358 -478 346 -562 Z M297 -499 A132 132 0 0 1 297 -751 L312 -705 A84 84 0 0 0 312 -545 Z M663 -751 A132 132 0 0 1 663 -499 L648 -545 A84 84 0 0 0 648 -705 Z M444 -382 L516 -382 L516 -267 L444 -267 Z M348 -267 L612 -267 L612 -215 L348 -215 Z",
        )
    }

    val Palette: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Palette",
            pathData = "M178 -472 A302 302 0 1 1 782 -472 A302 302 0 1 1 178 -472 Z M406 -348 A76 76 0 1 0 558 -348 A76 76 0 1 0 406 -348 Z M318 -578 A40 40 0 1 0 398 -578 A40 40 0 1 0 318 -578 Z M482 -622 A40 40 0 1 0 562 -622 A40 40 0 1 0 482 -622 Z M585 -498 A40 40 0 1 0 665 -498 A40 40 0 1 0 585 -498 Z",
        )
    }

    val Eye: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Eye",
            pathData = "M165 -480 Q480 -775 795 -480 Q480 -185 165 -480 Z M382 -480 A98 98 0 1 0 578 -480 A98 98 0 1 0 382 -480 Z",
        )
    }

    val EyeSlash: ImageVector by lazy {
        materialSymbol(
            name = "Ios.EyeSlash",
            pathData = "M165 -480 Q480 -775 795 -480 Q480 -185 165 -480 Z M382 -480 A98 98 0 1 0 578 -480 A98 98 0 1 0 382 -480 Z M780 -718 L718 -780 L180 -242 L242 -180 Z",
        )
    }

    val StarFill: ImageVector by lazy {
        materialSymbol(
            name = "Ios.StarFill",
            pathData = "M480 -802 L561 -592 L786 -580 L611 -437 L669 -219 L480 -342 L291 -219 L349 -437 L174 -580 L399 -592 Z",
        )
    }

    val Star: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Star",
            pathData = "M480 -802 L561 -592 L786 -580 L611 -437 L669 -219 L480 -342 L291 -219 L349 -437 L174 -580 L399 -592 Z M428 -551 L285 -543 L396 -453 L360 -314 L480 -392 L600 -314 L564 -453 L675 -543 L532 -551 L480 -685 Z",
        )
    }

    val Bell: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Bell",
            pathData = "M434 -748 A46 46 0 1 1 526 -748 A46 46 0 1 1 434 -748 Z M328 -278 L328 -438 Q328 -628 480 -662 Q632 -628 632 -438 L632 -278 Z M329 -278 L631 -278 A31 31 0 0 1 662 -247 L662 -247 A31 31 0 0 1 631 -216 L329 -216 A31 31 0 0 1 298 -247 L298 -247 A31 31 0 0 1 329 -278 Z M438 -188 A42 42 0 1 1 522 -188 A42 42 0 1 1 438 -188 Z",
        )
    }

    val BellPlus: ImageVector by lazy {
        materialSymbol(
            name = "Ios.BellPlus",
            pathData = "M434 -748 A46 46 0 1 1 526 -748 A46 46 0 1 1 434 -748 Z M328 -278 L328 -438 Q328 -628 480 -662 Q632 -628 632 -438 L632 -278 Z M329 -278 L631 -278 A31 31 0 0 1 662 -247 L662 -247 A31 31 0 0 1 631 -216 L329 -216 A31 31 0 0 1 298 -247 L298 -247 A31 31 0 0 1 329 -278 Z M438 -188 A42 42 0 1 1 522 -188 A42 42 0 1 1 438 -188 Z M560 -292 A108 108 0 1 1 776 -292 A108 108 0 1 1 560 -292 Z M653 -307 L604 -307 L604 -277 L653 -277 L653 -228 L683 -228 L683 -277 L732 -277 L732 -307 L683 -307 L683 -356 L653 -356 Z",
        )
    }

    val Gauge: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Gauge",
            pathData = "M178 -395 A302 302 0 0 1 782 -395 L704 -395 A224 224 0 0 0 256 -395 Z M480 -395 L695 -585 L728 -535 L518 -355 Z M424 -395 A56 56 0 1 1 536 -395 A56 56 0 1 1 424 -395 Z",
        )
    }

    val DocOnDoc: ImageVector by lazy {
        materialSymbol(
            name = "Ios.DocOnDoc",
            pathData = "M393 -775 L708 -775 A45 45 0 0 1 753 -730 L753 -275 A45 45 0 0 1 708 -230 L393 -230 A45 45 0 0 1 348 -275 L348 -730 A45 45 0 0 1 393 -775 Z M253 -660 L568 -660 A45 45 0 0 1 613 -615 L613 -160 A45 45 0 0 1 568 -115 L253 -115 A45 45 0 0 1 208 -160 L208 -615 A45 45 0 0 1 253 -660 Z M311 -585 A28 28 0 0 0 283 -557 L283 -218 A28 28 0 0 0 311 -190 L510 -190 A28 28 0 0 0 538 -218 L538 -557 A28 28 0 0 0 510 -585 Z",
        )
    }

    val FastForward: ImageVector by lazy {
        materialSymbol(
            name = "Ios.FastForward",
            pathData = "M295 -685 L295 -275 L565 -480 Z M535 -685 L535 -275 L805 -480 Z",
        )
    }

    val Shield: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Shield",
            pathData = "M480 -792 L732 -702 L732 -482 Q732 -278 480 -158 Q228 -278 228 -482 L228 -702 Z",
        )
    }

    val ErrorOctagon: ImageVector by lazy {
        materialSymbol(
            name = "Ios.ErrorOctagon",
            pathData = "M787 -353 L607 -173 L353 -173 L173 -353 L173 -607 L353 -787 L607 -787 L787 -607 Z M458 -430 L502 -430 L502 -605 L458 -605 Z M446 -345 A34 34 0 1 0 514 -345 A34 34 0 1 0 446 -345 Z",
        )
    }

    val WarningTriangle: ImageVector by lazy {
        materialSymbol(
            name = "Ios.WarningTriangle",
            pathData = "M480 -745 L805 -215 L155 -215 Z M461 -340 L499 -340 L499 -495 L461 -495 Z M450 -268 A30 30 0 1 0 510 -268 A30 30 0 1 0 450 -268 Z",
        )
    }

    val Link: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Link",
            pathData = "M254 -342 A195 112 0 1 1 -45 530 -618 A195 112 0 1 1 -45 254 -342 Z M294 -382 A138 62 0 1 0 -45 490 -578 A138 62 0 1 0 -45 294 -382 Z M430 -342 A195 112 0 1 1 -45 706 -618 A195 112 0 1 1 -45 430 -342 Z M470 -382 A138 62 0 1 0 -45 666 -578 A138 62 0 1 0 -45 470 -382 Z",
        )
    }

    val Puzzle: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Puzzle",
            pathData = "M300 -662 L660 -662 A52 52 0 0 1 712 -610 L712 -250 A52 52 0 0 1 660 -198 L300 -198 A52 52 0 0 1 248 -250 L248 -610 A52 52 0 0 1 300 -662 Z M392 -662 A88 88 0 1 1 568 -662 A88 88 0 1 1 392 -662 Z M166 -430 A82 82 0 1 1 330 -430 A82 82 0 1 1 166 -430 Z M630 -430 A82 82 0 1 1 794 -430 A82 82 0 1 1 630 -430 Z",
        )
    }

    val SealCheck: ImageVector by lazy {
        materialSymbol(
            name = "Ios.SealCheck",
            pathData = "M480 -812 L555 -758 L646 -768 L684 -684 L768 -646 L758 -555 L812 -480 L758 -405 L768 -314 L684 -276 L646 -192 L555 -202 L480 -148 L405 -202 L314 -192 L276 -276 L192 -314 L202 -405 L148 -480 L202 -555 L192 -646 L276 -684 L314 -768 L405 -758 Z M328 -458 L452 -332 L648 -536 L608 -578 L452 -408 L368 -498 Z",
        )
    }

    val CodeBracket: ImageVector by lazy {
        materialSymbol(
            name = "Ios.CodeBracket",
            pathData = "M365 -665 L248 -480 L365 -295 L455 -360 L365 -480 L455 -600 Z M595 -665 L712 -480 L595 -295 L505 -360 L595 -480 L505 -600 Z M669 -383 L690 -447 L291 -577 L270 -513 Z",
        )
    }

    val RectangleArrowRight: ImageVector by lazy {
        materialSymbol(
            name = "Ios.RectangleArrowRight",
            pathData = "M217 -735 L618 -735 A42 42 0 0 1 660 -693 L660 -267 A42 42 0 0 1 618 -225 L217 -225 A42 42 0 0 1 175 -267 L175 -693 A42 42 0 0 1 217 -735 Z M278 -658 A26 26 0 0 0 252 -632 L252 -328 A26 26 0 0 0 278 -302 L557 -302 A26 26 0 0 0 583 -328 L583 -632 A26 26 0 0 0 557 -658 Z M515 -517 L740 -517 L740 -443 L515 -443 Z M742 -582 L742 -378 L885 -480 Z",
        )
    }

    val Database: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Database",
            pathData = "M278 -612 L682 -612 L682 -228 L278 -228 Z M278 -612 A202 72 0 1 1 682 -612 A202 72 0 1 1 278 -612 Z M302 -455 L658 -455 L658 -482 L302 -482 Z M302 -350 L658 -350 L658 -377 L302 -377 Z",
        )
    }

    val Wifi: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Wifi",
            pathData = "M126 -465 A385 385 0 0 1 834 -465 L758 -433 A302 302 0 0 0 202 -433 Z M240 -443 A272 272 0 0 1 720 -443 L653 -407 A196 196 0 0 0 307 -407 Z M342 -411 A168 168 0 0 1 618 -411 L562 -372 A100 100 0 0 0 398 -372 Z M426 -315 A54 54 0 1 1 534 -315 A54 54 0 1 1 426 -315 Z",
        )
    }

    val Podcast: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Podcast",
            pathData = "M193 -438 A302 302 0 0 1 767 -438 L704 -418 A236 236 0 0 0 256 -418 Z M294 -424 A202 202 0 0 1 666 -424 L611 -400 A142 142 0 0 0 349 -400 Z M418 -345 A62 62 0 1 1 542 -345 A62 62 0 1 1 418 -345 Z M457 -345 L503 -345 L503 -150 L457 -150 Z",
        )
    }

    val Radio: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Radio",
            pathData = "M285 -188 A292 292 0 0 1 285 -622 L322 -580 A236 236 0 0 0 322 -230 Z M343 -281 A185 185 0 0 1 343 -529 L383 -492 A130 130 0 0 0 383 -318 Z M675 -622 A292 292 0 0 1 675 -188 L638 -230 A236 236 0 0 0 638 -580 Z M617 -529 A185 185 0 0 1 617 -281 L577 -318 A130 130 0 0 0 577 -492 Z M424 -405 A56 56 0 1 1 536 -405 A56 56 0 1 1 424 -405 Z M418 -335 L542 -335 A30 30 0 0 1 572 -305 L572 -215 A30 30 0 0 1 542 -185 L418 -185 A30 30 0 0 1 388 -215 L388 -305 A30 30 0 0 1 418 -335 Z",
        )
    }

    val DocText: ImageVector by lazy {
        materialSymbol(
            name = "Ios.DocText",
            pathData = "M334 -782 L626 -782 A46 46 0 0 1 672 -736 L672 -224 A46 46 0 0 1 626 -178 L334 -178 A46 46 0 0 1 288 -224 L288 -736 A46 46 0 0 1 334 -782 Z M385 -707 A22 22 0 0 0 363 -685 L363 -275 A22 22 0 0 0 385 -253 L575 -253 A22 22 0 0 0 597 -275 L597 -685 A22 22 0 0 0 575 -707 Z M390 -628 L572 -628 L572 -594 L390 -594 Z M390 -518 L572 -518 L572 -484 L390 -484 Z M390 -408 L522 -408 L522 -374 L390 -374 Z",
        )
    }

    val ThumbDown: ImageVector by lazy {
        materialSymbol(
            name = "Ios.ThumbDown",
            pathData = "M373 -615 L608 -615 A55 55 0 0 1 663 -560 L663 -370 A55 55 0 0 1 608 -315 L373 -315 A55 55 0 0 1 318 -370 L318 -560 A55 55 0 0 1 373 -615 Z M405 -545 L285 -375 L258 -208 L352 -178 L425 -345 L445 -455 Z",
        )
    }

    val Album: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Album",
            pathData = "M280 -742 L680 -742 A62 62 0 0 1 742 -680 L742 -280 A62 62 0 0 1 680 -218 L280 -218 A62 62 0 0 1 218 -280 L218 -680 A62 62 0 0 1 280 -742 Z M328 -480 A152 152 0 1 0 632 -480 A152 152 0 1 0 328 -480 Z M434 -480 A46 46 0 1 1 526 -480 A46 46 0 1 1 434 -480 Z",
        )
    }

    val DragDots: ImageVector by lazy {
        materialSymbol(
            name = "Ios.DragDots",
            pathData = "M314 -642 A54 54 0 1 1 422 -642 A54 54 0 1 1 314 -642 Z M314 -480 A54 54 0 1 1 422 -480 A54 54 0 1 1 314 -480 Z M314 -318 A54 54 0 1 1 422 -318 A54 54 0 1 1 314 -318 Z M538 -642 A54 54 0 1 1 646 -642 A54 54 0 1 1 538 -642 Z M538 -480 A54 54 0 1 1 646 -480 A54 54 0 1 1 538 -480 Z M538 -318 A54 54 0 1 1 646 -318 A54 54 0 1 1 538 -318 Z",
        )
    }

    val Grid: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Grid",
            pathData = "M266 -732 L412 -732 A38 38 0 0 1 450 -694 L450 -548 A38 38 0 0 1 412 -510 L266 -510 A38 38 0 0 1 228 -548 L228 -694 A38 38 0 0 1 266 -732 Z M548 -732 L694 -732 A38 38 0 0 1 732 -694 L732 -548 A38 38 0 0 1 694 -510 L548 -510 A38 38 0 0 1 510 -548 L510 -694 A38 38 0 0 1 548 -732 Z M266 -450 L412 -450 A38 38 0 0 1 450 -412 L450 -266 A38 38 0 0 1 412 -228 L266 -228 A38 38 0 0 1 228 -266 L228 -412 A38 38 0 0 1 266 -450 Z M548 -450 L694 -450 A38 38 0 0 1 732 -412 L732 -266 A38 38 0 0 1 694 -228 L548 -228 A38 38 0 0 1 510 -266 L510 -412 A38 38 0 0 1 548 -450 Z",
        )
    }

    val Hierarchy: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Hierarchy",
            pathData = "M388 -765 L572 -765 L572 -653 L388 -653 Z M464 -653 L496 -653 L496 -558 L464 -558 Z M342 -558 L618 -558 L618 -526 L342 -526 Z M328 -526 L360 -526 L360 -444 L328 -444 Z M600 -526 L632 -526 L632 -444 L600 -444 Z M248 -444 L432 -444 L432 -332 L248 -332 Z M528 -444 L712 -444 L712 -332 L528 -332 Z",
        )
    }

    val Phone: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Phone",
            pathData = "M384 -792 L576 -792 A56 56 0 0 1 632 -736 L632 -224 A56 56 0 0 1 576 -168 L384 -168 A56 56 0 0 1 328 -224 L328 -736 A56 56 0 0 1 384 -792 Z M418 -728 A30 30 0 0 0 388 -698 L388 -262 A30 30 0 0 0 418 -232 L542 -232 A30 30 0 0 0 572 -262 L572 -698 A30 30 0 0 0 542 -728 Z M443 -302 L517 -302 L517 -275 L443 -275 Z",
        )
    }

    val Car: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Car",
            pathData = "M328 -578 L402 -692 L558 -692 L632 -578 Z M270 -578 L690 -578 A52 52 0 0 1 742 -526 L742 -398 A52 52 0 0 1 690 -346 L270 -346 A52 52 0 0 1 218 -398 L218 -526 A52 52 0 0 1 270 -578 Z M292 -342 A56 56 0 1 0 404 -342 A56 56 0 1 0 292 -342 Z M556 -342 A56 56 0 1 0 668 -342 A56 56 0 1 0 556 -342 Z",
        )
    }

    val Ticket: ImageVector by lazy {
        materialSymbol(
            name = "Ios.Ticket",
            pathData = "M224 -642 L736 -642 A46 46 0 0 1 782 -596 L782 -364 A46 46 0 0 1 736 -318 L224 -318 A46 46 0 0 1 178 -364 L178 -596 A46 46 0 0 1 224 -642 Z M106 -480 A72 72 0 1 0 250 -480 A72 72 0 1 0 106 -480 Z M710 -480 A72 72 0 1 0 854 -480 A72 72 0 1 0 710 -480 Z M465 -318 L495 -318 L495 -642 L465 -642 Z",
        )
    }

    val MagnifierSlash: ImageVector by lazy {
        materialSymbol(
            name = "Ios.MagnifierSlash",
            pathData = "M150 -540 A270 270 0 1 1 690 -540 A270 270 0 1 1 150 -540 Z M235 -540 A185 185 0 1 0 605 -540 A185 185 0 1 0 235 -540 Z M593 -451 L755 -289 Q755 -205 671 -205 L509 -367 Z M785 -727 L727 -785 L175 -233 L233 -175 Z",
        )
    }

    val CaptionsRect: ImageVector by lazy {
        materialSymbol(
            name = "Ios.CaptionsRect",
            pathData = "M240 -692 L720 -692 A62 62 0 0 1 782 -630 L782 -330 A62 62 0 0 1 720 -268 L240 -268 A62 62 0 0 1 178 -330 L178 -630 A62 62 0 0 1 240 -692 Z M289 -617 A36 36 0 0 0 253 -581 L253 -379 A36 36 0 0 0 289 -343 L671 -343 A36 36 0 0 0 707 -379 L707 -581 A36 36 0 0 0 671 -617 Z M330 -542 L418 -542 A32 32 0 0 1 450 -510 L450 -450 A32 32 0 0 1 418 -418 L330 -418 A32 32 0 0 1 298 -450 L298 -510 A32 32 0 0 1 330 -542 Z M540 -542 L628 -542 A32 32 0 0 1 660 -510 L660 -450 A32 32 0 0 1 628 -418 L540 -418 A32 32 0 0 1 508 -450 L508 -510 A32 32 0 0 1 540 -542 Z",
        )
    }

    val SidebarLeft: ImageVector by lazy {
        materialSymbol(
            name = "Ios.SidebarLeft",
            pathData = "M220 -732 L740 -732 A52 52 0 0 1 792 -680 L792 -280 A52 52 0 0 1 740 -228 L220 -228 A52 52 0 0 1 168 -280 L168 -680 A52 52 0 0 1 220 -732 Z M273 -657 A30 30 0 0 0 243 -627 L243 -333 A30 30 0 0 0 273 -303 L687 -303 A30 30 0 0 0 717 -333 L717 -627 A30 30 0 0 0 687 -657 Z M243 -657 L415 -657 L415 -303 L243 -303 Z M478 -552 L670 -552 L670 -506 L478 -506 Z M478 -457 L670 -457 L670 -411 L478 -411 Z",
        )
    }
}
