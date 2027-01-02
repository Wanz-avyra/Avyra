/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.assistant

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.api.assistant.AiAssistantClient
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.repository.LyricsRepository
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.playback.LocalPlaybackController
import com.metrolist.shared.ui.playback.PlaybackController
import org.koin.mp.KoinPlatform
import com.metrolist.shared.api.assistant.AiAssistantException
import com.metrolist.shared.api.assistant.AiChatMessage
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.ai_action_lyrics_header
import com.metrolist.shared.generated.resources.ai_action_lyrics_more
import com.metrolist.shared.generated.resources.ai_action_lyrics_not_found
import com.metrolist.shared.generated.resources.ai_action_not_found
import com.metrolist.shared.generated.resources.ai_action_playing
import com.metrolist.shared.generated.resources.ai_assistant_clear
import com.metrolist.shared.generated.resources.ai_assistant_error_generic
import com.metrolist.shared.generated.resources.ai_assistant_greeting
import com.metrolist.shared.generated.resources.ai_assistant_greeting_body
import com.metrolist.shared.generated.resources.ai_assistant_hint
import com.metrolist.shared.generated.resources.ai_assistant_not_configured
import com.metrolist.shared.generated.resources.ai_assistant_open
import com.metrolist.shared.generated.resources.ai_assistant_rate_limited
import com.metrolist.shared.generated.resources.ai_assistant_retry
import com.metrolist.shared.generated.resources.ai_assistant_send
import com.metrolist.shared.generated.resources.ai_assistant_status_error
import com.metrolist.shared.generated.resources.ai_assistant_status_idle
import com.metrolist.shared.generated.resources.ai_assistant_status_speaking
import com.metrolist.shared.generated.resources.ai_assistant_status_thinking
import com.metrolist.shared.generated.resources.ai_assistant_title
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.LocalNavigationBusy
import com.metrolist.shared.ui.navigation.NavigationBackHandler
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.Song
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import com.metrolist.shared.ui.components.GlassButton
import com.metrolist.shared.ui.icons.IosTabIcons
import com.metrolist.shared.ui.components.IosEasingStandard

/** What Avy is doing right now; drives his expression, mouth, gaze and gestures. */
enum class AiAssistantPersonaState {
    Idle,
    Thinking,
    Speaking,
    Happy,
    Error,
}

/**
 * Floating AI assistant for Avyra: a small bubble with Avy — a cool little
 * robot drawn in code — docked above the mini player / navigation bar. Tapping
 * it grows the chat page smoothly out of the bubble corner. Avy reacts while
 * answering — thinking glances, a talking LED mouth during the typewriter
 * reveal, a happy bounce afterwards — and he waves when you tap him.
 *
 * Drop it into the top-level shell Box and give it the shell's floating
 * actions bottom inset so the bubble clears the mini player and nav bar.
 */
// Obsidian Liquid Glass x Emerald palette for the redesigned Avyra AI Orb & Chat
private val AiObsidian = Color(0xFF050506)
private val AiSurface = Color(0xFF0D0E11)
private val AiGlass = Color(0xFF141418).copy(alpha = 0.88f)
private val AiGold = Color(0xFF20CE5E)
private val AiGoldBright = Color(0xFF5BE593)
private val AiGoldDeep = Color(0xFF0FA84A)
private val AiIce = Color(0xFFCB80A9)
private val AiEmerald = Color(0xFF34D399)
private val AiError = Color(0xFFF87171)
private val AiBorder = Color.White.copy(alpha = 0.11f)
private val AiGoldBorder = Color(0xFF20CE5E).copy(alpha = 0.45f)

@Composable
fun AiAssistantHost(
    bottomInset: Dp,
    songContext: String? = null,
    bubbleVisible: Boolean = true,
    extraBottomOffset: Dp = 16.dp,
    database: MusicDatabase? = null,
    modifier: Modifier = Modifier,
) {
    if (!Settings.shared.aiAssistantEnabled) return

    var open by rememberSaveable { mutableStateOf(false) }
    var personaState by remember { mutableStateOf(AiAssistantPersonaState.Idle) }
    val messages =
        remember {
            mutableStateListOf<AiChatMessage>().apply {
                addAll(AiAssistantClient.decodeHistory(Settings.shared.aiAssistantHistoryJson))
            }
        }
    var isLoading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var typingIndex by remember { mutableIntStateOf(-1) }
    var typingChars by remember { mutableIntStateOf(0) }
    var openCount by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val client = remember { AiAssistantClient() }
    val playbackController = LocalPlaybackController.current
    val playbackState = playbackController?.state?.collectAsState()
    val currentSongId = playbackState?.value?.currentSong?.id
    val isPlaybackPlaying = playbackState?.value?.isPlaying == true
    val resolvedSongsCache = remember { mutableStateMapOf<String, SongItem>() }
    val failedSongKeys = remember { mutableStateMapOf<String, Boolean>() }
    val loadingSongKeys = remember { mutableStateMapOf<String, Boolean>() }
    val lyricsRepository =
        remember {
            runCatching { KoinPlatform.getKoin().get<LyricsRepository>() }.getOrNull()
        }
    val playingText = stringResource(Res.string.ai_action_playing)
    val notFoundText = stringResource(Res.string.ai_action_not_found)
    val lyricsNotFoundText = stringResource(Res.string.ai_action_lyrics_not_found)
    val lyricsHeaderText = stringResource(Res.string.ai_action_lyrics_header)
    val lyricsMoreText = stringResource(Res.string.ai_action_lyrics_more)
    val notConfiguredText = stringResource(Res.string.ai_assistant_not_configured)
    val genericErrorText = stringResource(Res.string.ai_assistant_error_generic)
    val rateLimitedText = stringResource(Res.string.ai_assistant_rate_limited)

    fun persistHistory() {
        Settings.shared.aiAssistantHistoryJson = AiAssistantClient.encodeHistory(messages)
    }

    fun friendlyError(error: Throwable): String =
        when (error) {
            is AiAssistantException -> {
                when {
                    error.status == 402 || error.status == 429 -> rateLimitedText
                    error.code == "AI_ASSISTANT_NOT_CONFIGURED" || error.status == 503 -> notConfiguredText
                    else -> genericErrorText
                }
            }
            else -> genericErrorText
        }

    fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || isLoading) return
        messages += AiChatMessage.user(clean)
        persistHistory()
        errorText = null
        personaState = AiAssistantPersonaState.Thinking
        isLoading = true
        typingIndex = -1
        // Direct actions first: "putar X" plays X, "lirik X" fetches X's lyrics —
        // Avy actually does them instead of just talking about them.
        val offline = !PlaybackNetworkStateStore.current.connected
        val parsedAction = parseAssistantAction(clean)
        if (offline && parsedAction == null) {
            // Free-form chat needs the server; offline we only handle play and lyrics commands.
            messages += AiChatMessage.assistant(AiOfflineChatReply)
            persistHistory()
            isLoading = false
            personaState = AiAssistantPersonaState.Happy
            return
        }
        if (parsedAction != null) {
            val (actionType, query) = parsedAction
            scope.launch {
                try {
                    val reply =
                        runAssistantAction(
                            action = actionType,
                            query = query,
                            songContext = songContext,
                            playbackController = playbackController,
                            lyricsRepository = lyricsRepository,
                            playingText = playingText,
                            notFoundText = notFoundText,
                            lyricsNotFoundText = lyricsNotFoundText,
                            lyricsHeaderText = lyricsHeaderText,
                            lyricsMoreText = lyricsMoreText,
                            offline = offline,
                            database = database,
                        )
                    isLoading = false
                    messages += AiChatMessage.assistant(reply)
                    persistHistory()
                    if (open) {
                        personaState = AiAssistantPersonaState.Speaking
                        typingIndex = messages.lastIndex
                        typingChars = 0
                    } else {
                        personaState = AiAssistantPersonaState.Happy
                    }
                } catch (e: CancellationException) {
                    isLoading = false
                    throw e
                } catch (e: Exception) {
                    isLoading = false
                    personaState = AiAssistantPersonaState.Error
                    errorText = genericErrorText
                }
            }
            return
        }
        // Cancel a still-revealing previous reply in place: it simply stops mid-way.
        scope.launch {
            try {
                val result = client.chat(messages.toList(), songContext = songContext)
                isLoading = false
                result.fold(
                    onSuccess = { reply ->
                        messages += AiChatMessage.assistant(reply)
                        persistHistory()
                        if (open) {
                            personaState = AiAssistantPersonaState.Speaking
                            typingIndex = messages.lastIndex
                            typingChars = 0
                        } else {
                            personaState = AiAssistantPersonaState.Happy
                        }
                    },
                    onFailure = { failure ->
                        personaState = AiAssistantPersonaState.Error
                        errorText = friendlyError(failure)
                    },
                )
            } catch (e: CancellationException) {
                isLoading = false
                throw e
            }
        }
    }

    // Typewriter reveal: Avy "speaks" while his reply streams in.
    LaunchedEffect(typingIndex) {
        val index = typingIndex
        if (index < 0) return@LaunchedEffect
        if (index >= messages.size) {
            typingIndex = -1
            if (!isLoading) personaState = AiAssistantPersonaState.Idle
            return@LaunchedEffect
        }
        val total = messages[index].content.length
        val step = max(2, total / 140)
        while (typingChars < total) {
            typingChars = min(total, typingChars + step)
            delay(14)
        }
        typingIndex = -1
        personaState = AiAssistantPersonaState.Happy
    }

    // Separate effect so changing typingIndex = -1 above never cancels the reset to Idle.
    LaunchedEffect(personaState, typingIndex, isLoading) {
        if (personaState == AiAssistantPersonaState.Happy && typingIndex < 0 && !isLoading) {
            delay(1_500)
            if (personaState == AiAssistantPersonaState.Happy && typingIndex < 0 && !isLoading) {
                personaState = AiAssistantPersonaState.Idle
            }
        }
    }

    NavigationBackHandler(enabled = open) {
        open = false
        if (typingIndex < 0 && !isLoading) {
            personaState = AiAssistantPersonaState.Idle
        }
    }

    val animatedExtraBottom by
        animateDpAsState(
            targetValue = extraBottomOffset,
            animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f),
            label = "aiBubbleOffset",
        )

    Box(modifier = modifier.fillMaxSize()) {
        // --- Floating Obsidian Liquid Glass × Gold AI Orb -------------------------
        AnimatedVisibility(
            visible = bubbleVisible && !open,
            enter = fadeIn(tween(200, easing = IosEasingStandard)) + scaleIn(animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f), initialScale = 0.6f),
            exit = fadeOut(tween(120, easing = IosEasingExit)) + scaleOut(tween(160, easing = IosEasingExit), targetScale = 0.6f),
            modifier =
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp)
                    .padding(bottom = bottomInset + animatedExtraBottom),
        ) {
            AiAssistantBubble(
                personaState = personaState,
                hasUnread = messages.lastOrNull()?.isUser == true && !isLoading && errorText == null,
                onClick = {
                    openCount++
                    open = true
                    if (!isLoading && typingIndex < 0) {
                        personaState =
                            if (messages.lastOrNull()?.isUser == false) AiAssistantPersonaState.Happy else AiAssistantPersonaState.Idle
                    }
                },
            )
        }

        // --- Full-screen Obsidian Liquid Glass Chat Page --------------------------
        AnimatedVisibility(
            visible = open,
            enter =
                fadeIn(tween(200, easing = IosEasingStandard)) +
                    slideInVertically(tween(320, easing = IosEasingEnter), initialOffsetY = { it / 4 }) +
                    scaleIn(
                        animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f),
                        initialScale = 0.94f,
                        transformOrigin = TransformOrigin(1f, 1f),
                    ),
            exit =
                fadeOut(tween(120, easing = IosEasingExit)) +
                    slideOutVertically(tween(240, easing = IosEasingExit), targetOffsetY = { it / 4 }) +
                    scaleOut(tween(200, easing = IosEasingExit), targetScale = 0.95f, transformOrigin = TransformOrigin(1f, 1f)),
            modifier = Modifier.fillMaxSize(),
        ) {
            AiAssistantChatPage(
                messages = messages,
                personaState = personaState,
                songContext = songContext,
                isLoading = isLoading,
                errorText = errorText,
                typingIndex = typingIndex,
                typingChars = typingChars,
                openCount = openCount,
                currentSongId = currentSongId,
                isPlaybackPlaying = isPlaybackPlaying,
                resolvedSongsCache = resolvedSongsCache,
                failedSongKeys = failedSongKeys,
                loadingSongKeys = loadingSongKeys,
                onResolveSong = { candidate ->
                    val key = candidate.cacheKey
                    if (!resolvedSongsCache.containsKey(key) && failedSongKeys[key] != true && loadingSongKeys[key] != true) {
                        loadingSongKeys[key] = true
                        try {
                            val song = resolveRecommendedSong(candidate)
                            if (song != null) {
                                resolvedSongsCache[key] = song
                            } else {
                                failedSongKeys[key] = true
                            }
                        } catch (e: CancellationException) {
                            loadingSongKeys.remove(key)
                            throw e
                        } finally {
                            loadingSongKeys.remove(key)
                        }
                    }
                },
                onPlaySongList = { songs, startIndex ->
                    val target = songs.getOrNull(startIndex) ?: return@AiAssistantChatPage
                    if (target.id == currentSongId) {
                        playbackController?.togglePlayPause()
                    } else {
                        playbackController?.playQueue(songs, startIndex = startIndex, queueTitle = "Rekomendasi Avy")
                    }
                },
                onPlayFallbackQuery = { query ->
                    scope.launch {
                        val found =
                            runCatching {
                                GlobalYouTubeRepository.instance
                                    .searchFiltered(query, SearchFilter.SONG)
                                    .items
                                    .filterIsInstance<SongItem>()
                                    .firstOrNull()
                            }.getOrNull()
                        if (found != null) {
                            playbackController?.play(found)
                        }
                    }
                },
                onClose = {
                    open = false
                    if (!isLoading && typingIndex < 0) personaState = AiAssistantPersonaState.Idle
                },
                onSend = ::send,
                onRetry = {
                    val lastUser = messages.lastOrNull { it.isUser }?.content
                    if (lastUser != null) {
                        while (messages.isNotEmpty() && !messages.last().isUser) messages.removeAt(messages.lastIndex)
                        if (messages.isNotEmpty()) messages.removeAt(messages.lastIndex)
                        persistHistory()
                        send(lastUser)
                    }
                },
                onClear = {
                    messages.clear()
                    persistHistory()
                    errorText = null
                    typingIndex = -1
                    personaState = AiAssistantPersonaState.Idle
                },
            )
        }
    }
}

