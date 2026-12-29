// ! Bu araç @Kraptor123 tarafından | @cs-Karma için yazılmıştır.

package com.kraptor

import com.lagradost.cloudstream3.utils.AppUtils.parseJson
import android.util.Log
import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*
import kotlinx.coroutines.*

class Streamed() : MainAPI() {
    override var mainUrl = "https://mutstreams.pk"
    override var name = "Streamed"
    override val hasMainPage = true
    override var lang = "en"
    override val hasQuickSearch = true
    override val supportedTypes = setOf(TvType.Live)
    override val vpnStatus = VPNStatus.MightBeNeeded


    override val mainPage = mainPageOf(
        "live"              to "Live",
        "football"          to "Football",
        "fight"             to "Fight",
        "american-football" to "American Football",
        "basketball"        to "Basketball",
        "tennis"            to "Tennis",
        "hockey"            to "Hockey",
        "baseball"          to "Baseball",
        "darts"             to "Darts",
        "motor-sports"      to "Motor Sports",
        "golf"              to "Golf",
        "billiards"         to "Billiards",
        "afl"               to "AFL",
        "cricket"           to "Cricket",
        "rugby"             to "Rugby",
        "other"             to "Other"
    )


    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {

        val mapper  = jacksonObjectMapper().registerKotlinModule()
        val matches = mapper.readValue<List<Matches>>(app.get("$mainUrl/api/matches/live").text)

        val items = matches
            .filter { it.sources?.isNotEmpty() == true }
            .filter { request.data == "live" || it.category == request.data }
            .mapNotNull { match ->
                val title = match.title ?: return@mapNotNull null
                val firstSourceId =
                    match.sources?.firstOrNull()?.id ?: match.id ?: return@mapNotNull null
                val href = "$mainUrl/watch/${firstSourceId}"
                val posterUrl = fixUrlNull(match.poster)
                newLiveSearchResponse(title, href, TvType.Live) {
                    this.posterUrl = posterUrl
                    this.posterHeaders =
                        mapOf("User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:141.0) Gecko/20100101 Firefox/141.0")
                }
            }

        return newHomePageResponse(
            list = HomePageList(
                request.name,
                list = items,
                isHorizontalImages = true,
            ), hasNext = false
        )
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val mapper = jacksonObjectMapper().registerKotlinModule()

        val matches = mutableListOf<Matches>()
        val txt = app.get("$mainUrl/api/matches/live").text
        val list: List<Matches> = mapper.readValue(txt)
        matches.addAll(list)

        if (matches.isEmpty()) return emptyList()

        val unique = matches
            .associateBy { it.id ?: it.title ?: java.util.UUID.randomUUID().toString() }
            .values
            .toList()

        val q = query.lowercase().trim()
        val normalizedQuery = normalizeTurkish(q)

        val sorted = unique.sortedWith(compareByDescending<Matches> {
            val t = it.title?.lowercase() ?: ""
            when {
                t.startsWith(q) -> 2
                t.contains(q) -> 1
                else -> 0
            }
        }.thenBy { it.title ?: "" })

        val filtered = sorted.filter { match ->
            val titleNorm = normalizeTurkish(match.title ?: "")
            val sourceMatch = match.sources?.any { src ->
                normalizeTurkish(src.id ?: "").contains(normalizedQuery)
            } ?: false

            titleNorm.contains(normalizedQuery) || sourceMatch
        }

        if (filtered.isEmpty()) return emptyList()

        return filtered.mapNotNull { match ->
            val title = match.title ?: return@mapNotNull null
            val firstSourceId =
                match.sources?.firstOrNull()?.id ?: match.id ?: return@mapNotNull null
            val href = "$mainUrl/watch/${firstSourceId}"
            val posterUrl = fixUrlNull(match.poster)

            newLiveSearchResponse(title, href, TvType.Live) {
                this.posterUrl = posterUrl
                this.posterHeaders =
                    mapOf("User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:141.0) Gecko/20100101 Firefox/141.0")
            }
        }
    }

    private fun normalizeTurkish(s: String): String {
        var res = s.lowercase()
        val map = mapOf(
            'ç' to 'c',
            'ğ' to 'g',
            'ı' to 'i',
            'ö' to 'o',
            'ş' to 's',
            'ü' to 'u',
            'İ' to 'i'
        )
        map.forEach { (k, v) -> res = res.replace(k.toString(), v.toString()) }
        res = java.text.Normalizer.normalize(res, java.text.Normalizer.Form.NFD)
            .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
        return res.replace("[^a-z0-9 ]".toRegex(), "").trim()
    }

    override suspend fun quickSearch(query: String): List<SearchResponse> {
        return search(query)
    }

