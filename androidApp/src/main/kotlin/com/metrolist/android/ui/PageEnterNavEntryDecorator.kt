package com.metrolist.android.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey

/**
 * Entry decorator kept as a pass-through: destinations used to rise and fade in, but page changes are a
 * pure horizontal slide now, so the page must appear at full opacity and final position from its first
 * frame. Anything that dims or scales a destination here would fight the slide.
 */
@Composable
internal fun rememberPageEnterNavEntryDecorator(): NavEntryDecorator<NavKey> =
    remember {
        NavEntryDecorator(onPop = {}) { entry ->
            entry.Content()
        }
    }