@Composable
private fun AiAssistantBubble(
    personaState: AiAssistantPersonaState,
    hasUnread: Boolean,
    onClick: () -> Unit,
) {
    val openDescription = stringResource(Res.string.ai_assistant_open)
    val navigating = LocalNavigationBusy.current
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(personaState) {
        if (personaState == AiAssistantPersonaState.Thinking || personaState == AiAssistantPersonaState.Speaking) {
            while (true) {
                pulse.animateTo(1.06f, tween(460))
                pulse.animateTo(1f, tween(460))
            }
        } else {
            pulse.snapTo(1f)
        }
    }
    val floatPx = with(LocalDensity.current) { 2.dp.toPx() }
    // No infinite transition while a page is sliding: the values below fall back to the same
    // frozen constants the UI substituted while navigating, without ticking a frame clock
    // on top of the page transition.
    val orbTransition = if (navigating) null else rememberInfiniteTransition(label = "aiOrbBubble")
    val floatYState =
        orbTransition?.animateFloat(
            initialValue = -floatPx,
            targetValue = floatPx,
            animationSpec = infiniteRepeatable(tween(2200, easing = IosEasingStandard), RepeatMode.Reverse),
            label = "aiOrbFloatY",
        )
    val ringDegState =
        orbTransition?.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(if (personaState == AiAssistantPersonaState.Thinking) 1800 else 6500, easing = LinearEasing), RepeatMode.Restart),
            label = "aiOrbRingDeg",
        )
    val haloState =
        orbTransition?.animateFloat(
            initialValue = 1f,
            targetValue = 1.28f,
            animationSpec = infiniteRepeatable(tween(1900, easing = IosEasingStandard), RepeatMode.Reverse),
            label = "aiOrbHalo",
        )
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by
        animateFloatAsState(
            targetValue = if (pressed) 0.9f else 1f,
            animationSpec = spring(dampingRatio = 0.9f, stiffness = 1400f),
            label = "aiOrbPress",
        )
    val floatY = floatYState?.value ?: 0f
    val ringDeg = ringDegState?.value ?: 25f
    val haloScale = haloState?.value ?: 1.08f

    Box(
        modifier = Modifier.size(54.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Soft ambient gold/sapphire halo glow behind the orb
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = haloScale
                        scaleY = haloScale
                        alpha = (0.42f - (haloScale - 1f) * 1.1f).coerceIn(0f, 0.42f)
                    }.background(
                        Brush.radialGradient(
                            0f to (if (personaState == AiAssistantPersonaState.Error) AiError else AiGold).copy(alpha = 0.65f),
                            0.65f to AiIce.copy(alpha = 0.22f),
                            1f to Color.Transparent,
                        ),
                        CircleShape,
                    ),
        )
        // Main circular Obsidian Liquid Glass AI Orb
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = pulse.value * pressScale
                        scaleY = pulse.value * pressScale
                        translationY = floatY
                    }.shadow(14.dp, CircleShape, ambientColor = AiGold.copy(alpha = 0.4f), spotColor = Color.Black)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            0f to Color(0xFF202638),
                            0.58f to Color(0xFF0E121B),
                            1f to Color(0xFF07090F),
                        ),
                    ).clickable(interactionSource = interactionSource, role = Role.Button, onClick = onClick)
                    .semantics { contentDescription = openDescription },
            contentAlignment = Alignment.Center,
        ) {
            // Rotating liquid-glass gold-to-ice sweep rim
            Canvas(modifier = Modifier.fillMaxSize()) {
                withTransform({ rotate(ringDeg) }) {
                    drawCircle(
                        brush =
                            Brush.sweepGradient(
                                0f to AiGold,
                                0.25f to Color.White.copy(alpha = 0.85f),
                                0.50f to AiIce.copy(alpha = 0.8f),
                                0.75f to AiGoldDeep.copy(alpha = 0.45f),
                                1f to AiGold,
                            ),
                        style = Stroke(width = 1.9.dp.toPx()),
                        radius = size.minDimension / 2f - 1.dp.toPx(),
                    )
                }
                // Subtle glass highlight arc at top-left
                drawCircle(
                    brush =
                        Brush.radialGradient(
                            0f to Color.White.copy(alpha = 0.22f),
                            0.6f to Color.Transparent,
                            center = Offset(size.width * 0.30f, size.height * 0.24f),
                            radius = size.width * 0.52f,
                        ),
                )
            }
            AiAssistantPersona(
                state = personaState,
                modifier = Modifier.size(44.dp),
            )
        }
        if (hasUnread) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 1.dp, end = 1.dp)
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(AiGoldBright)
                        .border(1.8.dp, AiObsidian, CircleShape),
            )
        }
    }
}

/**
 * Custom celestial Avyra AI sparkle emblem rendered crisply in [Canvas]:
 * a glowing 4-point star flanked by two micro-sparkles, morphing smoothly
 * for Idle, Thinking, Speaking (mini soundwave bars), Happy, and Error.
 */
@Composable
private fun AiOrbEmblem(
    state: AiAssistantPersonaState,
    modifier: Modifier = Modifier,
) {
    // Paused while a page slides (same gate as the bubble): a static emblem beats a Canvas
    // redraw loop running underneath a page transition.
    val navigating = LocalNavigationBusy.current
    val transition = if (navigating) null else rememberInfiniteTransition(label = "aiOrbEmblem")
    val phaseState =
        transition?.animateFloat(
            initialValue = 0f,
            targetValue = twoPiFloat(),
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
            label = "aiOrbEmblemPhase",
        )
    val phase = phaseState?.value ?: 0f
    val accent =
        when (state) {
            AiAssistantPersonaState.Error -> AiError
            AiAssistantPersonaState.Happy -> AiEmerald
            else -> AiGoldBright
        }
    val secondary =
        when (state) {
            AiAssistantPersonaState.Error -> AiError.copy(alpha = 0.7f)
            else -> AiIce
        }

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val unit = min(size.width, size.height)

        if (state == AiAssistantPersonaState.Speaking) {
            // Animated 5-bar gold equalizer wave while replying
            val barW = unit * 0.095f
            val gap = unit * 0.075f
            val totalW = 5 * barW + 4 * gap
            val startX = cx - totalW / 2f
            for (i in 0 until 5) {
                val amp = 0.24f + 0.56f * abs(sin(phase * 2.2f + i * 0.75f))
                val h = unit * amp
                val x = startX + i * (barW + gap)
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color.White, accent)),
                    topLeft = Offset(x, cy - h / 2f),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                )
            }
            return@Canvas
        }

        // Main celestial 4-point star
        val breathe =
            when (state) {
                AiAssistantPersonaState.Thinking -> 0.88f + 0.16f * abs(sin(phase * 1.8f))
                AiAssistantPersonaState.Happy -> 1.06f + 0.06f * sin(phase * 2f)
                else -> 0.96f + 0.05f * sin(phase)
            }
        val spin =
            when (state) {
                AiAssistantPersonaState.Thinking -> (phase / twoPiFloat()) * 180f
                else -> sin(phase * 0.5f) * 6f
            }
        val rOuter = unit * 0.40f * breathe
        val rInner = rOuter * 0.28f

        fun drawStar(
            center: Offset,
            outer: Float,
            inner: Float,
            brush: Brush,
        ) {
            val path =
                Path().apply {
                    moveTo(center.x, center.y - outer)
                    quadraticTo(center.x + inner * 0.65f, center.y - inner * 0.65f, center.x + outer, center.y)
                    quadraticTo(center.x + inner * 0.65f, center.y + inner * 0.65f, center.x, center.y + outer)
                    quadraticTo(center.x - inner * 0.65f, center.y + inner * 0.65f, center.x - outer, center.y)
                    quadraticTo(center.x - inner * 0.65f, center.y - inner * 0.65f, center.x, center.y - outer)
                    close()
                }
            drawPath(path, brush = brush)
        }

        withTransform({ rotate(spin, Offset(cx, cy)) }) {
            drawStar(
                center = Offset(cx, cy),
                outer = rOuter,
                inner = rInner,
                brush = Brush.linearGradient(listOf(Color.White, accent, AiGoldDeep)),
            )
        }
        // Top-right micro sparkle
        val twinkle = 0.55f + 0.45f * abs(sin(phase * 1.5f + 0.7f))
        drawStar(
            center = Offset(cx + unit * 0.29f, cy - unit * 0.27f),
            outer = unit * 0.13f * twinkle,
            inner = unit * 0.04f * twinkle,
            brush = Brush.linearGradient(listOf(Color.White, secondary)),
        )
        // Bottom-left tiny dot glint
        val glintAlpha = 0.45f + 0.55f * abs(cos(phase * 1.2f))
        drawCircle(
            color = secondary.copy(alpha = glintAlpha),
            radius = unit * 0.045f,
            center = Offset(cx - unit * 0.29f, cy + unit * 0.27f),
        )
    }
}