    override suspend fun load(url: String): LoadResponse? {
        val sourceId = url.substringAfterLast("/")

        val mapper = jacksonObjectMapper().registerKotlinModule()
        val txt = app.get("$mainUrl/api/matches/live").text
        val matches: List<Matches> = mapper.readValue(txt)

        val match = matches.find { match ->
            match.sources?.any { it.id == sourceId } == true || match.id == sourceId
        } ?: return null

        val title = match.title ?: "Bilinmeyen Başlık"

        val posterUrl = fixUrlNull(match.poster)

        val description = match.date?.let { dateTimestamp ->
            val currentTime = System.currentTimeMillis()
            val matchTime = if (dateTimestamp > 1000000000000L) {
                dateTimestamp
            } else {
                dateTimestamp * 1000
            }

            when {
                matchTime > currentTime -> {
                    val remainingTimeMs = matchTime - currentTime
                    val remainingMinutes = remainingTimeMs / (1000 * 60)
                    val hours = remainingMinutes / 60
                    val minutes = remainingMinutes % 60

                    when {
                        hours > 24 -> {
                            val days = hours / 24
                            val remainingHours = hours % 24
                            "Maça kalan süre: $days gün $remainingHours saat"
                        }

                        hours > 0 -> {
                            "Maça kalan süre: $hours saat $minutes dakika"
                        }

                        minutes > 0 -> {
                            "Maça kalan süre: $minutes dakika"
                        }

                        else -> {
                            "Maç yakında başlayacak"
                        }
                    }
                }

                else -> {
                    "Maç şu anda canlı veya tamamlandı - Bağlantı bulunamazsa basılıp tutup bağlantıları yenilemeyi deneyebilirsiniz."
                }
            }
        } ?: "Maç zamanı bilgisi bulunamadı"

        val tags = match.category?.let { listOf(it) } ?: emptyList()

        val sourcesCount = match.sources?.size ?: 0
        val finalDescription = if (sourcesCount > 1) {
            "$description\n\nMevcut kaynak sayısı: $sourcesCount"
        } else {
            description
        }

        return newMovieLoadResponse(title, url, TvType.Live, url) {
            this.posterUrl = posterUrl
            this.posterHeaders =
                mapOf("User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:141.0) Gecko/20100101 Firefox/141.0")
            this.plot = finalDescription
            this.tags = tags
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {

        val sourceId = data.substringAfterLast("/")

        Log.d("Streamed", sourceId)
        val mapper = jacksonObjectMapper().registerKotlinModule()

        try {
            val apiUrl = "$mainUrl/api/matches/live"

            Log.d("Streamed", apiUrl)
            val response = app.get(apiUrl)
            val txt = response.text

            val matches: List<Matches> = mapper.readValue(txt)

            Log.d("Streamed", "${matches.size}")
            val match = matches.find { m ->
                val hasSourceId = m.sources?.any { it.id == sourceId } == true
                val isMatchId = m.id == sourceId
                hasSourceId || isMatchId
            }

            if (match == null) {
                Log.d("Streamed", sourceId)
                return@withContext false
            }

            Log.d("Streamed", "${match.title} ${match.sources?.size ?: 0}")

            val kingdomeFound = loadKingdome(match.title.orEmpty(), callback)
            val matchliFound  = loadMatchli(match.title.orEmpty(), callback)

            val streams = match.sources.orEmpty().flatMap { source ->
                val sType = source.source ?: return@flatMap emptyList<Stream>()
                val sId   = source.id ?: return@flatMap emptyList<Stream>()

                try {
                    mapper.readValue<List<Stream>>(app.get("$mainUrl/api/stream/$sType/$sId").text)
                } catch (e: Exception) {
                    Log.e("Streamed", "$sType/$sId ${e.message}")
                    emptyList<Stream>()
                }
            }

            var found     = kingdomeFound || matchliFound
            var webFound  = false
            val nameCount = mutableMapOf<String, Int>()

            streams.sortedByDescending { it.viewers ?: 0 }.distinctBy { it.embedUrl }.forEach { stream ->
                val embedUrl = stream.embedUrl ?: return@forEach

                try {
                    val embedHost = java.net.URI(embedUrl).let { "${it.scheme}://${it.host}" }
                    val embedder  = Embedder()
                    val isWebView = embedHost != embedder.mainUrl
                    if (isWebView && webFound) return@forEach

                    val extractor = if (!isWebView) embedder else object : EmbedStreams() {
                        override val mainUrl = embedHost
                    }

                    val links = mutableListOf<ExtractorLink>()
                    extractor.getUrl(embedUrl, "$mainUrl/", subtitleCallback) { links.add(it) }

                    val baseName = listOfNotNull(stream.source?.uppercase(), stream.label, stream.language)
                        .filter { it.isNotBlank() }
                        .joinToString(" - ")

                    if (isWebView && links.isNotEmpty()) webFound = true

                    links.forEach { link ->
                        found = true
                        val count = (nameCount[baseName] ?: 0) + 1
                        nameCount[baseName] = count
                        val linkName = if (count > 1) "$baseName ($count)" else baseName
                        callback.invoke(newExtractorLink(
                            source = name,
                            name   = linkName,
                            url    = link.url,
                            type   = link.type
                        ) {
                            this.quality = link.quality
                            this.referer = link.referer
                            this.headers = link.headers
                        })
                    }
                } catch (e: Exception) {
                    Log.e("Streamed", "$embedUrl ${e.message}")
                }
            }

            return@withContext found
        } catch (e: Exception) {
            Log.e("Streamed", "${e.message}")
            return@withContext false
        }
    }



    private suspend fun loadKingdome(title: String, callback: (ExtractorLink) -> Unit): Boolean {
        return try {
            val wanted    = normalizeTurkish(title)
            val event     = app.get("https://kingdome.info/api/matches").parsedSafe<Array<KingdomeCategory>>()
                ?.flatMap { it.matches.orEmpty() }
                ?.find { normalizeTurkish(it.match.orEmpty()) == wanted }
                ?: return false
            val channel   = event.url?.substringAfterLast("/") ?: return false
            val streamUrl = "https://dovomin.cyou/$channel?x=.m3u8"

            callback.invoke(newExtractorLink(
                source = name,
                name   = "Kingdome",
                url    = streamUrl,
                type   = ExtractorLinkType.M3U8
            ) {
                this.referer = "https://kingdome.top/"
            })
            true
        } catch (e: Exception) {
            Log.e("Streamed", "Kingdome ${e.message}")
            false
        }
    }

    private suspend fun loadMatchli(title: String, callback: (ExtractorLink) -> Unit): Boolean {
        return try {
            val slug      = title.lowercase().replace("&", "and").replace(Regex("[^a-z0-9]+"), "-").trim('-')
            val path      = app.get("https://streampk.net/").document
                .selectFirst("a[href$=/$slug-live-stream]")?.attr("href") ?: return false
            val player    = Regex("""https://soccerstreamlinks\.st/player\.php/[a-z0-9-]+""")
                .find(app.get("https://streampk.net$path").text)?.value ?: return false
            val channel   = app.get("$player?_player_data=1", referer = player).parsedSafe<PlayerData>()?.u ?: return false
            val id        = channel.substringAfter("id=", "").ifEmpty { return false }
            val embed     = app.get("https://s3.vertex.st/api/player.php?id=$id", referer = channel)
                .parsedSafe<PlayerUrl>()?.url ?: return false
            val source    = Regex("\"src\":\"(https:[^\"]+)\"")
                .find(app.get(embed, referer = "https://s3.vertex.st/").text)?.groupValues?.get(1) ?: return false
            val streamUrl = parseJson<String>("\"$source\"")

            callback.invoke(newExtractorLink(
                source = name,
                name   = "Matchli",
                url    = streamUrl,
                type   = ExtractorLinkType.M3U8
            ) {
                this.referer = "https://matchli.st/"
                this.headers = mapOf("Origin" to "https://matchli.st")
            })
            true
        } catch (e: Exception) {
            Log.e("Streamed", "Matchli ${e.message}")
            false
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class PlayerData(
        @JsonProperty("u") val u: String?
    )

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class PlayerUrl(
        @JsonProperty("url") val url: String?
    )

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class KingdomeCategory(
        @JsonProperty("matches") val matches: List<KingdomeMatch>?
    )

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class KingdomeMatch(
        @JsonProperty("match") val match: String?,
        @JsonProperty("url") val url: String?
    )

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class Matches(
        @JsonProperty("id") val id: String?,
        @JsonProperty("title") val title: String?,
        @JsonProperty("category") val category: String?,
        @JsonProperty("date") val date: Long?,
        @JsonProperty("popular") val popular: Boolean?,
        @JsonProperty("sources") val sources: List<Sources>?,
        @JsonProperty("poster") val poster: String?
    )

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class Sources(
        @JsonProperty("id") val id: String?,
        @JsonProperty("source") val source: String?,
    )

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class Stream(
        @JsonProperty("id") val id: String?,
        @JsonProperty("streamNo") val streamNo: Int?,
        @JsonProperty("language") val language: String?,
        @JsonProperty("embedUrl") val embedUrl: String?,
        @JsonProperty("source") val source: String?,
        @JsonProperty("hd") val hd: Boolean?,
        @JsonProperty("viewers") val viewers: Int?,
        @JsonProperty("label") val label: String?
    )
}