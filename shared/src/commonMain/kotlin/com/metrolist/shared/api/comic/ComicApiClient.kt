/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.api.comic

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
import io.ktor.http.encodeURLParameter
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

data class ComicGenre(
    val id: String,
    val name: String,
)

data class ComicSummary(
    val slug: String,
    val title: String,
    val cover: String,
    val type: String = "",
    val latestChapter: String = "",
    val timeAgo: String = "",
    val genre: String = "",
    val description: String = "",
)

data class ComicHomePayload(
    val trending: List<ComicSummary>,
    val popular: List<ComicSummary>,
    val latest: List<ComicSummary>,
    val cached: Boolean = false,
)

data class ComicChapterRef(
    val slug: String,
    val title: String,
    val date: String = "",
)

data class ComicDetail(
    val slug: String,
    val title: String,
    val titleIndonesian: String = "",
    val cover: String = "",
    val synopsis: String = "",
    val type: String = "",
    val author: String = "",
    val status: String = "",
    val concept: String = "",
    val ageRating: String = "",
    val readingDirection: String = "",
    val genres: List<ComicGenre> = emptyList(),
    val chapters: List<ComicChapterRef> = emptyList(),
    val similar: List<ComicSummary> = emptyList(),
)

data class ComicChapterPages(
    val slug: String,
    val mangaTitle: String,
    val chapterTitle: String,
    val previousChapterSlug: String? = null,
    val nextChapterSlug: String? = null,
    val comicSlug: String? = null,
    val images: List<String> = emptyList(),
    val proxyImages: List<String> = emptyList(),
)

data class ComicBookmark(
    val comicSlug: String,
    val title: String,
    val cover: String,
    val comicType: String,
    val latestChapter: String,
)

data class ComicReadHistory(
    val comicSlug: String,
    val title: String,
    val cover: String,
    val lastChapterSlug: String,
    val lastChapterTitle: String,
    val readChapters: Set<String>,
    val updatedAt: String,
)

/**
 * Client for Avyra's Comic Reading Mode.
 * Primary backend: Supabase Edge Function `comic-api` (Postgres cache + RLS bookmarks/history).
 * Catalog reads fall back to the direct upstream endpoint if Supabase is unreachable.
 */
object ComicApiClient {
    private val json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

    private val client: HttpClient by lazy { createHttpClient() }

    private const val REQUEST_TIMEOUT_MS = 16_000L

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

    private fun JsonObject.objOrNull(key: String): JsonObject? = this[key] as? JsonObject

    private fun JsonObject.arrOrNull(key: String): JsonArray? = this[key] as? JsonArray

    private fun extractSlugFromLink(raw: String): String {
        val cleaned = raw.trim().substringBefore("?").trimEnd('/')
        return cleaned
            .substringAfterLast("/detail-komik/", cleaned)
            .substringAfterLast("/manga/", cleaned)
            .substringAfterLast("/")
            .trim()
    }

    private fun extractChapterSlug(raw: String): String {
        val cleaned = raw.trim().substringBefore("?").trimEnd('/')
        return cleaned.substringAfterLast("/").trim()
    }

    private suspend fun postSupabase(payload: JsonObject): JsonObject {
        val response =
            client.post(AiProviderPresets.AVYRA_COMIC_ENDPOINT) {
                timeout { requestTimeoutMillis = REQUEST_TIMEOUT_MS }
                header(HttpHeaders.Accept, "application/json")
                contentType(ContentType.Application.Json)
                setBody(payload.toString())
            }
        val raw = response.bodyAsText()
        if (!response.status.isSuccess()) {
            val message =
                runCatching {
                    json.parseToJsonElement(raw).jsonObject.str("error")
                }.getOrDefault("")
            throw IllegalStateException(message.ifBlank { "Server komik error (${response.status.value})" })
        }
        val root = json.parseToJsonElement(raw).jsonObject
        if ((root["ok"] as? JsonPrimitive)?.booleanOrNull == false) {
            throw IllegalStateException(root.str("error").ifBlank { "Gagal memuat data komik" })
        }
        return root
    }

    private suspend fun getFallback(path: String): JsonObject {
        val response =
            client.get("${AiProviderPresets.AVYRA_COMIC_FALLBACK_BASE}$path") {
                timeout { requestTimeoutMillis = REQUEST_TIMEOUT_MS }
                header(HttpHeaders.Accept, "application/json")
            }
        if (!response.status.isSuccess()) {
            throw IllegalStateException("Gagal menghubungi server komik (${response.status.value})")
        }
        return json.parseToJsonElement(response.bodyAsText()).jsonObject
    }

    private fun parseSummary(obj: JsonObject): ComicSummary? {
        val title = obj.str("title")
        val rawSlug =
            obj.str("slug")
                .ifBlank { obj.str("detailUrl") }
                .ifBlank { obj.str("link") }
                .ifBlank { obj.str("href") }
                .ifBlank { obj.str("url") }
        val slug = extractSlugFromLink(rawSlug)
        if (title.isBlank() || slug.isBlank()) return null
        val cover =
            obj.str("thumbnail")
                .ifBlank { obj.str("image") }
                .ifBlank { obj.str("cover") }
        val latest =
            obj.str("chapter")
                .ifBlank { obj.objOrNull("latestChapter")?.str("title").orEmpty() }
        return ComicSummary(
            slug = slug,
            title = title,
            cover = cover,
            type = obj.str("type"),
            latestChapter = latest,
            timeAgo = obj.str("time_ago"),
            genre = obj.str("genre"),
            description = obj.str("description"),
        )
    }

