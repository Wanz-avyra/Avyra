/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.api.anime

import com.metrolist.shared.api.lyrics.AiProviderPresets
import com.metrolist.shared.network.createHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

data class AnimeGenre(
    val id: String,
    val title: String,
)

data class AnimeSummary(
    val id: String,
    val title: String,
    val poster: String,
    val score: String = "",
    val episodes: Int = 0,
    val status: String = "",
    val releaseDay: String = "",
    val latestReleaseDate: String = "",
    val season: String = "",
    val studios: String = "",
    val genres: List<AnimeGenre> = emptyList(),
)

data class AnimePagination(
    val currentPage: Int = 1,
    val hasNextPage: Boolean = false,
    val hasPrevPage: Boolean = false,
    val totalPages: Int = 1,
)

data class AnimeHomePayload(
    val ongoing: List<AnimeSummary>,
    val completed: List<AnimeSummary>,
    val cached: Boolean = false,
)

data class AnimePagePayload(
    val items: List<AnimeSummary>,
    val pagination: AnimePagination,
)

data class AnimeEpisodeRef(
    val episodeId: String,
    val title: String,
    val number: Int = 0,
    val date: String = "",
)

data class AnimeDetail(
    val id: String,
    val title: String,
    val japanese: String = "",
    val poster: String = "",
    val score: String = "",
    val producers: String = "",
    val type: String = "",
    val status: String = "",
    val episodesCount: Int = 0,
    val duration: String = "",
    val aired: String = "",
    val studios: String = "",
    val synopsis: String = "",
    val genres: List<AnimeGenre> = emptyList(),
    val episodes: List<AnimeEpisodeRef> = emptyList(),
    val recommended: List<AnimeSummary> = emptyList(),
)

data class AnimeServerOption(
    val title: String,
    val serverId: String,
)

data class AnimeServerQuality(
    val title: String,
    val servers: List<AnimeServerOption>,
)

data class AnimeEpisodeStream(
    val episodeId: String,
    val title: String,
    val animeId: String,
    val releaseTime: String = "",
    val defaultStreamingUrl: String = "",
    val prevEpisodeId: String? = null,
    val nextEpisodeId: String? = null,
    val qualities: List<AnimeServerQuality> = emptyList(),
)

data class AnimeScheduleDay(
    val day: String,
    val anime: List<AnimeSummary>,
)

data class AnimeBookmark(
    val animeId: String,
    val title: String,
    val poster: String,
    val score: String,
    val status: String,
    val episodesTotal: Int,
)

data class AnimeWatchHistory(
    val animeId: String,
    val title: String,
    val poster: String,
    val lastEpisodeId: String,
    val lastEpisodeTitle: String,
    val lastEpisodeNumber: Int,
    val watchedEpisodes: Set<String>,
    val updatedAt: String,
)

/**
 * Client for Avyra's Anime Streaming Mode.
 * Primary backend: Supabase Edge Function `anime-api` (Postgres cache + RLS bookmarks/history).
 * Catalog reads fall back to the direct upstream endpoint if Supabase is unreachable.
 */
object AnimeApiClient {
    private val json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

    private val client: HttpClient by lazy { createHttpClient() }

    private const val REQUEST_TIMEOUT_MS = 16_000L

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

    private fun JsonObject.intVal(key: String): Int {
        val p = this[key] as? JsonPrimitive ?: return 0
        return p.intOrNull ?: p.contentOrNull?.filter { it.isDigit() }?.toIntOrNull() ?: 0
    }

    private fun JsonObject.objOrNull(key: String): JsonObject? = this[key] as? JsonObject

    private fun JsonObject.arrOrNull(key: String): JsonArray? = this[key] as? JsonArray

