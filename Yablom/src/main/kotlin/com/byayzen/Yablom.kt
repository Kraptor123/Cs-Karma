package com.byayzen

import android.util.Log
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import org.jsoup.nodes.Element
import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*
import java.net.URLEncoder

class Yablom : MainAPI() {
    override var mainUrl              = "https://zagziv.com"
    override var name                 = "Yakmov"
    override val hasMainPage          = true
    override var lang                 = "fr"
    override val hasQuickSearch       = false
    override val supportedTypes       = setOf(TvType.Movie)

    override var sequentialMainPage   = true
    override val getMainPageTimeoutMs = 300L

    companion object {
        private const val AUTH_COOKIE = "g=true"
        private const val TAG         = "Yakmov"
        private const val FOLDER      = "65b2ee4"
        private const val PR          = "zagziv"
    }

    override val mainPage = mainPageOf(
        "/$FOLDER/c/$PR/29/0" to "À l'affiche",
        "/$FOLDER/c/$PR/2/0"  to "Animation",
        "/$FOLDER/c/$PR/26/0" to "Documentaire",
        "/$FOLDER/c/$PR/3/0"  to "Spectacle"
    )

    private val defaultHeaders = mapOf(
        "Cookie" to AUTH_COOKIE,
        "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:151.0) Gecko/20100101 Firefox/151.0",
        "Accept" to "*/*"
    )

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val catId  = request.data.split("/").filter { it.isNotEmpty() }.getOrNull(3) ?: ""
        val limit  = 20
        val offset = (page - 1) * limit
        val url    = "$mainUrl/$FOLDER/api_category.php?catid=$catId&offset=$offset&limit=$limit&folder=$FOLDER&pr=$PR"

        val res = app.get(url, headers = defaultHeaders, referer = "$mainUrl${request.data}")
        val response = res.text
        val (results, hasMore) = parseJsonData(response)

        return newHomePageResponse(request.name, results, hasMore)
    }

    override suspend fun search(query: String, page: Int): SearchResponseList {
        val limit  = 20
        val offset = (page - 1) * limit
        val url    = "$mainUrl/$FOLDER/api_search.php?searchword=${URLEncoder.encode(query, "UTF-8")}&offset=$offset&limit=$limit&folder=$FOLDER&pr=$PR"

        val res = app.get(
            url = url,
            headers = defaultHeaders + ("X-Requested-With" to "XMLHttpRequest"),
            referer = "$mainUrl/$FOLDER/home/$PR"
        )

        val response = res.text
        val (results, hasMore) = parseJsonData(response)

        return newSearchResponseList(results, hasMore)
    }

    private fun parseJsonData(jsonString: String): Pair<List<SearchResponse>, Boolean> {
        return try {
            val mapper = jacksonObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            val data = mapper.readValue<FilmResponse>(jsonString)

            val results = data.films?.map { film ->
                newMovieSearchResponse(film.title ?: "No Title", fixUrl(film.link ?: ""), TvType.Movie) {
                    this.posterUrl = film.poster
                }
            } ?: emptyList()

            Pair(results, data.hasMore ?: false)
        } catch (e: Exception) {
            Log.d(TAG, "parseJsonData: ${e.message}")
            Pair(emptyList(), false)
        }
    }

    override suspend fun load(url: String): LoadResponse? {
        val res = app.get(url, headers = defaultHeaders)
        val document = res.document

        val title = document.selectFirst("h1.titre-lettres")?.text()?.trim() ?: return null

        val year = document.selectFirst("p.faits span")?.text()?.toIntOrNull()

        val poster = fixUrlNull(document.selectFirst("a.grande-affiche img")?.attr("src"))
        val plot = document.selectFirst("p.resume__texte")?.text()?.trim()
        val tags = document.select("a.genre").map { it.text() }

        val recommendations = document.select("a.c__titre").mapNotNull {
            it.toRecommendationResult()
        }

        return newMovieLoadResponse(title, url, TvType.Movie, url) {
            this.posterUrl = poster
            this.plot = plot
            this.year = year
            this.tags = tags
            this.recommendations = recommendations
        }
    }

    private fun Element.toRecommendationResult(): SearchResponse? {
        val title = this.text().trim().ifEmpty { return null }
        val href = fixUrlNull(this.attr("href")) ?: return null

        return newMovieSearchResponse(title, href, TvType.Movie)
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val res      = app.get(data, headers = defaultHeaders)
        val document = res.document
        val iframe   = document.selectFirst("iframe.lecteur__film")?.attr("src")?.ifEmpty { null } ?: return false

        val player    = app.get(fixUrl(iframe), referer = "$mainUrl/")
        val streamUrl = Regex("""file:\s*["']([^"']+\.m3u8[^"']*)["']""").find(player.text)?.groupValues?.get(1) ?: return false

        callback.invoke(
            newExtractorLink(name, name, streamUrl, ExtractorLinkType.M3U8) {
                this.referer = player.url
            }
        )
        return true
    }
}

data class FilmItem(
    @param:JsonProperty("title") val title: String? = null,
    @param:JsonProperty("poster") val poster: String? = null,
    @param:JsonProperty("link") val link: String? = null
)

data class FilmResponse(
    @param:JsonProperty("films") val films: List<FilmItem>? = null,
    @param:JsonProperty("hasMore") val hasMore: Boolean? = null
)