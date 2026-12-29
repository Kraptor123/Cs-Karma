package com.kraptor

import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.network.WebViewResolver
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.newExtractorLink
import okhttp3.Request

open class EmbedStreams : ExtractorApi() {
    override val name = "EmbedStreams"
    override val mainUrl = "https://streamer.st"
    override val requiresReferer = true

    companion object {
        private const val PLAYER_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0.7103.48 Safari/537.36"

        private val DROPPED_HEADERS = setOf(
            "host", "connection", "content-length", "accept-encoding", "range"
        )

        private val MANIFEST_REGEX = Regex("""\.m3u8|\.mpd""")

        private val PLAY_SCRIPT = """
            (function() {
                try {
                    if (typeof jwplayer !== 'undefined') {
                        try { jwplayer().play(true); } catch (e) {}
                    }
                    if (window.player && typeof window.player.play === 'function') {
                        try { window.player.play(); } catch (e) {}
                    }
                    var playButton = document.querySelector('.jw-icon-display, .jw-display-icon-container');
                    if (playButton) { playButton.click(); }
                    document.querySelectorAll('video').forEach(function(v) {
                        try { v.muted = true; v.play(); } catch (e) {}
                    });
                    var unmuteBtn = document.querySelector('button.unmute, #UnMutePlayer button, .player-poster, [data-player] button');
                    if (unmuteBtn) { unmuteBtn.click(); }
                } catch (e) {}
            })();
        """.trimIndent()
    }

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val resolver = WebViewResolver(
            interceptUrl = MANIFEST_REGEX,
            additionalUrls = listOf(MANIFEST_REGEX),
            userAgent = PLAYER_USER_AGENT,
            useOkhttp = false,
            script = PLAY_SCRIPT,
            timeout = 20_000L
        )

        val (intercepted, additional) = resolver.resolveUsingWebView(
            url = url,
            referer = referer ?: mainUrl
        )

        val request = intercepted
            ?: additional.firstOrNull { MANIFEST_REGEX.containsMatchIn(it.url.toString()) }
            ?: return

        processVideoUrl(request, callback)
    }

    private suspend fun processVideoUrl(
        request: Request,
        callback: (ExtractorLink) -> Unit
    ) {
        val videoUrl = request.url.toString()

        val linkType = if (videoUrl.contains(".mpd", ignoreCase = true)) {
            ExtractorLinkType.DASH
        } else {
            ExtractorLinkType.M3U8
        }

        callback.invoke(newExtractorLink(
            source = name,
            name = name,
            url = videoUrl,
            type = linkType
        ) {
            this.quality = Qualities.Unknown.value
            this.referer = "$mainUrl/"
            this.headers = buildPlaybackHeaders(request)
        })
    }

    private fun buildPlaybackHeaders(request: Request): Map<String, String> {
        val headers = java.util.TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER)

        headers["Referer"] = "$mainUrl/"
        headers["Origin"] = mainUrl

        request.headers.forEach { (key, value) ->
            if (key.lowercase() !in DROPPED_HEADERS && value.isNotBlank()) {
                headers[key] = value
            }
        }

        headers["User-Agent"] = PLAYER_USER_AGENT

        return headers
    }
}

open class Embedder : ExtractorApi() {
    override val name            = "Embedder"
    override val mainUrl         = "https://embedder.st"
    override val requiresReferer = false

    data class Playback(
        @JsonProperty("url") val url: String?
    )

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val path     = url.substringAfter("/embed/", "").ifEmpty { return }
        val playback = app.get("$mainUrl/playback/$path", referer = url).parsedSafe<Playback>()?.url ?: return

        callback.invoke(newExtractorLink(
            source = name,
            name   = "$name ${path.substringBefore("/")} ${path.substringAfterLast("/")}",
            url    = "$mainUrl$playback",
            type   = ExtractorLinkType.M3U8
        ) {
            this.quality = Qualities.Unknown.value
            this.referer = "$mainUrl/"
        })
    }
}