    private suspend fun postSupabase(payload: JsonObject): JsonObject {
        val response =
            client.post(AiProviderPresets.AVYRA_ANIME_ENDPOINT) {
                timeout { requestTimeoutMillis = REQUEST_TIMEOUT_MS }
                contentType(ContentType.Application.Json)
                setBody(payload.toString())
            }
        val raw = response.bodyAsText()
        if (!response.status.isSuccess()) {
            val message =
                runCatching {
                    json.parseToJsonElement(raw).jsonObject.str("error")
                }.getOrDefault("")
            throw IllegalStateException(message.ifBlank { "Server anime error (${response.status.value})" })
        }
        val root = json.parseToJsonElement(raw).jsonObject
        if ((root["ok"] as? JsonPrimitive)?.booleanOrNull == false) {
            throw IllegalStateException(root.str("error").ifBlank { "Gagal memuat data anime" })
        }
        return root
    }

    private suspend fun getFallback(path: String): JsonObject {
        val response =
            client.get("${AiProviderPresets.AVYRA_ANIME_FALLBACK_BASE}$path") {
                timeout { requestTimeoutMillis = REQUEST_TIMEOUT_MS }
                header(HttpHeaders.Accept, "application/json")
            }
        if (!response.status.isSuccess()) {
            throw IllegalStateException("Gagal menghubungi server anime (${response.status.value})")
        }
        return json.parseToJsonElement(response.bodyAsText()).jsonObject
    }

    private suspend fun catalogRequest(
        payload: JsonObject,
        fallbackPath: String,
    ): JsonObject =
        try {
            postSupabase(payload)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            getFallback(fallbackPath)
        }

    // --- Parsers -------------------------------------------------------------

    private fun parseGenre(obj: JsonObject): AnimeGenre? {
        val id = obj.str("genreId").ifBlank { obj.str("slug") }
        val title = obj.str("title").ifBlank { id }
        if (id.isBlank()) return null
        return AnimeGenre(id = id, title = title)
    }

    private fun parseSummary(obj: JsonObject): AnimeSummary? {
        val id = obj.str("animeId").ifBlank { obj.str("slug") }
        val title = obj.str("title")
        if (id.isBlank() || title.isBlank()) return null
        val genres =
            obj.arrOrNull("genreList")
                ?.mapNotNull { (it as? JsonObject)?.let(::parseGenre) }
                .orEmpty()
        return AnimeSummary(
            id = id,
            title = title,
            poster = obj.str("poster"),
            score = obj.str("score"),
            episodes = obj.intVal("episodes"),
            status = obj.str("status"),
            releaseDay = obj.str("releaseDay"),
            latestReleaseDate = obj.str("latestReleaseDate").ifBlank { obj.str("lastReleaseDate") },
            season = obj.str("season"),
            studios = obj.str("studios"),
            genres = genres,
        )
    }

    private fun parsePagination(obj: JsonObject?): AnimePagination {
        if (obj == null) return AnimePagination()
        return AnimePagination(
            currentPage = obj.intVal("currentPage").coerceAtLeast(1),
            hasNextPage = (obj["hasNextPage"] as? JsonPrimitive)?.booleanOrNull ?: false,
            hasPrevPage = (obj["hasPrevPage"] as? JsonPrimitive)?.booleanOrNull ?: false,
            totalPages = obj.intVal("totalPages").coerceAtLeast(1),
        )
    }

    // --- Public Catalog ------------------------------------------------------

    suspend fun getHome(): AnimeHomePayload {
        val root = catalogRequest(buildJsonObject { put("action", "home") }, "/home")
        val data = root.objOrNull("data") ?: return AnimeHomePayload(emptyList(), emptyList())
        val ongoing =
            data.objOrNull("ongoing")?.arrOrNull("animeList")
                ?.mapNotNull { (it as? JsonObject)?.let(::parseSummary) }
                .orEmpty()
        val completed =
            data.objOrNull("completed")?.arrOrNull("animeList")
                ?.mapNotNull { (it as? JsonObject)?.let(::parseSummary) }
                .orEmpty()
        val cached = (root["_cached"] as? JsonPrimitive)?.booleanOrNull ?: false
        return AnimeHomePayload(ongoing = ongoing, completed = completed, cached = cached)
    }