    private fun parseSummaryList(arr: JsonArray?): List<ComicSummary> =
        arr?.mapNotNull { (it as? JsonObject)?.let(::parseSummary) }.orEmpty()

    // --- Public Catalog ------------------------------------------------------

    suspend fun getHome(): ComicHomePayload {
        return try {
            val root = postSupabase(buildJsonObject { put("action", "home") })
            val data = root.objOrNull("data") ?: return ComicHomePayload(emptyList(), emptyList(), emptyList())
            val cached = (root["_cached"] as? JsonPrimitive)?.booleanOrNull ?: false
            ComicHomePayload(
                trending = parseSummaryList(data.arrOrNull("trending")),
                popular = parseSummaryList(data.arrOrNull("popular")),
                latest = parseSummaryList(data.arrOrNull("latest")),
                cached = cached,
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            val tr = runCatching { getFallback("/trending") }.getOrNull()
            val pp = runCatching { getFallback("/populer") }.getOrNull()
            val lt = runCatching { getFallback("/terbaru") }.getOrNull()
            ComicHomePayload(
                trending = parseSummaryList(tr?.arrOrNull("trending")),
                popular = parseSummaryList(pp?.arrOrNull("comics")),
                latest = parseSummaryList(lt?.arrOrNull("comics")),
                cached = false,
            )
        }
    }

    suspend fun getPustaka(page: Int = 1): List<ComicSummary> {
        val p = page.coerceAtLeast(1)
        val data =
            try {
                postSupabase(
                    buildJsonObject {
                        put("action", "pustaka")
                        put("page", p)
                    },
                ).objOrNull("data")
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                getFallback("/pustaka/$p")
            }
        return parseSummaryList(data?.arrOrNull("results") ?: data?.arrOrNull("comics"))
    }

    suspend fun getGenres(): List<ComicGenre> {
        val data =
            try {
                postSupabase(buildJsonObject { put("action", "genres") }).objOrNull("data")
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                getFallback("/genres")
            }
        return data?.arrOrNull("data")?.mapNotNull { elem ->
            val o = elem as? JsonObject ?: return@mapNotNull null
            val id = o.str("value").ifBlank { o.str("slug") }
            val name = o.str("name").ifBlank { id }
            if (id.isBlank()) null else ComicGenre(id = id, name = name)
        }.orEmpty()
    }

    suspend fun getByGenre(genreId: String): List<ComicSummary> {
        val data =
            try {
                postSupabase(
                    buildJsonObject {
                        put("action", "genre")
                        put("genre_id", genreId)
                    },
                ).objOrNull("data")
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                getFallback("/genre/${genreId.encodeURLPathPart()}")
            }
        return parseSummaryList(data?.arrOrNull("comics"))
    }

    suspend fun search(query: String): List<ComicSummary> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return emptyList()
        val data =
            try {
                postSupabase(
                    buildJsonObject {
                        put("action", "search")
                        put("query", trimmed)
                    },
                ).objOrNull("data")
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                getFallback("/search?q=${trimmed.encodeURLParameter()}")
            }
        return parseSummaryList(data?.arrOrNull("data") ?: data?.arrOrNull("comics"))
    }

    suspend fun getDetail(comicSlug: String): ComicDetail {
        val d =
            try {
                postSupabase(
                    buildJsonObject {
                        put("action", "detail")
                        put("comic_slug", comicSlug)
                    },
                ).objOrNull("data")
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                getFallback("/comic/${comicSlug.encodeURLPathPart()}")
            } ?: throw IllegalStateException("Detail komik tidak ditemukan")

        val meta = d.objOrNull("metadata")
        val genres =
            d.arrOrNull("genres")?.mapNotNull { elem ->
                val o = elem as? JsonObject ?: return@mapNotNull null
                val id = o.str("slug").ifBlank { extractSlugFromLink(o.str("link")) }
                val name = o.str("name").ifBlank { id }
                if (id.isBlank()) null else ComicGenre(id = id, name = name)
            }.orEmpty()
        val chapters =
            d.arrOrNull("chapters")?.mapNotNull { elem ->
                val o = elem as? JsonObject ?: return@mapNotNull null
                val slug = o.str("slug").ifBlank { extractChapterSlug(o.str("link")) }
                val title = o.str("chapter").ifBlank { o.str("title").ifBlank { slug } }
                if (slug.isBlank()) null else ComicChapterRef(slug = slug, title = title, date = o.str("date"))
            }.orEmpty()
        val synopsis =
            d.str("synopsis_full")
                .ifBlank { d.str("synopsis") }
                .ifBlank { d.str("summary") }

        return ComicDetail(
            slug = d.str("slug").ifBlank { comicSlug },
            title = d.str("title").ifBlank { comicSlug },
            titleIndonesian = d.str("title_indonesian"),
            cover = d.str("image").ifBlank { d.str("thumbnail") },
            synopsis = synopsis,
            type = meta?.str("type").orEmpty(),
            author = meta?.str("author").orEmpty(),
            status = meta?.str("status").orEmpty(),
            concept = meta?.str("concept").orEmpty(),
            ageRating = meta?.str("age_rating").orEmpty(),
            readingDirection = meta?.str("reading_direction").orEmpty(),
            genres = genres,
            chapters = chapters,
            similar = parseSummaryList(d.arrOrNull("similar_manga")),
        )
    }