@Composable
private fun AiAssistantChatPage(
    messages: List<AiChatMessage>,
    personaState: AiAssistantPersonaState,
    songContext: String?,
    isLoading: Boolean,
    errorText: String?,
    typingIndex: Int,
    typingChars: Int,
    openCount: Int,
    currentSongId: String?,
    isPlaybackPlaying: Boolean,
    resolvedSongsCache: Map<String, SongItem>,
    failedSongKeys: Map<String, Boolean>,
    loadingSongKeys: Map<String, Boolean>,
    onResolveSong: suspend (AiSongCandidate) -> Unit,
    onPlaySongList: (List<SongItem>, Int) -> Unit,
    onPlayFallbackQuery: (String) -> Unit,
    onClose: () -> Unit,
    onSend: (String) -> Unit,
    onRetry: () -> Unit,
    onClear: () -> Unit,
) {
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }
    val isTyping = typingIndex >= 0
    val typingBucket = if (isTyping) typingChars / 12 else 0
    var waveSignal by remember { mutableIntStateOf(0) }
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(openCount) {
        if (openCount > 0) waveSignal++
    }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }
    LaunchedEffect(typingBucket, messages.size) {
        if (isTyping && messages.isNotEmpty()) listState.scrollToItem(messages.lastIndex)
    }
    LaunchedEffect(isLoading) {
        if (isLoading && messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    val quickPrompts =
        remember {
            listOf(
                "Putar lagu galau Indonesia",
                "Carikan lirik lagu ini",
                "Rekomendasi 5 lagu santai",
                "Buatkan playlist belajar",
                "Fakta menarik lagu ini",
            )
        }

    val statusText =
        when (personaState) {
            AiAssistantPersonaState.Idle, AiAssistantPersonaState.Happy -> stringResource(Res.string.ai_assistant_status_idle)
            AiAssistantPersonaState.Thinking -> stringResource(Res.string.ai_assistant_status_thinking)
            AiAssistantPersonaState.Speaking -> stringResource(Res.string.ai_assistant_status_speaking)
            AiAssistantPersonaState.Error -> stringResource(Res.string.ai_assistant_status_error)
        }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = AiObsidian,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Obsidian Liquid Glass ambient celestial glow backdrop
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush =
                        Brush.verticalGradient(
                            0f to Color(0xFF0E111A),
                            0.4f to AiObsidian,
                            1f to Color(0xFF05060A),
                        ),
                    size = size,
                )
                drawCircle(
                    brush =
                        Brush.radialGradient(
                            0f to AiGold.copy(alpha = 0.16f),
                            0.55f to AiGold.copy(alpha = 0.04f),
                            1f to Color.Transparent,
                            center = Offset(size.width * 0.50f, size.height * 0.14f),
                            radius = size.width * 0.85f,
                        ),
                    radius = size.width * 0.85f,
                    center = Offset(size.width * 0.50f, size.height * 0.14f),
                )
                drawCircle(
                    brush =
                        Brush.radialGradient(
                            0f to AiIce.copy(alpha = 0.12f),
                            1f to Color.Transparent,
                            center = Offset(size.width * 0.92f, size.height * 0.68f),
                            radius = size.width * 0.72f,
                        ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.92f, size.height * 0.68f),
                )
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // --- Floating Obsidian Glass Header Bar -----------------------------
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(AiGlass)
                                .border(1.dp, AiBorder, RoundedCornerShape(22.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AiGlassIconButton(
                            icon = IosTabIcons.ChevronLeft,
                            contentDescription = stringResource(Res.string.back),
                            onClick = onClose,
                        )
                        Box(
                            modifier =
                                Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(listOf(Color(0xFF202638), Color(0xFF0A0D14))),
                                    ).border(1.2.dp, AiGoldBorder, CircleShape)
                                    .clickable {
                                        waveSignal++
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }.semantics { contentDescription = "Avyra AI" },
                            contentAlignment = Alignment.Center,
                        ) {
                            AiAssistantPersona(
                                state = personaState,
                                waveSignal = waveSignal,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = stringResource(Res.string.ai_assistant_title),
                                    color = Color.White,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                )
                                Box(
                                    modifier =
                                        Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(AiGold.copy(alpha = 0.16f))
                                            .border(0.7.dp, AiGold.copy(alpha = 0.5f), RoundedCornerShape(50))
                                            .padding(horizontal = 6.dp, vertical = 1.dp),
                                ) {
                                    Text(
                                        text = "AI",
                                        color = AiGoldBright,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.8.sp,
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AiStatusDot(personaState = personaState)
                                Text(
                                    text = statusText,
                                    color = if (personaState == AiAssistantPersonaState.Error) AiError else Color.White.copy(alpha = 0.62f),
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (personaState == AiAssistantPersonaState.Speaking) {
                                    AiSpeakingBars()
                                }
                            }
                        }
                        if (messages.isNotEmpty()) {
                            AiGlassIconButton(
                                icon = IosTabIcons.Trash,
                                contentDescription = stringResource(Res.string.ai_assistant_clear),
                                onClick = onClear,
                            )
                        }
                    }

                    // Live "Sedang Diputar" context pill
                    if (!songContext.isNullOrBlank()) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(50))
                                    .background(AiGold.copy(alpha = 0.10f))
                                    .border(0.8.dp, AiGold.copy(alpha = 0.30f), RoundedCornerShape(50))
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Icon(
                                imageVector = IosTabIcons.Sparkles,
                                contentDescription = null,
                                tint = AiGoldBright,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "Sedang diputar: $songContext",
                                color = AiGoldBright.copy(alpha = 0.92f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // --- Messages or Celestial Hero Empty State --------------------------
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (messages.isEmpty()) {
                        AiAssistantHeroEmptyState(
                            personaState = personaState,
                            waveSignal = waveSignal,
                            prompts = quickPrompts.take(4),
                            enabled = !isLoading,
                            onAvatarTap = {
                                waveSignal++
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onPickPrompt = { onSend(it) },
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            itemsIndexed(messages, key = { index, message -> "$index-${message.role}-${message.content.hashCode()}" }) { index, message ->
                                AiAssistantBubbleMessage(
                                    message = message,
                                    personaState =
                                        if (index == messages.lastIndex) personaState else AiAssistantPersonaState.Idle,
                                    visibleChars = if (index == typingIndex) typingChars else null,
                                    isTyping = index == typingIndex,
                                    index = index,
                                    currentSongId = currentSongId,
                                    isPlaybackPlaying = isPlaybackPlaying,
                                    resolvedSongsCache = resolvedSongsCache,
                                    failedSongKeys = failedSongKeys,
                                    loadingSongKeys = loadingSongKeys,
                                    onResolveSong = onResolveSong,
                                    onPlaySongList = onPlaySongList,
                                    onPlayFallbackQuery = onPlayFallbackQuery,
                                )
                            }
                            if (isLoading) {
                                item(key = "thinking") {
                                    AiAssistantThinkingBubble()
                                }
                            }
                            if (errorText != null) {
                                item(key = "error") {
                                    AiAssistantErrorCard(
                                        text = errorText,
                                        onRetry = onRetry,
                                    )
                                }
                            }
                        }
                    }
                }

                // --- Floating Pill Glass Composer Dock -------------------------------
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        AiObsidian.copy(alpha = 0.88f),
                                        AiObsidian,
                                    ),
                                ),
                            ).navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (messages.isNotEmpty()) {
                        AiAssistantQuickPrompts(
                            prompts = quickPrompts,
                            enabled = !isLoading,
                            onPick = { prompt -> onSend(prompt) },
                        )
                    }
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(30.dp))
                                .background(AiGlass)
                                .border(1.dp, if (input.isNotBlank()) AiGoldBorder else AiBorder, RoundedCornerShape(30.dp))
                                .padding(start = 4.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedTextField(
                            value = input,
                            onValueChange = { input = it },
                            modifier = Modifier.weight(1f),
                            placeholder = {
                                Text(
                                    stringResource(Res.string.ai_assistant_hint),
                                    color = Color.White.copy(alpha = 0.42f),
                                    fontSize = 14.5.sp,
                                )
                            },
                            shape = RoundedCornerShape(26.dp),
                            maxLines = 4,
                            colors =
                                OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedBorderColor = Color.Transparent,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    cursorColor = AiGoldBright,
                                ),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White, fontSize = 14.5.sp),
                        )
                        val canSend = input.isNotBlank() && !isLoading
                        val sendDescription = stringResource(Res.string.ai_assistant_send)
                        val sendScale by
                            animateFloatAsState(
                                targetValue = if (canSend) 1f else 0.9f,
                                animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f),
                                label = "sendScale",
                            )
                        Box(
                            modifier =
                                Modifier
                                    .size(46.dp)
                                    .graphicsLayer {
                                        scaleX = sendScale
                                        scaleY = sendScale
                                    }.shadow(if (canSend) 10.dp else 0.dp, CircleShape, ambientColor = AiGold)
                                    .clip(CircleShape)
                                    .background(
                                        if (canSend) {
                                            Brush.linearGradient(listOf(AiGoldBright, AiGold, AiGoldDeep))
                                        } else {
                                            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.06f)))
                                        },
                                    ).clickable(role = Role.Button, enabled = canSend) {
                                        onSend(input)
                                        input = ""
                                    }.semantics { contentDescription = sendDescription },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                IosTabIcons.ChevronUp,
                                contentDescription = null,
                                modifier = Modifier.size(26.dp),
                                tint = if (canSend) Color(0xFF171208) else Color.White.copy(alpha = 0.35f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.07f))
                .border(0.8.dp, AiBorder, CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(19.dp),
            tint = Color.White.copy(alpha = 0.88f),
        )
    }
}