    suspend fun getOngoing(page: Int = 1): AnimePagePayload {
        val p = page.coerceAtLeast(1)
        val root =
            catalogRequest(
                buildJsonObject {
                    put("action", "ongoing")
                    put("page", p)
                },
                "/ongoing-anime?page=$p",
            )
        val list =
            root.objOrNull("data")?.arrOrNull("animeList")
                ?.mapNotNull { (it as? JsonObject)?.let(::parseSummary) }
                .orEmpty()
        return AnimePagePayload(list, parsePagination(root.objOrNull("pagination")))
    }

    suspend fun getCompleted(page: Int = 1): AnimePagePayload {
        val p = page.coerceAtLeast(1)
        val root =
            catalogRequest(
                buildJsonObject {
                    put("action", "completed")
                    put("page", p)
                },
                "/complete-anime?page=$p",
            )
        val list =
            root.objOrNull("data")?.arrOrNull("animeList")
                ?.mapNotNull { (it as? JsonObject)?.let(::parseSummary) }
                .orEmpty()
        return AnimePagePayload(list, parsePagination(root.objOrNull("pagination")))
    }

    suspend fun getGenres(): List<AnimeGenre> {
        val root = catalogRequest(buildJsonObject { put("action", "genres") }, "/genre")
        return root.objOrNull("data")?.arrOrNull("genreList")
            ?.mapNotNull { (it as? JsonObject)?.let(::parseGenre) }
            .orEmpty()
    }

    suspend fun getByGenre(
        genreId: String,
        page: Int = 1,
    ): AnimePagePayload {
        val p = page.coerceAtLeast(1)
        val root =
            catalogRequest(
                buildJsonObject {
                    put("action", "genre")
                    put("genre_id", genreId)
                    put("page", p)
                },
                "/genre/${genreId.encodeURLPathPart()}?page=$p",
            )
        val list =
            root.objOrNull("data")?.arrOrNull("animeList")
                ?.mapNotNull { (it as? JsonObject)?.let(::parseSummary) }
                .orEmpty()
        return AnimePagePayload(list, parsePagination(root.objOrNull("pagination")))
    }

    suspend fun getSchedule(): List<AnimeScheduleDay> {
        val root = catalogRequest(buildJsonObject { put("action", "schedule") }, "/schedule")
        val arr = root.arrOrNull("data") ?: return emptyList()
        return arr.mapNotNull { elem ->
            val dayObj = elem as? JsonObject ?: return@mapNotNull null
            val day = dayObj.str("day")
            if (day.isBlank()) return@mapNotNull null
            val items =
                (dayObj.arrOrNull("anime_list") ?: dayObj.arrOrNull("animeList"))
                    ?.mapNotNull { (it as? JsonObject)?.let(::parseSummary) }
                    .orEmpty()
            AnimeScheduleDay(day = day, anime = items)
        }
    }