    suspend fun getChapterPages(chapterSlug: String): ComicChapterPages {
        val d =
            try {
                postSupabase(
                    buildJsonObject {
                        put("action", "chapter")
                        put("chapter_slug", chapterSlug)
                    },
                ).objOrNull("data")
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                getFallback("/chapter/${chapterSlug.encodeURLPathPart()}")
            } ?: throw IllegalStateException("Halaman chapter tidak ditemukan")

        val nav = d.objOrNull("navigation")
        val images =
            d.arrOrNull("images")
                ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { s -> s.startsWith("http") } }
                .orEmpty()
        val proxyImages =
            d.arrOrNull("imagesproxy")
                ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { s -> s.startsWith("http") } }
                .orEmpty()

        return ComicChapterPages(
            slug = chapterSlug,
            mangaTitle = d.str("manga_title"),
            chapterTitle = d.str("chapter_title").ifBlank { chapterSlug },
            previousChapterSlug = nav?.str("previousChapter")?.takeIf { it.isNotBlank() && it != "#" },
            nextChapterSlug = nav?.str("nextChapter")?.takeIf { it.isNotBlank() && it != "#" },
            comicSlug = nav?.str("chapterList")?.takeIf { it.isNotBlank() },
            images = images,
            proxyImages = proxyImages,
        )
    }

    // --- Supabase Sync (Bookmarks & History) ---------------------------------

    suspend fun listBookmarks(deviceToken: String): List<ComicBookmark> {
        val root =
            postSupabase(
                buildJsonObject {
                    put("action", "bookmarks_list")
                    put("device_token", deviceToken)
                },
            )
        return root.arrOrNull("items")?.mapNotNull { elem ->
            val o = elem as? JsonObject ?: return@mapNotNull null
            val slug = o.str("comic_slug")
            val title = o.str("title")
            if (slug.isBlank() || title.isBlank()) return@mapNotNull null
            ComicBookmark(
                comicSlug = slug,
                title = title,
                cover = o.str("cover"),
                comicType = o.str("comic_type"),
                latestChapter = o.str("latest_chapter"),
            )
        }.orEmpty()
    }

    suspend fun toggleBookmark(
        deviceToken: String,
        comicSlug: String,
        title: String,
        cover: String,
        comicType: String,
        latestChapter: String,
    ): Boolean {
        val root =
            postSupabase(
                buildJsonObject {
                    put("action", "bookmark_toggle")
                    put("device_token", deviceToken)
                    put("comic_slug", comicSlug)
                    put("title", title)
                    put("cover", cover)
                    put("comic_type", comicType)
                    put("latest_chapter", latestChapter)
                },
            )
        return (root["bookmarked"] as? JsonPrimitive)?.booleanOrNull ?: false
    }

    suspend fun listHistory(deviceToken: String): List<ComicReadHistory> {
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
        comicSlug: String,
        title: String,
        cover: String,
        chapterSlug: String,
        chapterTitle: String,
    ): ComicReadHistory? {
        val root =
            postSupabase(
                buildJsonObject {
                    put("action", "history_upsert")
                    put("device_token", deviceToken)
                    put("comic_slug", comicSlug)
                    put("title", title)
                    put("cover", cover)
                    put("chapter_slug", chapterSlug)
                    put("chapter_title", chapterTitle)
                },
            )
        return parseHistoryRow(root.objOrNull("item"))
    }

    suspend fun removeHistory(
        deviceToken: String,
        comicSlug: String,
    ) {
        postSupabase(
            buildJsonObject {
                put("action", "history_remove")
                put("device_token", deviceToken)
                put("comic_slug", comicSlug)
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

    private fun parseHistoryRow(o: JsonObject?): ComicReadHistory? {
        if (o == null) return null
        val slug = o.str("comic_slug")
        val title = o.str("title")
        val chSlug = o.str("last_chapter_slug")
        if (slug.isBlank() || title.isBlank() || chSlug.isBlank()) return null
        val read =
            o.arrOrNull("read_chapters")
                ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { s -> s.isNotBlank() } }
                ?.toSet()
                .orEmpty()
        return ComicReadHistory(
            comicSlug = slug,
            title = title,
            cover = o.str("cover"),
            lastChapterSlug = chSlug,
            lastChapterTitle = o.str("last_chapter_title"),
            readChapters = read,
            updatedAt = o.str("updated_at"),
        )
    }
}