@Composable
private fun AiStatusDot(personaState: AiAssistantPersonaState) {
    val transition = rememberInfiniteTransition(label = "statusDot")
    val pulse by
        transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(750, easing = IosEasingStandard), RepeatMode.Reverse),
            label = "statusDotPulse",
        )
    val color =
        when (personaState) {
            AiAssistantPersonaState.Error -> AiError
            AiAssistantPersonaState.Thinking, AiAssistantPersonaState.Speaking -> AiGoldBright
            else -> AiEmerald
        }
    Box(
        modifier =
            Modifier
                .size(7.dp)
                .graphicsLayer { alpha = if (personaState == AiAssistantPersonaState.Idle) 0.9f else pulse }
                .clip(CircleShape)
                .background(color),
    )
}

@Composable
private fun AiSpeakingBars() {
    val transition = rememberInfiniteTransition(label = "speakingBars")
    val phase by
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(620), RepeatMode.Restart),
            label = "speakingBarsPhase",
        )
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(14.dp),
    ) {
        repeat(3) { i ->
            val bounce = abs(sin((phase + i * 0.33f) * twoPiFloat()))
            Box(
                modifier =
                    Modifier
                        .widthIn(max = 3.dp)
                        .size(width = 3.dp, height = 12.dp)
                        .graphicsLayer {
                            scaleY = 0.35f + 0.65f * bounce
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                        }.clip(RoundedCornerShape(50))
                        .background(AiGoldBright),
            )
        }
    }
}

private fun twoPiFloat(): Float = (PI * 2).toFloat()

@Composable
private fun AiAssistantHeroEmptyState(
    personaState: AiAssistantPersonaState,
    waveSignal: Int,
    prompts: List<String>,
    enabled: Boolean,
    onAvatarTap: () -> Unit,
    onPickPrompt: (String) -> Unit,
) {
    val ringTransition = rememberInfiniteTransition(label = "heroOrb")
    val ringDeg by
        ringTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(11_000, easing = LinearEasing), RepeatMode.Restart),
            label = "heroOrbDeg",
        )
    val glowPulse by
        ringTransition.animateFloat(
            initialValue = 0.95f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(tween(2_200, easing = IosEasingStandard), RepeatMode.Reverse),
            label = "heroGlowPulse",
        )
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Large Celestial Obsidian-Gold AI Orb Hero with interactive Avy robot
        Box(
            modifier =
                Modifier
                    .size(144.dp)
                    .clickable(onClick = onAvatarTap)
                    .semantics { contentDescription = "Avyra AI" },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                drawCircle(
                    brush =
                        Brush.radialGradient(
                            0f to AiGold.copy(alpha = 0.28f),
                            0.6f to AiIce.copy(alpha = 0.12f),
                            1f to Color.Transparent,
                        ),
                    radius = r * glowPulse,
                )
                withTransform({ rotate(ringDeg) }) {
                    drawArc(
                        color = AiGold.copy(alpha = 0.58f),
                        startAngle = 0f,
                        sweepAngle = 115f,
                        useCenter = false,
                        topLeft = Offset(size.width * 0.06f, size.height * 0.06f),
                        size = Size(size.width * 0.88f, size.height * 0.88f),
                        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                withTransform({ rotate(-ringDeg * 1.3f) }) {
                    drawArc(
                        color = AiIce.copy(alpha = 0.42f),
                        startAngle = 180f,
                        sweepAngle = 95f,
                        useCenter = false,
                        topLeft = Offset(size.width * 0.0f, size.height * 0.0f),
                        size = size,
                        style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
            Box(
                modifier =
                    Modifier
                        .size(104.dp)
                        .shadow(18.dp, CircleShape, ambientColor = AiGold.copy(alpha = 0.45f))
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                0f to Color(0xFF252C40),
                                0.62f to Color(0xFF0E121B),
                                1f to Color(0xFF06080D),
                            ),
                        ).border(1.4.dp, AiGoldBorder, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                AiAssistantPersona(
                    state = personaState,
                    waveSignal = waveSignal,
                    modifier = Modifier.size(84.dp),
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = stringResource(Res.string.ai_assistant_greeting),
            color = Color.White,
            fontSize = 23.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            letterSpacing = (-0.4).sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(Res.string.ai_assistant_greeting_body),
            color = Color.White.copy(alpha = 0.62f),
            fontSize = 13.5.sp,
            textAlign = TextAlign.Center,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(22.dp))
        // Clean 2-column Obsidian Glass quick suggestion cards
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            prompts.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { prompt ->
                        Row(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(AiGlass)
                                    .border(0.9.dp, AiBorder, RoundedCornerShape(16.dp))
                                    .clickable(enabled = enabled, role = Role.Button) { onPickPrompt(prompt) }
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(AiGold.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    IosTabIcons.Sparkles,
                                    contentDescription = null,
                                    tint = AiGoldBright,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                            Text(
                                text = prompt,
                                color = Color.White.copy(alpha = 0.90f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                lineHeight = 15.5.sp,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiAssistantBubbleMessage(
    message: AiChatMessage,
    personaState: AiAssistantPersonaState,
    visibleChars: Int?,
    isTyping: Boolean,
    index: Int,
    currentSongId: String?,
    isPlaybackPlaying: Boolean,
    resolvedSongsCache: Map<String, SongItem>,
    failedSongKeys: Map<String, Boolean>,
    loadingSongKeys: Map<String, Boolean>,
    onResolveSong: suspend (AiSongCandidate) -> Unit,
    onPlaySongList: (List<SongItem>, Int) -> Unit,
    onPlayFallbackQuery: (String) -> Unit,
) {
    val enter = remember(index, message.role) { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (index > 0) delay(min(index, 10) * 30L)
        enter.animateTo(1f, spring(dampingRatio = 0.9f, stiffness = 700f, visibilityThreshold = 0.001f))
    }
    val entryModifier =
        Modifier.graphicsLayer {
            alpha = enter.value.coerceIn(0f, 1f)
            translationY = (1f - enter.value) * 14.dp.toPx()
        }

    if (message.isUser) {
        Row(
            modifier = entryModifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            Box(
                modifier =
                    Modifier
                        .widthIn(max = 296.dp)
                        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp))
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF2B2314), Color(0xFF1A1712))),
                        ).border(
                            0.9.dp,
                            AiGoldBorder,
                            RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp),
                        ).padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(
                    text = message.content,
                    color = Color.White,
                    fontSize = 14.5.sp,
                    lineHeight = 20.sp,
                )
            }
        }
    } else {
        val formatted = remember(message.content) { formatAssistantMarkdown(message.content) }
        val displayed =
            if (visibleChars != null) {
                formatted.subSequence(0, visibleChars.coerceIn(0, formatted.length))
            } else {
                formatted
            }
        val candidates = remember(message.content) { extractRecommendedSongs(message.content) }
        LaunchedEffect(message.content, candidates) {
            if (candidates.isEmpty()) return@LaunchedEffect
            val gate = Semaphore(3)
            coroutineScope {
                candidates.map { candidate ->
                    async {
                        gate.withPermit { onResolveSong(candidate) }
                    }
                }.awaitAll()
            }
        }
        Row(
            modifier = entryModifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier =
                    Modifier
                        .padding(top = 4.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(Color(0xFF202638), Color(0xFF0A0D14))))
                        .border(1.dp, AiGoldBorder, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                AiAssistantPersona(
                    state = personaState,
                    modifier = Modifier.size(26.dp),
                )
            }
            Column(
                modifier = Modifier.widthIn(max = 316.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp))
                            .background(AiGlass)
                            .border(
                                0.9.dp,
                                AiBorder,
                                RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp),
                            ).padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    if (isTyping) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = displayed,
                                color = Color.White.copy(alpha = 0.94f),
                                fontSize = 14.5.sp,
                                lineHeight = 20.5.sp,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            AiTypingCursor()
                        }
                    } else {
                        Text(
                            text = displayed,
                            color = Color.White.copy(alpha = 0.94f),
                            fontSize = 14.5.sp,
                            lineHeight = 20.5.sp,
                        )
                    }
                }
                AnimatedVisibility(
                    visible = !isTyping && candidates.isNotEmpty(),
                    enter = fadeIn(tween(260)) + expandVertically(tween(260)),
                    exit = fadeOut(tween(140)) + shrinkVertically(tween(140)),
                ) {
                    AiRecommendedSongsCardList(
                        candidates = candidates,
                        resolvedSongsCache = resolvedSongsCache,
                        failedSongKeys = failedSongKeys,
                        loadingSongKeys = loadingSongKeys,
                        currentSongId = currentSongId,
                        isPlaybackPlaying = isPlaybackPlaying,
                        onPlaySongList = onPlaySongList,
                        onPlayFallbackQuery = onPlayFallbackQuery,
                    )
                }
            }
        }
    }
}

/**
 * Renders AI Markdown replies cleanly as styled Compose text so raw `*`, `**`,
 * `***`, `#`, and bullet markers never show up in chat bubbles (including old
 * saved history and mid-typewriter frames).
 */
private fun formatAssistantMarkdown(raw: String): AnnotatedString =
    buildAnnotatedString {
        val lines = raw.replace("\r\n", "\n").split("\n")
        lines.forEachIndexed { lineIndex, line ->
            if (lineIndex > 0) append('\n')
            var body = line
            var isHeading = false
            var hashCount = 0
            while (hashCount < body.length && body[hashCount] == '#') hashCount++
            if (hashCount in 1..6 && hashCount < body.length && body[hashCount] == ' ') {
                body = body.substring(hashCount + 1)
                isHeading = true
            }
            var indent = 0
            while (indent < body.length && body[indent] == ' ') indent++
            val trimmedStart = body.substring(indent)
            if (!isHeading && (trimmedStart.startsWith("* ") || trimmedStart.startsWith("- ") || trimmedStart.startsWith("+ "))) {
                append(" ".repeat(indent))
                withStyle(SpanStyle(color = AiGoldBright, fontWeight = FontWeight.Bold)) {
                    append("•  ")
                }
                body = trimmedStart.substring(2)
            }
            if (isHeading) {
                withStyle(SpanStyle(color = AiGoldBright, fontWeight = FontWeight.Bold)) {
                    appendInlineMarkdown(body, bold = true, italic = false)
                }
            } else {
                appendInlineMarkdown(body, bold = false, italic = false)
            }
        }
    }

