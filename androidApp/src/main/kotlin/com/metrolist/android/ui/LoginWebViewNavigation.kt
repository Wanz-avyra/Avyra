package com.metrolist.android.ui

import android.content.Context
import android.webkit.WebSettings
import android.content.Intent
import androidx.core.net.toUri
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.shared.playlistimport.AmazonMusicPlaylistImporter
import io.ktor.http.Url

internal fun isTrustedLoginUrl(
    value: String,
    loginUrl: String,
): Boolean {
    val url = runCatching { Url(value) }.getOrNull() ?: return false
    if (url.protocol.name != "https" || url.port != 443 || url.user != null || url.password != null) return false
    val provider = runCatching { Url(loginUrl).host.lowercase() }.getOrNull() ?: return false
    val host = url.host.lowercase()
    val providerRoots = listOf("youtube.com", "spotify.com", "deezer.com", "tidal.com", "apple.com")
    val root =
        providerRoots.firstOrNull { provider == it || provider.endsWith(".$it") }
            ?: AmazonMusicPlaylistImporter.marketplaceHosts.firstOrNull { it == provider }?.removePrefix("music.")
            ?: return false
    if (host == root || host.endsWith(".$root")) return true
    return when (root) {
        // Google sign-in can pass through interstitials such as gds.google.com and regional hosts such as accounts.google.co.uk.
        "youtube.com" -> {
            host == "google.com" || host.endsWith(".google.com") || REGIONAL_GOOGLE_ACCOUNTS.matches(host)
        }

        "spotify.com", "deezer.com", "tidal.com" -> {
            host in setOf("accounts.google.com", "appleid.apple.com", "account.apple.com", "www.facebook.com", "m.facebook.com")
        }

        else -> {
            false
        }
    }
}

internal fun openExternalLoginUrl(
    context: Context,
    url: String,
) {
    if (runCatching { Url(url).protocol.name }.getOrNull() != "https") return
    context.startActivitySafely(Intent(Intent.ACTION_VIEW, url.toUri()))
}

private val REGIONAL_GOOGLE_ACCOUNTS = Regex("""accounts\.google\.(com?\.)?[a-z]{2}""")

/**
 * Google blocks OAuth pages inside WebViews that advertise themselves with the "wv" token, which breaks
 * "Continue with Google" for Spotify and YouTube Music. Present a browser-like user agent instead; everything
 * else about the WebView stays the same.
 */
internal fun browserStyleUserAgent(context: Context): String {
    // A plain desktop Chrome identity: Google's OAuth refuses WebView and mobile clients far more often.
    // The platform default is kept only as a fallback for exotic builds without a Chrome string.
    val desktopChrome =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    return desktopChrome.ifEmpty { WebSettings.getDefaultUserAgent(context) }
}
