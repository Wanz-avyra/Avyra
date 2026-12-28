package com.metrolist.android.ui.screens.anime

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

/**
 * Sandboxed hardware-accelerated WebView player tailored for anime streaming embeds
 * (desustream, filedon, mega, vidhide, etc.) with true landscape fullscreen, pop-up blocking,
 * and automatic audio focus so Avyra's background music pauses gracefully.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AnimeWebVideoPlayer(
    url: String,
    reloadKey: Int,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var isLoading by remember(url, reloadKey) { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    var customView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    val fullscreenContainer =
        remember(activity) {
            activity?.window?.decorView as? FrameLayout
        }

    fun exitFullscreen() {
        customView?.let { v ->
            fullscreenContainer?.removeView(v)
        }
        customView = null
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        activity?.let { act ->
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Request transient audio focus so music playback pauses while watching anime.
    DisposableEffect(context) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val focusRequest =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                            .build(),
                    )
                    .build()
            } else {
                null
            }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
                audioManager?.requestAudioFocus(focusRequest)
            } else {
                @Suppress("DEPRECATION")
                audioManager?.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN,
                )
            }
        }
        onDispose {
            exitFullscreen()
            webViewRef?.apply {
                stopLoading()
                loadUrl("about:blank")
                destroy()
            }
            webViewRef = null
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
                    audioManager?.abandonAudioFocusRequest(focusRequest)
                } else {
                    @Suppress("DEPRECATION")
                    audioManager?.abandonAudioFocus(null)
                }
            }
        }
    }

    BackHandler(enabled = customView != null) {
        exitFullscreen()
    }

    val initialHost =
        remember(url) {
            runCatching { android.net.Uri.parse(url).host.orEmpty().lowercase() }.getOrDefault("")
        }

    Box(modifier = modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams =
                        ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                    setBackgroundColor(android.graphics.Color.BLACK)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        setSupportMultipleWindows(false)
                        javaScriptCanOpenWindowsAutomatically = false
                        userAgentString =
                            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                    }
                    webViewClient =
                        object : WebViewClient() {
                            override fun onPageStarted(
                                view: WebView?,
                                u: String?,
                                favicon: Bitmap?,
                            ) {
                                isLoading = true
                            }

                            override fun onPageFinished(
                                view: WebView?,
                                u: String?,
                            ) {
                                isLoading = false
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val target = request?.url ?: return true
                                val scheme = target.scheme?.lowercase().orEmpty()
                                if (scheme != "http" && scheme != "https") {
                                    // Block intent://, market://, pop-under app redirects.
                                    return true
                                }
                                val host = target.host?.lowercase().orEmpty()
                                if (initialHost.isNotBlank() &&
                                    host.isNotBlank() &&
                                    host != initialHost &&
                                    !host.endsWith(".$initialHost") &&
                                    request.isForMainFrame &&
                                    request.hasGesture()
                                ) {
                                    // Block ad-click main-frame hijacks away from the embed host.
                                    return true
                                }
                                return false
                            }
                        }
                    webChromeClient =
                        object : WebChromeClient() {
                            override fun onShowCustomView(
                                view: View?,
                                callback: CustomViewCallback?,
                            ) {
                                if (view == null || fullscreenContainer == null) {
                                    callback?.onCustomViewHidden()
                                    return
                                }
                                if (customView != null) {
                                    callback?.onCustomViewHidden()
                                    return
                                }
                                customView = view
                                customViewCallback = callback
                                view.setBackgroundColor(android.graphics.Color.BLACK)
                                fullscreenContainer.addView(
                                    view,
                                    FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                    ),
                                )
                                activity?.let { act ->
                                    act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                    val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
                                    controller.systemBarsBehavior =
                                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                                    controller.hide(WindowInsetsCompat.Type.systemBars())
                                }
                            }

                            override fun onHideCustomView() {
                                exitFullscreen()
                            }
                        }
                    webViewRef = this
                }
            },
            update = { wv ->
                val tag = "$url#$reloadKey"
                if (wv.tag != tag) {
                    wv.tag = tag
                    wv.loadUrl(url)
                }
            },
        )
        if (isLoading) {
            CircularProgressIndicator(
                color = accentColor,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(34.dp),
            )
        }
    }
}