    suspend fun search(query: String): List<AnimeSummary> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return emptyList()
        val root =
            catalogRequest(
                buildJsonObject {
                    put("action", "search")
                    put("query", trimmed)
                },
                "/search/${trimmed.encodeURLPathPart()}",
            )
        return root.objOrNull("data")?.arrOrNull("animeList")
            ?.mapNotNull { (it as? JsonObject)?.let(::parseSummary) }
            .orEmpty()
    }

    suspend fun getDetail(animeId: String): AnimeDetail {
        val root =
            catalogRequest(
                buildJsonObject {
                    put("action", "detail")
                    put("anime_id", animeId)
                },
                "/anime/${animeId.encodeURLPathPart()}",
            )
        val d = root.objOrNull("data") ?: throw IllegalStateException("Detail anime tidak ditemukan")
        val synopsisText =
            when (val syn = d["synopsis"]) {
                is JsonObject ->
                    syn.arrOrNull("paragraphs")
                        ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }
                        ?.filter { it.isNotBlank() }
                        ?.joinToString("\n\n")
                        .orEmpty()
                is JsonPrimitive -> syn.contentOrNull?.trim().orEmpty()
                else -> ""
            }
        val episodes =
            d.arrOrNull("episodeList")?.mapNotNull { elem ->
                val ep = elem as? JsonObject ?: return@mapNotNull null
                val epId = ep.str("episodeId")
                if (epId.isBlank()) return@mapNotNull null
                AnimeEpisodeRef(
                    episodeId = epId,
                    title = ep.str("title").ifBlank { "Episode ${ep.intVal("eps")}" },
                    number = ep.intVal("eps"),
                    date = ep.str("date"),
                )
            }.orEmpty()
        val recommended =
            d.arrOrNull("recommendedAnimeList")
                ?.mapNotNull { (it as? JsonObject)?.let(::parseSummary) }
                .orEmpty()
        val genres =
            d.arrOrNull("genreList")
                ?.mapNotNull { (it as? JsonObject)?.let(::parseGenre) }
                .orEmpty()
        return AnimeDetail(
            id = animeId,
            title = d.str("title").ifBlank { animeId },
            japanese = d.str("japanese"),
            poster = d.str("poster"),
            score = d.str("score"),
            producers = d.str("producers"),
            type = d.str("type"),
            status = d.str("status"),
            episodesCount = d.intVal("episodes").ifZero(episodes.size),
            duration = d.str("duration"),
            aired = d.str("aired"),
            studios = d.str("studios"),
            synopsis = synopsisText,
            genres = genres,
            episodes = episodes,
            recommended = recommended,
        )
    }

    private fun Int.ifZero(fallback: Int): Int = if (this > 0) this else fallback

    suspend fun getEpisode(episodeId: String): AnimeEpisodeStream {
        val root =
            catalogRequest(
                buildJsonObject {
                    put("action", "episode")
                    put("episode_id", episodeId)
                },
                "/episode/${episodeId.encodeURLPathPart()}",
            )
        val d = root.objOrNull("data") ?: throw IllegalStateException("Episode tidak ditemukan")
        val qualities =
            d.objOrNull("server")?.arrOrNull("qualities")?.mapNotNull { qElem ->
                val qObj = qElem as? JsonObject ?: return@mapNotNull null
                val title = qObj.str("title")
                val servers =
                    qObj.arrOrNull("serverList")?.mapNotNull { sElem ->
                        val sObj = sElem as? JsonObject ?: return@mapNotNull null
                        val sId = sObj.str("serverId")
                        if (sId.isBlank()) return@mapNotNull null
                        AnimeServerOption(title = sObj.str("title").ifBlank { "Server" }, serverId = sId)
                    }.orEmpty()
                if (title.isBlank() || servers.isEmpty()) return@mapNotNull null
                AnimeServerQuality(title = title, servers = servers)
            }.orEmpty()
        return AnimeEpisodeStream(
            episodeId = episodeId,
            title = d.str("title").ifBlank { episodeId },
            animeId = d.str("animeId"),
            releaseTime = d.str("releaseTime"),
            defaultStreamingUrl = d.str("defaultStreamingUrl"),
            prevEpisodeId = d.objOrNull("prevEpisode")?.str("episodeId")?.takeIf { it.isNotBlank() },
            nextEpisodeId = d.objOrNull("nextEpisode")?.str("episodeId")?.takeIf { it.isNotBlank() },
            qualities = qualities,
        )
    }

    suspend fun resolveServerUrl(serverId: String): String {
        val root =
            catalogRequest(
                buildJsonObject {
                    put("action", "server")
                    put("server_id", serverId)
                },
                "/server/${serverId.encodeURLPathPart()}",
            )
        val url = root.objOrNull("data")?.str("url").orEmpty()
        if (url.isBlank()) throw IllegalStateException("URL server kosong")
        return url
    }

    // --- Supabase Sync (Bookmarks & History) ---------------------------------

    suspend fun listBookmarks(deviceToken: String): List<AnimeBookmark> {
        val root =
            postSupabase(
                buildJsonObject {
                    put("action", "bookmarks_list")
                    put("device_token", deviceToken)
                },
            )
        return root.arrOrNull("items")?.mapNotNull { elem ->
            val o = elem as? JsonObject ?: return@mapNotNull null
            val id = o.str("anime_id")
            val title = o.str("title")
            if (id.isBlank() || title.isBlank()) return@mapNotNull null
            AnimeBookmark(
                animeId = id,
                title = title,
                poster = o.str("poster"),
                score = o.str("score"),
                status = o.str("status"),
                episodesTotal = o.intVal("episodes_total"),
            )
        }.orEmpty()
    }

    suspend fun toggleBookmark(
        deviceToken: String,
        animeId: String,
        title: String,
        poster: String,
        score: String,
        status: String,
        episodesTotal: Int,
    ): Boolean {
        val root =
            postSupabase(
                buildJsonObject {
                    put("action", "bookmark_toggle")
                    put("device_token", deviceToken)
                    put("anime_id", animeId)
                    put("title", title)
                    put("poster", poster)
                    put("score", score)
                    put("status", status)
                    put("episodes_total", episodesTotal)
                },
            )
        return (root["bookmarked"] as? JsonPrimitive)?.booleanOrNull ?: false
    }

    suspend fun listHistory(deviceToken: String): List<AnimeWatchHistory> {
        val root =
            postSupabase(
                buildJsonObject {
                    put("action", "history_list")
                    put("device_token", deviceToken)
                },
            )
        return root.arrOrNull("items")?.mapNotNull { elem ->
            parseHistoryRow(elem as? JsonObject)
        }.orEmpty()
    }

    suspend fun upsertHistory(
        deviceToken: String,
        animeId: String,
        title: String,
        poster: String,
        episodeId: String,
        episodeTitle: String,
        episodeNumber: Int,
    ): AnimeWatchHistory? {
        val root =
            postSupabase(
                buildJsonObject {
                    put("action", "history_upsert")
                    put("device_token", deviceToken)
                    put("anime_id", animeId)
                    put("title", title)
                    put("poster", poster)
                    put("episode_id", episodeId)
                    put("episode_title", episodeTitle)
                    put("episode_number", episodeNumber)
                },
            )
        return parseHistoryRow(root.objOrNull("item"))
    }

    suspend fun removeHistory(
        deviceToken: String,
        animeId: String,
    ) {
        postSupabase(
            buildJsonObject {
                put("action", "history_remove")
                put("device_token", deviceToken)
                put("anime_id", animeId)
            },
        )
    }

    suspend fun clearHistory(deviceToken: String) {
        postSupabase(
            buildJsonObject {
                put("action", "history_clear")
                put("device_token", deviceToken)
            },
        )
    }

    private fun parseHistoryRow(o: JsonObject?): AnimeWatchHistory? {
        if (o == null) return null
        val id = o.str("anime_id")
        val title = o.str("title")
        val epId = o.str("last_episode_id")
        if (id.isBlank() || title.isBlank() || epId.isBlank()) return null
        val watched =
            o.arrOrNull("watched_episodes")
                ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { s -> s.isNotBlank() } }
                ?.toSet()
                .orEmpty()
        return AnimeWatchHistory(
            animeId = id,
            title = title,
            poster = o.str("poster"),
            lastEpisodeId = epId,
            lastEpisodeTitle = o.str("last_episode_title"),
            lastEpisodeNumber = o.intVal("last_episode_number"),
            watchedEpisodes = watched,
            updatedAt = o.str("updated_at"),
        )
    }
}
