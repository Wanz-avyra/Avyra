package com.metrolist.shared.auth

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.utils.parseCookieString
import com.metrolist.shared.settings.Settings

// Retained pieces of the removed AuthManager. YouTube account login was removed entirely, so
// these helpers only classify stored cookies and keep the InnerTube session wiring compiling.
// Delegated-session discovery never runs without a signed-in account: every lookup entry point
// below is a deliberate no-op, and the pending check always reports false.

private val supportedAuthCookieNames =
    listOf(
        "SAPISID",
        "__Secure-3PAPISID",
        "__Secure-1PAPISID",
    )

internal fun supportedYouTubeAuthCredential(cookie: String): String? {
    val parsed = parseCookieString(cookie)
    return supportedAuthCookieNames.firstNotNullOfOrNull { name -> parsed[name]?.takeIf(String::isNotEmpty) }
}

fun hasSupportedYouTubeAuthCookie(cookie: String): Boolean = supportedYouTubeAuthCredential(cookie) != null

internal fun resetDelegatedSessionLookup() { }

internal fun isDelegatedSessionLookupPending(): Boolean = false

internal fun requestDelegatedSessionResolution() { }

// Keeps installing whatever non-delegated session data is already stored in settings, so a
// session replacement keeps behaving identically for the no-login build (delegatedSessionId
// can only have been written by a removed login flow, so it stays blank in practice).
internal fun InnerTube.replaceSessionWithStoredDelegation(
    cookie: String?,
    visitorData: String?,
    dataSyncId: String?,
    authUser: String,
    useLoginForBrowse: Boolean,
) {
    val delegatedSessionId =
        Settings.shared.delegatedSessionId.takeIf {
            it.isNotBlank() && !dataSyncId.isNullOrBlank() && Settings.shared.delegatedSessionDataSyncId == dataSyncId
        }
    replaceSession(cookie, visitorData, dataSyncId, authUser, useLoginForBrowse, delegatedSessionId)
}