private fun AnnotatedString.Builder.appendInlineMarkdown(
    text: String,
    bold: Boolean,
    italic: Boolean,
) {
    var i = 0
    val n = text.length
    while (i < n) {
        if (text.startsWith("***", i)) {
            val end = text.indexOf("***", i + 3)
            if (end > i + 3) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic, color = Color.White)) {
                    appendInlineMarkdown(text.substring(i + 3, end), bold = true, italic = true)
                }
                i = end + 3
                continue
            }
            i += 3
            continue
        }
        if (text.startsWith("**", i)) {
            val end = text.indexOf("**", i + 2)
            if (end > i + 2) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) {
                    appendInlineMarkdown(text.substring(i + 2, end), bold = true, italic = italic)
                }
                i = end + 2
                continue
            }
            i += 2
            continue
        }
        if (text.startsWith("__", i)) {
            val end = text.indexOf("__", i + 2)
            if (end > i + 2) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) {
                    appendInlineMarkdown(text.substring(i + 2, end), bold = true, italic = italic)
                }
                i = end + 2
                continue
            }
            i += 2
            continue
        }
        val ch = text[i]
        if (ch == '*') {
            val prevIsDigit = i > 0 && text[i - 1].isDigit()
            val nextIsDigit = i + 1 < n && text[i + 1].isDigit()
            if (prevIsDigit && nextIsDigit) {
                append('*')
                i++
                continue
            }
            val end = text.indexOf('*', i + 1)
            if (end > i + 1 && !text[i + 1].isWhitespace() && !text[end - 1].isWhitespace()) {
                val style =
                    SpanStyle(
                        fontWeight = if (bold) FontWeight.Bold else null,
                        fontStyle = FontStyle.Italic,
                        color = if (bold) Color.White else Color.White.copy(alpha = 0.90f),
                    )
                withStyle(style) {
                    appendInlineMarkdown(text.substring(i + 1, end), bold = bold, italic = true)
                }
                i = end + 1
                continue
            }
            i++
            continue
        }
        if (ch == '`') {
            val end = text.indexOf('`', i + 1)
            if (end > i + 1) {
                withStyle(
                    SpanStyle(
                        color = AiGoldBright,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
                    ),
                ) {
                    append(text.substring(i + 1, end))
                }
                i = end + 1
                continue
            }
            i++
            continue
        }
        append(ch)
        i++
    }
}

@Composable
private fun AiTypingCursor() {
    val transition = rememberInfiniteTransition(label = "typingCursor")
    val alpha by
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse),
            label = "typingCursorAlpha",
        )
    Box(
        modifier =
            Modifier
                .padding(start = 3.dp, bottom = 3.dp)
                .widthIn(max = 2.5.dp)
                .size(width = 2.5.dp, height = 16.dp)
                .graphicsLayer { this.alpha = alpha }
                .clip(RoundedCornerShape(50))
                .background(AiGoldBright),
    )
}

@Composable
private fun AiAssistantThinkingBubble() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Box(
            modifier =
                Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color(0xFF202638), Color(0xFF0A0D14))))
                    .border(1.dp, AiGoldBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            AiAssistantPersona(
                state = AiAssistantPersonaState.Thinking,
                modifier = Modifier.size(26.dp),
            )
        }
        Box(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp))
                    .background(AiGlass)
                    .border(
                        0.9.dp,
                        AiGold.copy(alpha = 0.28f),
                        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp),
                    ).padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            ThinkingDots()
        }
    }
}

@Composable
private fun ThinkingDots() {
    val transition = rememberInfiniteTransition(label = "thinkingDots")
    val phase by
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1050), RepeatMode.Restart),
            label = "thinkingDotsPhase",
        )
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { index ->
            val local = (phase * 3f - index).coerceIn(0f, 1f)
            val bounce = sin(local * PI).toFloat()
            val dotColor = if (index == 1) Color.White else if (index == 2) AiIce else AiGoldBright
            Box(
                Modifier
                    .size(7.5.dp)
                    .graphicsLayer {
                        translationY = -bounce * 4.dp.toPx()
                        val s = 0.8f + 0.4f * bounce
                        scaleX = s
                        scaleY = s
                        alpha = 0.42f + 0.58f * bounce
                    }.clip(CircleShape)
                    .background(dotColor),
            )
        }
    }
}

