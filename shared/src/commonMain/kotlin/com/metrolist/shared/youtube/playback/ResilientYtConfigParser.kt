package com.metrolist.shared.youtube.playback

import com.metrolist.innertubex.extraction.PlayerConfig
import com.metrolist.innertubex.extraction.YtConfigParser
import com.metrolist.shared.youtube.logging.YtLogger
import kotlinx.coroutines.CancellationException

/**
 * Makes the library's watch-page player-config fetch resilient.
 *
 * Fetching `youtube.com/watch` can fail outright (HTTP error or a page whose
 * player URL cannot be parsed) even though the embed page loads fine. In the
 * library that failure aborts the main extraction pass, leaving only the
 * embedded-client fallback — whose responses are SABR-only and therefore
 * rejected for direct playback — so the whole resolve collapses into a
 * misleading NETWORK error.
 *
 * The embed page yields a consistent player URL + signature timestamp pair, so
 * reuse it as the watch config (without encrypted host flags, which would mark
 * it as an embed-bound config) whenever the watch fetch fails or returns no
 * signature timestamp.
 */
class ResilientYtConfigParser(
    private val delegate: YtConfigParser,
) : YtConfigParser {
    override suspend fun fetchConfig(
        videoId: String,
        useLoginCookies: Boolean,
    ): PlayerConfig {
        val watchConfig =
            try {
                delegate.fetchConfig(videoId, useLoginCookies)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val embedded = fetchEmbeddedFallback(videoId, useLoginCookies)
                if (embedded != null) {
                    YtLogger.w(
                        TAG,
                        "watch player config failed (${error::class.simpleName}); using embedded-page config instead",
                    )
                    return embedded
                }
                throw error
            }
        if (watchConfig.signatureTimestamp != null) return watchConfig
        val embedded = fetchEmbeddedFallback(videoId, useLoginCookies)
        return if (embedded?.signatureTimestamp != null) {
            YtLogger.w(TAG, "watch player config missing signature timestamp; using embedded-page config instead")
            embedded
        } else {
            watchConfig
        }
    }

    override suspend fun fetchEmbeddedConfig(
        videoId: String,
        useLoginCookies: Boolean,
    ): PlayerConfig = delegate.fetchEmbeddedConfig(videoId, useLoginCookies)

    private suspend fun fetchEmbeddedFallback(
        videoId: String,
        useLoginCookies: Boolean,
    ): PlayerConfig? {
        // Anonymous first (the proven path); with cookies only if needed.
        val attempts = if (useLoginCookies) listOf(false, true) else listOf(false)
        for (cookies in attempts) {
            try {
                return delegate.fetchEmbeddedConfig(videoId, cookies).copy(encryptedHostFlags = null)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Try the next variant.
            }
        }
        return null
    }

    private companion object {
        const val TAG = "ResilientYtConfigParser"
    }
}