@Composable
private fun AiAssistantErrorCard(
    text: String,
    onRetry: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF2B1215).copy(alpha = 0.88f))
                .border(1.dp, AiError.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = text,
            color = Color.White.copy(alpha = 0.92f),
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
        )
        GlassButton(
            onClick = onRetry,
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)) {
            Text(stringResource(Res.string.ai_assistant_retry), fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun AiAssistantQuickPrompts(
    prompts: List<String>,
    enabled: Boolean,
    onPick: (String) -> Unit,
) {
    androidx.compose.foundation.lazy.LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(end = 4.dp),
    ) {
        itemsIndexed(prompts, key = { _, prompt -> prompt }) { chipIndex, prompt ->
            val enter = remember(prompt) { Animatable(0f) }
            LaunchedEffect(prompt) {
                delay(chipIndex * 50L)
                enter.animateTo(1f, spring(dampingRatio = 0.9f, stiffness = 700f, visibilityThreshold = 0.001f))
            }
            Box(
                modifier =
                    Modifier
                        .graphicsLayer {
                            alpha = enter.value.coerceIn(0f, 1f)
                            translationY = (1f - enter.value) * 8.dp.toPx()
                        }.clip(RoundedCornerShape(50))
                        .background(AiGlass)
                        .border(
                            0.9.dp,
                            if (enabled) AiGold.copy(alpha = 0.34f) else AiBorder,
                            RoundedCornerShape(50),
                        ).clickable(enabled = enabled, role = Role.Button) { onPick(prompt) }
                        .padding(horizontal = 13.dp, vertical = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        IosTabIcons.Sparkles,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = AiGoldBright,
                    )
                    Text(
                        text = prompt,
                        color = if (enabled) Color.White.copy(alpha = 0.90f) else Color.White.copy(alpha = 0.45f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Avy, the cool robot pal behind Avyra AI — drawn in [Canvas] so the floating
 * bubble, the header, the hero stage and the message avatars all share the same
 * living robot: pearl-white shell, dark glass face screen, glowing LED eyes and
 * mouth, pulsing antenna orb and a glowing chest core. Idle: soft bob, blinking
 * LED eyes wandering around, gentle smile, breathing cheek lights. Thinking:
 * eyes glance up and around, antenna spins up, small pulsing dot mouth, head
 * tilts. Speaking: LED equalizer mouth dancing to the typewriter rhythm.
 * Happy: arc eyes and a big LED grin. Error: dim orange droopy eyes, wavy flat
 * mouth, red antenna, small head droop. Tapping him (see [waveSignal]) raises
 * his right arm and waves.
 */
@Composable
fun AiAssistantPersona(
    state: AiAssistantPersonaState,
    modifier: Modifier = Modifier,
    waveSignal: Int = 0,
) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val errorColor = MaterialTheme.colorScheme.error

    var seconds by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (isActive) {
            val now = withFrameNanos { it }
            seconds = (now - start) / 1_000_000_000f
        }
    }

    val waveAnim = remember { Animatable(0f) }
    LaunchedEffect(waveSignal) {
        if (waveSignal > 0) {
            waveAnim.snapTo(0f)
            waveAnim.animateTo(1f, tween(190))
            delay(750)
            waveAnim.animateTo(0f, tween(340))
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val t = seconds
        val wave = waveAnim.value
        val twoPi = (PI * 2).toFloat()

        val shellLight = Color(0xFFFFFFFF)
        val shellMid = Color(0xFFE4EAF4)
        val shellDark = Color(0xFFAEBdd2)
        val metal = Color(0xFF8494AD)
        val jointDark = Color(0xFF2A3446)
        val screenTop = Color(0xFF1C2739)
        val screenBottom = Color(0xFF0A0F1A)
        val ledCyan = Color(0xFF6FE3FF)
        val ledPink = Color(0xFFFF9DB8)

        // Bobbing / breathing rhythm per state (periods in seconds).
        val bobPeriod =
            when (state) {
                AiAssistantPersonaState.Speaking -> 1.15f
                AiAssistantPersonaState.Thinking -> 2.8f
                AiAssistantPersonaState.Happy -> 0.95f
                AiAssistantPersonaState.Error -> 4.2f
                else -> 3.6f
            }
        val bobAmp =
            when (state) {
                AiAssistantPersonaState.Speaking -> 0.012f
                AiAssistantPersonaState.Happy -> 0.020f
                AiAssistantPersonaState.Thinking -> 0.006f
                AiAssistantPersonaState.Error -> 0.004f
                else -> 0.009f
            }
        val bob = sin(t * twoPi / bobPeriod) * h * bobAmp
        val droop =
            if (state == AiAssistantPersonaState.Error) {
                h * 0.012f
            } else {
                0f
            }
        val tilt =
            when (state) {
                AiAssistantPersonaState.Thinking -> sin(t * twoPi / 3.1f) * 2.6f
                AiAssistantPersonaState.Happy -> sin(t * twoPi / 1.2f) * 1.6f
                AiAssistantPersonaState.Speaking -> sin(t * twoPi / 1.7f) * 0.8f
                AiAssistantPersonaState.Error -> -2.2f
                else -> sin(t * twoPi / 5.2f) * 0.6f
            }

        // Brand glow behind the head while he works.
        if (state == AiAssistantPersonaState.Thinking || state == AiAssistantPersonaState.Speaking) {
            val glowPulse = 0.5f + 0.5f * sin(t * twoPi / 1.5f)
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors =
                            listOf(
                                tertiary.copy(alpha = 0.16f + 0.09f * glowPulse),
                                Color.Transparent,
                            ),
                        center = Offset(w * 0.5f, h * 0.44f),
                        radius = w * 0.60f,
                    ),
                radius = w * 0.60f,
                center = Offset(w * 0.5f, h * 0.44f),
            )
        }

        // Ground shadow.
        drawOval(
            color = Color.Black.copy(alpha = 0.15f),
            topLeft = Offset(w * 0.27f, h * 0.93f),
            size = Size(w * 0.46f, h * 0.055f),
        )

        withTransform({
            translate(left = w * 0.5f, top = h * 0.60f)
            rotate(degrees = tilt, pivot = Offset(0f, h * 0.16f))
            translate(left = -w * 0.5f, top = -h * 0.60f + bob + droop)
        }) {
            // ---- Waving right arm (behind the torso) -----------------------------------
            val shoulder = Offset(w * 0.755f, h * 0.74f)
            val restAngle = -16f
            val raisedAngle = -132f + sin(t * twoPi / 0.30f) * 14f
            val armAngle = restAngle + (raisedAngle - restAngle) * wave
            withTransform({
                translate(left = shoulder.x, top = shoulder.y)
                rotate(degrees = armAngle, pivot = Offset(0f, 0f))
            }) {
                // Upper arm
                drawLine(
                    color = metal,
                    start = Offset(0f, 0f),
                    end = Offset(0f, h * 0.13f),
                    strokeWidth = w * 0.068f,
                    cap = StrokeCap.Round,
                )
                drawCircle(color = shellMid, radius = w * 0.038f, center = Offset(0f, h * 0.13f))
                // Forearm
                drawLine(
                    color = shellMid,
                    start = Offset(0f, h * 0.13f),
                    end = Offset(0f, h * 0.24f),
                    strokeWidth = w * 0.054f,
                    cap = StrokeCap.Round,
                )
                // Spherical hand with three gripper fingers
                drawCircle(color = shellLight, radius = w * 0.044f, center = Offset(0f, h * 0.262f))
                drawCircle(
                    color = shellDark,
                    radius = w * 0.044f,
                    center = Offset(0f, h * 0.262f),
                    style = Stroke(width = w * 0.008f),
                )
                val fingerW = w * 0.013f
                drawLine(metal, Offset(0f, h * 0.262f), Offset(-w * 0.026f, h * 0.306f), strokeWidth = fingerW, cap = StrokeCap.Round)
                drawLine(metal, Offset(0f, h * 0.262f), Offset(0f, h * 0.316f), strokeWidth = fingerW, cap = StrokeCap.Round)
                drawLine(metal, Offset(0f, h * 0.262f), Offset(w * 0.026f, h * 0.306f), strokeWidth = fingerW, cap = StrokeCap.Round)
            }

            // ---- Left arm resting beside the torso --------------------------------------
            drawLine(
                color = metal,
                start = Offset(w * 0.245f, h * 0.76f),
                end = Offset(w * 0.205f, h * 0.94f),
                strokeWidth = w * 0.062f,
                cap = StrokeCap.Round,
            )
            drawCircle(color = shellLight, radius = w * 0.040f, center = Offset(w * 0.20f, h * 0.96f))
            drawCircle(
                color = shellDark,
                radius = w * 0.040f,
                center = Offset(w * 0.20f, h * 0.96f),
                style = Stroke(width = w * 0.007f),
            )

            // ---- Neck -------------------------------------------------------------------
            drawRoundRect(
                color = jointDark,
                topLeft = Offset(w * 0.455f, h * 0.60f),
                size = Size(w * 0.09f, h * 0.12f),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
            )
            drawLine(
                color = Color.White.copy(alpha = 0.18f),
                start = Offset(w * 0.465f, h * 0.66f),
                end = Offset(w * 0.535f, h * 0.66f),
                strokeWidth = w * 0.010f,
                cap = StrokeCap.Round,
            )

            // ---- Torso shell --------------------------------------------------------------
            drawRoundRect(
                brush =
                    Brush.linearGradient(
                        colors = listOf(shellLight, shellMid, shellDark),
                        start = Offset(0f, h * 0.66f),
                        end = Offset(0f, h * 1.02f),
                    ),
                topLeft = Offset(w * 0.23f, h * 0.66f),
                size = Size(w * 0.54f, h * 0.38f),
                cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
            )
            drawRoundRect(
                color = shellDark.copy(alpha = 0.55f),
                topLeft = Offset(w * 0.23f, h * 0.66f),
                size = Size(w * 0.54f, h * 0.38f),
                cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
                style = Stroke(width = w * 0.010f),
            )
            // Soft shadow where the head sits over the torso.
            drawOval(
                color = Color.Black.copy(alpha = 0.10f),
                topLeft = Offset(w * 0.36f, h * 0.655f),
                size = Size(w * 0.28f, h * 0.035f),
            )

            // ---- Chest screen with glowing core ----------------------------------------------
            drawRoundRect(
                brush =
                    Brush.linearGradient(
                        colors = listOf(screenTop, screenBottom),
                        start = Offset(0f, h * 0.74f),
                        end = Offset(0f, h * 0.95f),
                    ),
                topLeft = Offset(w * 0.365f, h * 0.74f),
                size = Size(w * 0.27f, h * 0.205f),
                cornerRadius = CornerRadius(w * 0.07f, w * 0.07f),
            )
            val corePulse = 1f + 0.14f * sin(t * twoPi / 1.6f)
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors = listOf(primary.copy(alpha = 0.45f), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.815f),
                        radius = w * 0.085f * corePulse,
                    ),
                radius = w * 0.085f * corePulse,
                center = Offset(w * 0.5f, h * 0.815f),
            )
            drawCircle(
                brush = Brush.linearGradient(listOf(primary, tertiary)),
                radius = w * 0.045f * corePulse,
                center = Offset(w * 0.5f, h * 0.815f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = w * 0.016f * corePulse,
                center = Offset(w * 0.5f - w * 0.012f, h * 0.815f - h * 0.012f),
            )
            // Tiny LED level row under the core.
            for (i in -1..1) {
                val level = 0.5f + 0.5f * sin(t * twoPi / 0.9f + i * 1.4f)
                drawCircle(
                    color = ledCyan.copy(alpha = 0.35f + 0.6f * level),
                    radius = w * 0.011f,
                    center = Offset(w * 0.5f + i * w * 0.055f, h * 0.905f),
                )
            }

            // ---- Shoulder balls (over the arm roots) --------------------------------------------
            listOf(w * 0.245f, w * 0.755f).forEach { sx ->
                drawCircle(color = shellMid, radius = w * 0.055f, center = Offset(sx, h * 0.735f))
                drawCircle(
                    color = shellDark.copy(alpha = 0.7f),
                    radius = w * 0.055f,
                    center = Offset(sx, h * 0.735f),
                    style = Stroke(width = w * 0.009f),
                )
                drawCircle(color = primary.copy(alpha = 0.85f), radius = w * 0.014f, center = Offset(sx, h * 0.735f))
            }

            // ---- Ear pods --------------------------------------------------------------------------
            fun earPod(left: Float) {
                drawRoundRect(
                    brush =
                        Brush.linearGradient(
                            colors = listOf(shellLight, shellDark),
                            start = Offset(0f, h * 0.33f),
                            end = Offset(0f, h * 0.51f),
                        ),
                    topLeft = Offset(left, h * 0.335f),
                    size = Size(w * 0.075f, h * 0.17f),
                    cornerRadius = CornerRadius(w * 0.035f, w * 0.035f),
                )
                drawOval(
                    color = jointDark,
                    topLeft = Offset(left + w * 0.016f, h * 0.385f),
                    size = Size(w * 0.043f, h * 0.07f),
                )
                drawOval(
                    color = primary.copy(alpha = 0.9f),
                    topLeft = Offset(left + w * 0.024f, h * 0.405f),
                    size = Size(w * 0.027f, h * 0.03f),
                    style = Stroke(width = w * 0.009f),
                )
            }
            earPod(w * 0.175f)
            earPod(w * 0.75f)

            // ---- Head shell ---------------------------------------------------------------------------
            drawRoundRect(
                brush =
                    Brush.linearGradient(
                        colors = listOf(shellLight, shellMid, shellDark),
                        start = Offset(w * 0.25f, h * 0.15f),
                        end = Offset(w * 0.75f, h * 0.65f),
                    ),
                topLeft = Offset(w * 0.25f, h * 0.15f),
                size = Size(w * 0.50f, h * 0.50f),
                cornerRadius = CornerRadius(w * 0.17f, w * 0.17f),
            )
            drawRoundRect(
                color = shellDark.copy(alpha = 0.45f),
                topLeft = Offset(w * 0.25f, h * 0.15f),
                size = Size(w * 0.50f, h * 0.50f),
                cornerRadius = CornerRadius(w * 0.17f, w * 0.17f),
                style = Stroke(width = w * 0.009f),
            )
            // Pearlescent sheen streak on the shell.
            drawOval(
                color = Color.White.copy(alpha = 0.35f),
                topLeft = Offset(w * 0.315f, h * 0.175f),
                size = Size(w * 0.15f, h * 0.040f),
            )

            // ---- Antenna with glowing orb ----------------------------------------------------------------
            val orbPulse =
                when (state) {
                    AiAssistantPersonaState.Thinking -> 0.5f + 0.5f * sin(t * twoPi / 0.8f)
                    AiAssistantPersonaState.Speaking -> 0.5f + 0.5f * sin(t * twoPi / 0.55f)
                    AiAssistantPersonaState.Happy -> 0.5f + 0.5f * sin(t * twoPi / 0.9f)
                    else -> 0.5f + 0.5f * sin(t * twoPi / 2.2f)
                }
            val orbColor: Color =
                if (state == AiAssistantPersonaState.Error) errorColor else primary
            val orbColor2: Color =
                if (state == AiAssistantPersonaState.Error) errorColor.copy(alpha = 0.55f) else tertiary
            drawLine(
                color = metal,
                start = Offset(w * 0.5f, h * 0.155f),
                end = Offset(w * 0.5f, h * 0.082f),
                strokeWidth = w * 0.020f,
                cap = StrokeCap.Round,
            )
            drawRoundRect(
                color = metal,
                topLeft = Offset(w * 0.462f, h * 0.138f),
                size = Size(w * 0.076f, h * 0.034f),
                cornerRadius = CornerRadius(w * 0.016f, w * 0.016f),
            )
            val orbR = w * (0.036f + 0.010f * orbPulse)
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors = listOf(orbColor.copy(alpha = 0.40f), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.056f),
                        radius = orbR * 2.1f,
                    ),
                radius = orbR * 2.1f,
                center = Offset(w * 0.5f, h * 0.056f),
            )
            drawCircle(
                brush = Brush.linearGradient(listOf(orbColor2, orbColor)),
                radius = orbR,
                center = Offset(w * 0.5f, h * 0.056f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.9f),
                radius = orbR * 0.38f,
                center = Offset(w * 0.5f - orbR * 0.35f, h * 0.056f - orbR * 0.35f),
            )

            // ---- Face screen ------------------------------------------------------------------------------
            val screenPath =
                Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = w * 0.315f,
                            top = h * 0.235f,
                            right = w * (0.315f + 0.37f),
                            bottom = h * (0.235f + 0.335f),
                            cornerRadius = CornerRadius(w * 0.115f, w * 0.115f),
                        ),
                    )
                }
            drawPath(
                screenPath,
                brush =
                    Brush.linearGradient(
                        colors = listOf(screenTop, screenBottom),
                        start = Offset(0f, h * 0.235f),
                        end = Offset(0f, h * 0.57f),
                    ),
            )
            // Diagonal glass reflection inside the screen.
            val glassBands =
                Path().apply {
                    moveTo(w * 0.345f, h * 0.235f)
                    lineTo(w * 0.450f, h * 0.235f)
                    lineTo(w * 0.395f, h * 0.570f)
                    lineTo(w * 0.325f, h * 0.570f)
                    close()
                }
            clipPath(screenPath) {
                drawPath(glassBands, color = Color.White.copy(alpha = 0.055f))
            }

            // ---- LED face ----------------------------------------------------------------------
            val eyeY =
                when (state) {
                    AiAssistantPersonaState.Thinking -> h * 0.382f
                    AiAssistantPersonaState.Error -> h * 0.412f
                    else -> h * 0.395f
                }
            val eyeDx = w * 0.085f
            val faceCx = w * 0.5f
            val mouthY = h * 0.498f

            val lookX =
                when (state) {
                    AiAssistantPersonaState.Thinking -> sin(t * twoPi / 1.9f) * w * 0.016f
                    AiAssistantPersonaState.Speaking -> sin(t * twoPi / 4.2f) * w * 0.009f
                    else -> sin(t * twoPi / 5.5f) * w * 0.011f
                }
            val lookY =
                when (state) {
                    AiAssistantPersonaState.Thinking -> -h * 0.014f
                    AiAssistantPersonaState.Error -> h * 0.006f
                    AiAssistantPersonaState.Speaking -> h * 0.003f
                    else -> sin(t * twoPi / 3.7f) * h * 0.004f
                }
            val blinkPhase = t % 3.8f
            val blinking =
                blinkPhase > 3.62f &&
                    state != AiAssistantPersonaState.Happy &&
                    state != AiAssistantPersonaState.Thinking

            fun ledEye(cx: Float) {
                when (state) {
                    AiAssistantPersonaState.Happy -> {
                        drawArc(
                            color = ledCyan,
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = Offset(cx - w * 0.042f, eyeY - h * 0.030f),
                            size = Size(w * 0.084f, h * 0.060f),
                            style = Stroke(width = w * 0.016f, cap = StrokeCap.Round),
                        )
                    }
                    AiAssistantPersonaState.Error -> {
                        // Droopy worried LED eyes slanting down toward the middle.
                        val dir = if (cx < faceCx) 1f else -1f
                        drawLine(
                            color = errorColor.copy(alpha = 0.95f),
                            start = Offset(cx - dir * w * 0.034f, eyeY - h * 0.018f),
                            end = Offset(cx + dir * w * 0.030f, eyeY + h * 0.014f),
                            strokeWidth = w * 0.015f,
                            cap = StrokeCap.Round,
                        )
                    }
                    else -> {
                        val eh = h * 0.064f * if (blinking) 0.12f else 1f
                        val ex = cx + lookX
                        val ey = eyeY + lookY
                        // Soft glow halo behind each pill eye.
                        drawRoundRect(
                            color = ledCyan.copy(alpha = 0.20f),
                            topLeft = Offset(ex - w * 0.034f, ey - eh * 0.85f),
                            size = Size(w * 0.068f, eh * 1.7f),
                            cornerRadius = CornerRadius(w * 0.034f, w * 0.034f),
                        )
                        drawRoundRect(
                            color = ledCyan,
                            topLeft = Offset(ex - w * 0.021f, ey - eh / 2f),
                            size = Size(w * 0.042f, eh),
                            cornerRadius = CornerRadius(w * 0.021f, w * 0.021f),
                        )
                    }
                }
            }
            ledEye(faceCx - eyeDx)
            ledEye(faceCx + eyeDx)

            // LED cheek lights.
            val cheekAlpha =
                when (state) {
                    AiAssistantPersonaState.Happy -> 0.85f
                    AiAssistantPersonaState.Idle -> 0.50f
                    AiAssistantPersonaState.Speaking -> 0.45f
                    AiAssistantPersonaState.Thinking -> 0.25f
                    AiAssistantPersonaState.Error -> 0f
                }
            if (cheekAlpha > 0f) {
                val breathe = 0.85f + 0.15f * sin(t * twoPi / 2.4f)
                drawCircle(
                    color = ledPink.copy(alpha = cheekAlpha * breathe),
                    radius = w * 0.016f,
                    center = Offset(faceCx - w * 0.128f, h * 0.488f),
                )
                drawCircle(
                    color = ledPink.copy(alpha = cheekAlpha * breathe),
                    radius = w * 0.016f,
                    center = Offset(faceCx + w * 0.128f, h * 0.488f),
                )
            }

            // LED mouth by state.
            when (state) {
                AiAssistantPersonaState.Idle -> {
                    drawArc(
                        color = ledCyan,
                        startAngle = 20f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset(faceCx - w * 0.050f, mouthY - h * 0.042f),
                        size = Size(w * 0.10f, h * 0.065f),
                        style = Stroke(width = w * 0.013f, cap = StrokeCap.Round),
                    )
                }
                AiAssistantPersonaState.Happy -> {
                    val grin =
                        Path().apply {
                            moveTo(faceCx - w * 0.055f, mouthY - h * 0.010f)
                            quadraticBezierTo(faceCx, mouthY + h * 0.092f, faceCx + w * 0.055f, mouthY - h * 0.010f)
                            close()
                        }
                    drawPath(grin, color = ledCyan.copy(alpha = 0.28f))
                    val inner =
                        Path().apply {
                            moveTo(faceCx - w * 0.048f, mouthY - h * 0.008f)
                            quadraticBezierTo(faceCx, mouthY + h * 0.078f, faceCx + w * 0.048f, mouthY - h * 0.008f)
                            close()
                        }
                    drawPath(inner, color = ledCyan)
                }
                AiAssistantPersonaState.Thinking -> {
                    val pulse = 1f + 0.28f * sin(t * twoPi / 0.85f)
                    drawCircle(
                        color = ledCyan,
                        radius = w * 0.014f * pulse,
                        center = Offset(faceCx + w * 0.012f, mouthY),
                    )
                }
                AiAssistantPersonaState.Speaking -> {
                    // LED equalizer mouth dancing to the reply rhythm.
                    for (i in -1..1) {
                        val phase = t * twoPi / 0.42f + i * 1.15f
                        val barH = h * (0.020f + 0.038f * abs(sin(phase)))
                        drawRoundRect(
                            color = ledCyan,
                            topLeft = Offset(faceCx + i * w * 0.045f - w * 0.009f, mouthY - barH / 2f),
                            size = Size(w * 0.018f, barH),
                            cornerRadius = CornerRadius(w * 0.009f, w * 0.009f),
                        )
                    }
                }
                AiAssistantPersonaState.Error -> {
                    val wavy =
                        Path().apply {
                            moveTo(faceCx - w * 0.048f, mouthY + h * 0.010f)
                            quadraticBezierTo(faceCx - w * 0.016f, mouthY - h * 0.005f, faceCx, mouthY + h * 0.006f)
                            quadraticBezierTo(faceCx + w * 0.018f, mouthY - h * 0.003f, faceCx + w * 0.048f, mouthY + h * 0.012f)
                        }
                    drawPath(
                        wavy,
                        color = ledCyan.copy(alpha = 0.55f),
                        style = Stroke(width = w * 0.011f, cap = StrokeCap.Round),
                    )
                }
            }

            // Chin vent slits on the shell under the screen.
            for (i in -1..1) {
                drawLine(
                    color = metal.copy(alpha = 0.55f),
                    start = Offset(faceCx + i * w * 0.032f, h * 0.598f),
                    end = Offset(faceCx + i * w * 0.032f, h * 0.622f),
                    strokeWidth = w * 0.008f,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

/** Direct actions the assistant performs itself instead of just chatting about them. */
private enum class AssistantAction {
    PLAY,
    LYRICS,
}

/**
 * Recognises short commands like "putar lagu X", "play X", "carikan lirik X" or
 * "lirik X". Returns the action plus the cleaned search query, or null for a
 * normal chat message. Lyrics for the currently playing song ("lirik lagu ini")
 * resolve to the live track's title and artist.
 */
private fun parseAssistantAction(
    text: String,
): Pair<AssistantAction, String>? {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return null
    val lower = trimmed.lowercase()
    val playPrefixes =
        listOf("putar", "play", "putarkan", "mainkan", "dengarkan", "setel", "putar lagu", "play song")
    val lyricsPrefixes =
        listOf("lirik", "carikan lirik", "cari lirik", "tampilkan lirik", "lagu ini liriknya", "lyrics", "find lyrics", "show lyrics")
    for (prefix in lyricsPrefixes) {
        if (lower == prefix || lower.startsWith("$prefix ")) {
            val query = trimmed.substring(prefix.length).trim().trimStart(':', '-', '—')
            return AssistantAction.LYRICS to query
        }
    }
    for (prefix in playPrefixes) {
        if (lower == prefix || lower.startsWith("$prefix ")) {
            var query = trimmed.substring(prefix.length).trim().trimStart(':', '-', '—')
            query = query.removePrefix("lagu ").trim()
            query = query.removePrefix("lagu ").trim()
            return AssistantAction.PLAY to query
        }
    }
    return null
}

/** Executes a [AssistantAction]: searches YouTube, then plays the top song or fetches its lyrics. */
private suspend fun runAssistantAction(
    action: AssistantAction,
    query: String,
    songContext: String?,
    playbackController: PlaybackController?,
    lyricsRepository: LyricsRepository?,
    playingText: String,
    notFoundText: String,
    lyricsNotFoundText: String,
    lyricsHeaderText: String,
    lyricsMoreText: String,
    offline: Boolean = false,
    database: MusicDatabase? = null,
): String {
    // "lirik lagu ini" (or an empty lyrics query) refers to what is playing right
    // now; any other query is searched on YouTube as-is.
    val refersToCurrentSong =
        action == AssistantAction.LYRICS &&
            (query.isEmpty() || query.contains("lagu ini", ignoreCase = true))
    val searchQuery =
        if (refersToCurrentSong) {
            songContext?.trim().orEmpty()
        } else {
            query
        }
    if (searchQuery.isBlank()) {
        return notFoundText.format(searchQuery)
    }
    val song: SongItem? =
        if (offline) {
            // Offline: only songs whose audio is stored on this device can be used.
            findDownloadedSong(database, searchQuery)
        } else {
            val page =
                runCatching {
                    GlobalYouTubeRepository.instance.searchFiltered(searchQuery, SearchFilter.SONG)
                }.getOrNull()
            // Online: prefer YouTube results; if the search finds nothing, fall back to the downloaded copy.
            page?.items?.filterIsInstance<SongItem>()?.firstOrNull()
                ?: findDownloadedSong(database, searchQuery)
        }
    if (song == null) {
        if (offline) {
            // TEMPORARY DEBUG: shows how many downloaded songs the lookup can read. Remove after the bug is found.
            val readCount = database?.dao()?.storedDownloadSongs()?.size ?: -1
            return AiOfflineNotFoundText.format(searchQuery) + " [debug: $readCount lagu unduhan terbaca]"
        }
        return notFoundText.format(searchQuery)
    }
    val title = song.title
    val artist = song.artists?.joinToString(", ") { it.name }.orEmpty()
    return when (action) {
        AssistantAction.PLAY -> {
            playbackController?.play(song)
            playingText.format(title, artist)
        }
        AssistantAction.LYRICS -> {
            val repo = lyricsRepository
            val result =
                if (repo != null) {
                    runCatching {
                        repo.getLyrics(
                            videoId = song.id,
                            title = title,
                            artist = artist,
                            duration = song.duration,
                        )
                    }.getOrNull()
                } else {
                    null
                }
            val lyricsText =
                result?.let {
                    runCatching { LyricsUtils.toPlainText(LyricsUtils.parseLyrics(it.lyrics)) }.getOrDefault(it.lyrics)
                }
            if (lyricsText.isNullOrBlank()) {
                lyricsNotFoundText.format("$title — $artist")
            } else {
                val lines = lyricsText.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
                val shown = lines.take(14).joinToString("\n")
                buildString {
                    append(lyricsHeaderText.format(title, artist))
                    append("\n\n")
                    append(shown)
                    if (lines.size > 14) {
                        append("\n\n")
                        append(lyricsMoreText)
                    }
                }
            }
        }
    }
}


/**
 * Looks up a song whose audio is actually stored on the device. Reads the download cache
 * rather than the isDownloaded flag, so a stale flag cannot hide a song that is really there.
 */
private suspend fun findDownloadedSong(
    database: MusicDatabase?,
    query: String,
): SongItem? =
    database
        ?.dao()
        ?.storedDownloadSongs()
        ?.firstOrNull { it.matchesOfflineQuery(query) }
        ?.toSongItem()

/** Lowercase, punctuation removed, single spaces: so "Don't Call" matches "Don't, Call". */
private fun String.searchKey(): String =
    buildString {
        for (ch in lowercase()) {
            if (ch.isLetterOrDigit()) append(ch) else if (isNotEmpty() && last() != ' ') append(' ')
        }
    }.trim()

/** Offline search over downloaded songs: title (custom or original) or any artist name. */
private fun Song.matchesOfflineQuery(query: String): Boolean {
    val q = query.searchKey()
    if (q.isEmpty()) return false
    return song.title.searchKey().contains(q) ||
        (song.customTitle?.searchKey()?.contains(q) == true) ||
        orderedArtists.any { it.name.searchKey().contains(q) }
}

// Offline texts: kept inline because they are only shown when there is no connection.
private const val AiOfflineChatReply =
    "Kamu sedang offline, jadi aku belum bisa ngobrol bebas. Yang bisa sekarang: \"putar [judul]\" dan \"lirik [judul]\" untuk lagu yang sudah diunduh ke HP."
private const val AiOfflineNotFoundText =
    "Lagu \"%s\" belum diunduh ke HP. Saat offline, hanya lagu unduhan yang bisa diputar."

/** A song recommendation extracted from Avy's reply before live YouTube Music resolution. */
private data class AiSongCandidate(
    val artist: String,
    val title: String,
) {
    val searchQuery: String get() = "$artist $title".trim()
    val cacheKey: String get() = "${artist.lowercase().trim()}|${title.lowercase().trim()}"
}

private val AiBulletPrefixRegex = Regex("""^\s*(?:[•*\-–+]|\d{1,2}[.)])\s+""")
private val AiMarkdownNoiseRegex = Regex("""[*_`~]+""")
private val AiQuotedByRegex = Regex("""^["“'«]([^"”'»]{2,64})["”'»]\s+(?:oleh|by|dari|-)\s+([^(:—–-]{2,52})""", RegexOption.IGNORE_CASE)
private val AiSeparatorRegex = Regex("""\s+(?:—|–|-)\s+""")
private val AiCommentaryTailRegex = Regex("""\s+(?:karena|cocok|because|perfect|lagu\s+ini|ini\s+cocok)\b.*$""", RegexOption.IGNORE_CASE)
private val AiTrailingParenRegex = Regex("""\s*\([^)]{6,}\).*$""")

private fun cleanSongFragment(raw: String): String =
    raw
        .replace(AiMarkdownNoiseRegex, "")
        .replace(Regex("""^["“'«\s]+|["”'»\s]+$"""), "")
        .replace(Regex("""\s+"""), " ")
        .trim()

/**
 * Extracts up to 8 playable `Artist - Title` song recommendations from an AI chat reply.
 * Skips lyric-fetch responses, questions, URLs, and generic prose bullets.
 */
private fun extractRecommendedSongs(raw: String): List<AiSongCandidate> {
    if (raw.isBlank()) return emptyList()
    val normalized = raw.replace("\r\n", "\n")
    // Skip lyrics replies so lyric lines with dashes don't become fake song cards.
    val firstLine = normalized.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
    if (firstLine.startsWith("🎵") || firstLine.startsWith("♪") || firstLine.lowercase().startsWith("lirik ") || firstLine.lowercase().startsWith("lyrics ")) {
        return emptyList()
    }
    val results = mutableListOf<AiSongCandidate>()
    val seen = mutableSetOf<String>()
    for (rawLine in normalized.lineSequence()) {
        if (results.size >= 8) break
        val trimmed = rawLine.trim()
        if (trimmed.length < 7 || trimmed.contains("http://") || trimmed.contains("https://")) continue
        val isListItem = AiBulletPrefixRegex.containsMatchIn(rawLine)
        if (!isListItem) continue
        var body = AiBulletPrefixRegex.replaceFirst(rawLine, "").trim()
        body = body.replace(AiMarkdownNoiseRegex, "").trim()
        if (body.isEmpty() || body.startsWith("#")) continue

        // Handle: "Hati-Hati di Jalan" oleh Tulus
        val quoted = AiQuotedByRegex.find(body)
        if (quoted != null) {
            val title = cleanSongFragment(quoted.groupValues[1])
            val artist = cleanSongFragment(quoted.groupValues[2].substringBefore(":").substringBefore("—").substringBefore("–"))
            if (artist.length in 2..50 && title.length in 2..64 && !title.endsWith("?")) {
                val cand = AiSongCandidate(artist = artist, title = title)
                if (seen.add(cand.cacheKey)) results += cand
                continue
            }
        }

        // Standard format: Artist - Title (: reason / — reason / (reason))
        val parts = body.split(AiSeparatorRegex, limit = 3)
        if (parts.size < 2) continue
        val artist = cleanSongFragment(parts[0])
        var titlePart = parts[1].substringBefore(":").substringBefore("·").substringBefore("|").trim()
        titlePart = titlePart.replace(AiTrailingParenRegex, "")
        titlePart = titlePart.replace(AiCommentaryTailRegex, "")
        titlePart = cleanSongFragment(titlePart).trimEnd('.', ',', ';')

        // Filter out non-song prose bullets (e.g., "Catatan - pastikan koneksi aktif")
        if (artist.length !in 2..48 || titlePart.length !in 2..64) continue
        if (artist.split(" ").size > 6 || titlePart.split(" ").size > 9) continue
        if (artist.endsWith("?") || titlePart.endsWith("?")) continue
        val lowerArtist = artist.lowercase()
        val bannedStarts = listOf("catatan", "tips", "note", "info", "langkah", "contoh", "cara", "saran", "playlist", "genre", "mood", "durasi", "rekomendasi")
        if (bannedStarts.any { lowerArtist == it || lowerArtist.startsWith("$it ") }) continue

        val cand = AiSongCandidate(artist = artist, title = titlePart)
        if (seen.add(cand.cacheKey)) results += cand
    }
    return results
}

private suspend fun resolveRecommendedSong(candidate: AiSongCandidate): SongItem? {
    val items =
        runCatching {
            GlobalYouTubeRepository.instance
                .searchFiltered(candidate.searchQuery, SearchFilter.SONG)
                .items
                .filterIsInstance<SongItem>()
        }.getOrDefault(emptyList())
    if (items.isEmpty()) return null
    val targetTitle = candidate.title.lowercase()
    return items.firstOrNull { it.title.lowercase().contains(targetTitle) || targetTitle.contains(it.title.lowercase()) }
        ?: items.first()
}

private fun formatSongDuration(seconds: Long?): String? {
    if (seconds == null || seconds <= 0L) return null
    val mins = seconds / 60L
    val secs = seconds % 60L
    return "$mins:${secs.toString().padStart(2, '0')}"
}

@Composable
private fun AiRecommendedSongsCardList(
    candidates: List<AiSongCandidate>,
    resolvedSongsCache: Map<String, SongItem>,
    failedSongKeys: Map<String, Boolean>,
    loadingSongKeys: Map<String, Boolean>,
    currentSongId: String?,
    isPlaybackPlaying: Boolean,
    onPlaySongList: (List<SongItem>, Int) -> Unit,
    onPlayFallbackQuery: (String) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val resolvedList = remember(candidates, resolvedSongsCache.size) {
        candidates.mapNotNull { resolvedSongsCache[it.cacheKey] }
    }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF141824).copy(alpha = 0.94f), Color(0xFF0C0F18).copy(alpha = 0.96f)),
                    ),
                ).border(0.9.dp, AiGoldBorder.copy(alpha = 0.38f), RoundedCornerShape(18.dp))
                .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = IosTabIcons.MusicNote,
                    contentDescription = null,
                    tint = AiGoldBright,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "Putar Langsung (${candidates.size})",
                    color = AiGoldBright,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.2.sp,
                )
            }
            if (resolvedList.size >= 2) {
                Row(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(AiGold.copy(alpha = 0.16f))
                            .border(0.7.dp, AiGold.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .clickable(role = Role.Button) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPlaySongList(resolvedList, 0)
                            }.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = IosTabIcons.ListBullet,
                        contentDescription = "Putar semua",
                        tint = AiGoldBright,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "Putar semua",
                        color = AiGoldBright,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        candidates.forEach { candidate ->
            val song = resolvedSongsCache[candidate.cacheKey]
            val isResolving = loadingSongKeys[candidate.cacheKey] == true
            val isFailed = failedSongKeys[candidate.cacheKey] == true
            val isCurrent = song != null && song.id == currentSongId
            val isThisPlaying = isCurrent && isPlaybackPlaying
            val resolvedIndex = if (song != null) resolvedList.indexOfFirst { it.id == song.id }.coerceAtLeast(0) else 0

            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = if (pressed) 0.975f else 1f,
                animationSpec = spring(dampingRatio = 0.9f, stiffness = 1400f),
                label = "song_card_press",
            )
            val rowShape = RoundedCornerShape(13.dp)
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }.clip(rowShape)
                        .background(
                            if (isCurrent) {
                                Brush.horizontalGradient(listOf(Color(0xFF2B2314), Color(0xFF1A1610)))
                            } else {
                                Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.055f), Color.White.copy(alpha = 0.025f)))
                            },
                        ).border(
                            width = if (isCurrent) 0.9.dp else 0.6.dp,
                            color = if (isCurrent) AiGoldBorder else Color.White.copy(alpha = 0.08f),
                            shape = rowShape,
                        ).clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (song != null) {
                                    onPlaySongList(resolvedList.ifEmpty { listOf(song) }, resolvedIndex)
                                } else {
                                    onPlayFallbackQuery(candidate.searchQuery)
                                }
                            },
                        ).padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                // Album artwork thumbnail
                Box(
                    modifier =
                        Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1F2536)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (song?.thumbnail != null) {
                        AsyncImage(
                            url = song.thumbnail,
                            contentDescription = song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = IosTabIcons.MusicNote,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.45f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                // Song title & artist metadata
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = song?.title ?: candidate.title,
                        color = if (isCurrent) AiGoldBright else Color.White.copy(alpha = 0.95f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val artistLine =
                        buildString {
                            append(song?.artists?.joinToString(", ") { it.name }?.ifBlank { candidate.artist } ?: candidate.artist)
                            val dur = formatSongDuration(song?.duration)
                            if (dur != null) append(" · ").append(dur)
                            else if (isResolving) append(" · mencari…")
                            else if (isFailed) append(" · ketuk untuk cari & putar")
                        }
                    Text(
                        text = artistLine,
                        color = Color.White.copy(alpha = if (isCurrent) 0.72f else 0.56f),
                        fontSize = 11.2.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // Circular Play / Pause / Loading button
                Box(
                    modifier =
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                if (isThisPlaying) {
                                    Brush.linearGradient(listOf(AiGoldBright, AiGold))
                                } else {
                                    Brush.linearGradient(listOf(AiGold.copy(alpha = 0.20f), AiGold.copy(alpha = 0.12f)))
                                },
                            ).border(
                                width = 0.8.dp,
                                color = if (isThisPlaying) AiGoldBright else AiGoldBorder,
                                shape = CircleShape,
                            ).clickable(role = Role.Button) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (song != null) {
                                    onPlaySongList(resolvedList.ifEmpty { listOf(song) }, resolvedIndex)
                                } else {
                                    onPlayFallbackQuery(candidate.searchQuery)
                                }
                            },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isResolving && song == null) {
                        CircularProgressIndicator(
                            color = AiGoldBright,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                    } else {
                        Icon(
                            imageVector = if (isThisPlaying) IosTabIcons.PauseFill else IosTabIcons.PlayFill,
                            contentDescription = if (isThisPlaying) "Jeda" else "Putar",
                            tint = if (isThisPlaying) Color(0xFF14110A) else AiGoldBright,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }
    }
}
