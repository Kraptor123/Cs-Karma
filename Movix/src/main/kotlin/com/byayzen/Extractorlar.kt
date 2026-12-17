package com.byayzen

import android.util.Log
import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*
import com.lagradost.cloudstream3.network.*
import com.lagradost.cloudstream3.extractors.StreamWishExtractor
import com.lagradost.cloudstream3.extractors.VidStack
import com.lagradost.cloudstream3.utils.M3u8Helper.Companion.generateM3u8
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import android.util.Base64
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.extractors.FileMoon
import com.lagradost.cloudstream3.extractors.FilemoonV2
import com.lagradost.cloudstream3.extractors.LuluStream
import com.lagradost.cloudstream3.extractors.Vidmoly
import com.lagradost.cloudstream3.extractors.Voe
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import java.security.MessageDigest
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import com.lagradost.cloudstream3.newSubtitleFile
import com.lagradost.cloudstream3.utils.fixUrl
import com.lagradost.cloudstream3.utils.newExtractorLink
import okhttp3.MediaType.Companion.toMediaType
import com.cskarma.ortak.extractor.*


open class Vidaraa : ExtractorApi() {
    override var name = "Vidaraa"
    override var mainUrl = "https://vidaraa.cc"
    override val requiresReferer = true

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val filecode = url.substringAfterLast("/")
        val apiurl = "$mainUrl/api/stream"
        val payload = """{"filecode":"$filecode","device":"web"}"""

        Log.d("Vidaraa", "URL: $apiurl")
        val response = app.post(
            apiurl,
            requestBody = payload.toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()),
            headers = mapOf(
                "Referer" to url,
                "Origin" to mainUrl,
                "User-Agent" to USER_AGENT
            )
        )

        val resText = response.text
        Log.d("Vidaraa", "Res: $resText")
        val streamurl = JSONObject(resText).optString("streaming_url")

        if (streamurl.isNotBlank()) {
            val check = app.get(streamurl, referer = "$mainUrl/", timeout = 5)
            Log.d("Vidaraa", "Code: ${check.code}")
            if (check.code == 200) {
                callback(
                    newExtractorLink(
                        source = name,
                        name = name,
                        url = streamurl,
                        type = ExtractorLinkType.M3U8
                    ) {
                        this.referer = "$mainUrl/"
                    }
                )
            }
        }
    }
}

class VidaraTo : Vidaraa() {
    override var mainUrl = "https://vidara.to"
}

class AllisonArgue : Voe() {
    override var mainUrl = "https://allisonargueworker.com"
}

class Ralphy : Voe() {
    override var mainUrl = "https://ralphysuccessfull.org"
}

class Bryantenunder : Voe() {
    override var mainUrl = "https://bryantenunder.com"
}

class Johnbeyondnation : Voe() {
    override var mainUrl = "https://johnbeyondnation.com"
}

class Pamelachangemission : Voe() {
    override var mainUrl = "https://pamelachangemission.com"
}

class Teresapoliticallearn : Voe() {
    override var mainUrl = "https://teresapoliticallearn.com"
}

open class Uqload : ExtractorApi() {
    override var name = "Uqload"
    override var mainUrl = "https://uqload.is"
    override val requiresReferer = true

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        try {
            val embedResponse = app.get(
                url,
                referer = referer ?: mainUrl,
                headers = mapOf(
                    "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:151.0) Gecko/20100101 Firefox/151.0",
                    "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                    "Accept-Language" to "tr-TR,tr;q=0.9,en-US;q=0.8,en;q=0.7",
                    "Upgrade-Insecure-Requests" to "1"
                )
            )

            val responseText = embedResponse.text
            val cookies = embedResponse.cookies
            val cookieHeader = cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
            val unpacked = getAndUnpack(responseText)

            val m3u8Urls = Regex("""https?://[^\s"'<>\\]+\.m3u8[^\s"'<>\\]*""")
                .findAll(unpacked).map { it.value }.toList()
            val mp4Urls = Regex("""https?://[^\s"'<>\\]+\.mp4[^\s"'<>\\]*""")
                .findAll(unpacked).map { it.value }.toList()

            val videoUrl = m3u8Urls.firstOrNull() ?: mp4Urls.firstOrNull() ?: return

            val streamHeaders = buildMap {
                put(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:151.0) Gecko/20100101 Firefox/151.0"
                )
                put("Accept", "*/*")
                put("Accept-Language", "tr-TR,tr;q=0.9,en-US;q=0.8,en;q=0.7")
                put("Origin", mainUrl)
                put("Referer", "$mainUrl/")
                put("Sec-Fetch-Dest", "empty")
                put("Sec-Fetch-Mode", "cors")
                put("Sec-Fetch-Site", "same-site")
                if (cookieHeader.isNotEmpty()) put("Cookie", cookieHeader)
            }

            val isM3u8 = videoUrl.contains(".m3u8")
            callback.invoke(
                newExtractorLink(
                    source = this.name,
                    name = this.name,
                    url = videoUrl,
                    type = if (isM3u8) ExtractorLinkType.M3U8 else ExtractorLinkType.VIDEO
                ) {
                    this.referer = "$mainUrl/"
                    this.quality = if (isM3u8) Qualities.Unknown.value else 1080
                    this.headers = streamHeaders
                }
            )
        } catch (e: Exception) {
        }
    }
}

class UqloadIo : Uqload() {
    override var mainUrl = "https://uqload.io"
}

class Uqloadcx : Uqload() {
    override var mainUrl = "https://uqload.cx"
}

class Uqloadvc : Uqload() {
    override var mainUrl = "https://uqload.vc"
}

class Uqloadto : Uqload() {
    override var mainUrl = "https://uqload.to"
}

open class DoodStream : ExtractorApi() {
    override var name = "DoodStream"
    override var mainUrl = "https://myvidplay.com"
    override val requiresReferer = true

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val embedUrl = url.replace("doply.net", "myvidplay.com")
        val response = app.get(
            embedUrl,
            referer = mainUrl,
            headers = mapOf("User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:144.0) Gecko/20100101 Firefox/144.0")
        ).text

        val md5Match = Regex("/pass_md5/([^/]*)/([^/']*)").find(response)
        val (md5Url, expiry, token) = md5Match?.let {
            Triple(
                mainUrl + it.value,
                it.groupValues.getOrNull(1) ?: "",
                it.groupValues.getOrNull(2) ?: ""
            )
        } ?: Triple("", "", "")

        val md5Response = app.get(
            md5Url,
            referer = embedUrl,
            headers = mapOf("User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:144.0) Gecko/20100101 Firefox/144.0")
        ).text

        val baseLink = md5Response.trim()
        val directLink = if (token.isNotEmpty() && expiry.isNotEmpty()) {
            "$baseLink?token=$token&expiry=${expiry}000"
        } else {
            baseLink
        }

        callback.invoke(
            newExtractorLink(
                source = this.name, name = this.name, url = directLink, type = INFER_TYPE
            ) {
                this.referer = "https://myvidplay.com"
                this.quality = Qualities.Unknown.value
                this.headers =
                    mapOf("User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:144.0) Gecko/20100101 Firefox/144.0")
            })
    }
}

class Vide0Net : DoodStream() {
    override var mainUrl = "https://vide0.net"
}

class DoodDoply : DoodStream() {
    override var mainUrl = "https://doply.net"
}

class Playmogo : DoodStream() {
    override var mainUrl = "https://playmogo.com"
}

class GhBrisk : StreamWishExtractor() {
    override var mainUrl = "https://ghbrisk.com"
    override var name = "StreamWish"
}

open class VidHidePro : ExtractorApi() {
    override val name = "VidHidePro"
    override val mainUrl = "https://vidhidepro.com"
    override val requiresReferer = true

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val headers = mapOf(
            "Sec-Fetch-Dest" to "empty",
            "Sec-Fetch-Mode" to "cors",
            "Sec-Fetch-Site" to "cross-site",
            "Origin" to mainUrl,
            "User-Agent" to USER_AGENT
        )

        val embedUrl = getEmbedUrl(url)
        Log.d("vidhide", embedUrl)

        try {
            val response = app.get(embedUrl, referer = referer)
            Log.d("vidhide", "${response.code}|${response.text.length}")

            val responseText = response.text
            val packed = getPacked(responseText)
            val script = if (!packed.isNullOrEmpty()) {
                var result = getAndUnpack(responseText)
                if (result.contains("var links")) {
                    result = result.substringAfter("var links")
                }
                result
            } else {
                response.document.selectFirst("script:containsData(sources:)")?.data()
            }

            if (script == null) {
                return
            }

            Log.d("vidhide", script.length.toString())
            val regex = Regex(":\\s*\"(.*?m3u8.*?)\"")
            val matches = regex.findAll(script).toList()
            Log.d("vidhide", matches.size.toString())

            matches.forEach { m3u8Match ->
                val m3u8Url = fixUrl(m3u8Match.groupValues[1])
                Log.d("vidhide", m3u8Url)
                generateM3u8(
                    name,
                    m3u8Url,
                    referer = "$mainUrl/",
                    headers = headers
                ).forEach(callback)
            }
        } catch (e: Exception) {
            Log.d("Vidhide", e.message ?: "null")
        }
    }

    private fun getEmbedUrl(url: String): String {
        return when {
            url.contains("/d/") -> url.replace("/d/", "/v/")
            url.contains("/download/") -> url.replace("/download/", "/v/")
            url.contains("/file/") -> url.replace("/file/", "/v/")
            else -> url.replace("/f/", "/v/")
        }
    }
}

class RyderJet : VidHidePro() {
    override var mainUrl = "https://ryderjet.com"
}

class VtbeTo : VidHidePro() {
    override var mainUrl = "https://vtbe.to"
}

class SaveFiles : VidHidePro() {
    override var mainUrl = "https://savefiles.com"
}

class DhcPlay : VidHidePro() {
    override var mainUrl = "https://dhcplay.com"
}

class FileLionsLive : VidHidePro() {
    override var mainUrl = "https://filelions.live"
}

class FileLionsOnline : VidHidePro() {
    override var mainUrl = "https://filelions.online"
}

class FileLionsTo : VidHidePro() {
    override var mainUrl = "https://filelions.to"
}

class KinogerBe : VidHidePro() {
    override val mainUrl = "https://kinoger.be"
}

class VidHideHub : VidHidePro() {
    override val mainUrl = "https://vidhidehub.com"
}

class VidHideVip : VidHidePro() {
    override val mainUrl = "https://vidhidevip.com"
}

class VidHidePre : VidHidePro() {
    override val mainUrl = "https://vidhidepre.com"
}

class SmoothPre : VidHidePro() {
    override var mainUrl = "https://smoothpre.com"
}

class DhtPre : VidHidePro() {
    override var mainUrl = "https://dhtpre.com"
}

class PeytonePre : VidHidePro() {
    override var mainUrl = "https://peytonepre.com"
}

class MovearnPre : VidHidePro() {
    override var mainUrl = "https://movearnpre.com"
}

class Dintezuvio : VidHidePro() {
    override var mainUrl = "https://dintezuvio.com"
}

class Morencius : VidHidePro() {
    override var mainUrl = "https://morencius.com"
}

open class Vidzy : ExtractorApi() {
    override val name = "Vidzy"
    override val mainUrl = "https://vidzy.cc"
    override val requiresReferer = true

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val embedUrl = getEmbedUrl(url)
        val response = app.get(embedUrl, referer = referer)

        val targetScript = response.document.select("script").firstOrNull {
            it.data().contains("sources:") && it.data().contains("m3u8")
        }?.data() ?: return

        val encoded = Regex("""\}\)\("([A-Za-z0-9+/=]+)"\)""").findAll(targetScript)
            .firstOrNull()?.groupValues?.get(1) ?: return

        val hostname = Regex("""https?://([^/]+)""").find(embedUrl)?.groupValues?.get(1) ?: return
        var H = 0
        for (c in hostname) H = (H + c.code) and 0xFF

        val decoded = Base64.decode(encoded, Base64.DEFAULT)
        val reversed = decoded.reversedArray()
        val result = StringBuilder()
        for (i in reversed.indices) {
            val kk = (0x3d + i * 89 + H) and 0xFF
            result.append(((reversed[i].toInt() and 0xFF) xor kk).toChar())
        }

        val m3u8Url = result.toString()
        if (!m3u8Url.startsWith("http")) return

        callback(
            newExtractorLink(
                source = name,
                name = name,
                url = m3u8Url,
                type = ExtractorLinkType.M3U8
            ) {
                this.referer = "$mainUrl/"
                this.quality = Qualities.Unknown.value
                this.headers = mapOf(
                    "Sec-Fetch-Dest" to "empty",
                    "Sec-Fetch-Mode" to "cors",
                    "Sec-Fetch-Site" to "same-site",
                    "Origin" to mainUrl,
                    "User-Agent" to USER_AGENT
                )
            }
        )
    }

    private fun getEmbedUrl(url: String): String {
        val fileCode = Regex("""(?:/d/|/download/|/file/|/f/|/v/|/embed-)([a-z0-9]+)""").find(url)?.groupValues?.get(1) ?: return url
        return "$mainUrl/embed-$fileCode.html"
    }
}

open class VeevToExtractor : ExtractorApi() {

    override val name = "VeevTo"
    override val mainUrl = "https://veev.to"
    override val requiresReferer = false

    private fun jsInt(x: String): Int = x.toIntOrNull() ?: 0

    private fun veevDecode(encoded: String): String {
        return try {
            val result = mutableListOf<String>()
            val lut = mutableMapOf<Int, String>()
            var n = 256
            var c = encoded[0].toString()
            result.add(c)

            for (char in encoded.substring(1)) {
                val code = char.code
                val nc = if (code < 256) char.toString() else lut[code] ?: (c + c[0])
                result.add(nc)
                lut[n] = c + nc[0]
                n++
                c = nc
            }
            result.joinToString("")
        } catch (e: Exception) {
            encoded
        }
    }

    private fun buildArray(encoded: String): List<List<Int>> {
        val d = mutableListOf<List<Int>>()
        val chars = encoded.toCharArray().toMutableList()
        if (chars.isEmpty()) return d

        var count = jsInt(chars.removeAt(0).toString())
        while (count > 0) {
            val currentArray = mutableListOf<Int>()
            for (i in 0 until count) {
                if (chars.isEmpty()) break
                currentArray.add(0, jsInt(chars.removeAt(0).toString()))
            }
            d.add(currentArray)
            if (chars.isEmpty()) break
            count = jsInt(chars.removeAt(0).toString())
        }
        return d
    }

    private fun hexToString(hex: String): String {
        val cleanHex = hex.trim()
        val paddedHex = if (cleanHex.length % 2 != 0) "0$cleanHex" else cleanHex
        val bytes = paddedHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        return String(bytes, StandardCharsets.UTF_8)
    }

    private fun decodeUrl(encoded: String, tArray: List<Int>): String {
        var ds = encoded
        for (t in tArray) {
            if (t == 1) ds = ds.reversed()
            ds = hexToString(ds).replace("dXRmOA==", "")
        }
        return ds
    }

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        try {
            val initialResponse = app.get(url, referer = "$mainUrl/")
            val pageHtml = initialResponse.text
            val mediaId =
                initialResponse.url.split("/").lastOrNull { it.isNotEmpty() } ?: url.split("/")
                    .lastOrNull { it.isNotEmpty() } ?: ""

            val regex = Regex("""[\.\s'](?:fc|_vvto\[[^\]]*)(?:['\]]*)?\s*[:=]\s*['"]([^'"]+)""")
            val encodedStrings = regex.findAll(pageHtml).map { it.groupValues[1] }.toList()

            var ch: String? = null
            for (f in encodedStrings.reversed()) {
                val decoded = veevDecode(f)
                if (decoded != f) {
                    ch = decoded
                    break
                }
            }
            if (ch == null) return

            val tArrays = buildArray(ch)
            if (tArrays.isEmpty()) return

            val apiUrl = "$mainUrl/dl?op=player_api&cmd=gi&file_code=${
                URLEncoder.encode(
                    mediaId,
                    "UTF-8"
                )
            }&ch=${URLEncoder.encode(ch, "UTF-8")}&ie=1"
            val jsonResponse = JSONObject(app.get(apiUrl, referer = url).text)

            if (jsonResponse.optString("status") != "success") return
            val fileObj = jsonResponse.optJSONObject("file") ?: return
            if (fileObj.optString("file_status") != "OK") return

            val dvArray = fileObj.optJSONArray("dv") ?: return
            val tArray = tArrays[0]

            for (i in 0 until dvArray.length()) {
                val source = dvArray.getJSONObject(i)
                val encodedUrl = source.optString("s")
                if (encodedUrl.isNotEmpty()) {
                    val finalUrl = decodeUrl(veevDecode(encodedUrl), tArray)
                    if (finalUrl.startsWith("http")) {
                        Log.d(name, finalUrl)
                        callback.invoke(
                            newExtractorLink(
                                source = name,
                                name = name,
                                url = finalUrl,
                                type = ExtractorLinkType.VIDEO
                            ) {
                                this.referer = "$mainUrl/"
                            }
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(name, "${e.message}")
        }
    }
}


class GoodStream : ExtractorApi() {
    override var name = "GoodStream"
    override var mainUrl = "https://goodstream.one"
    override val requiresReferer = true

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val code = url.substringAfterLast("/")
        val post = "$mainUrl/dl"
        val ua = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:150.0) Gecko/20100101 Firefox/150.0"
        val lang = "tr-TR,tr;q=0.9,en-US;q=0.8,en;q=0.7"
        val res = app.post(
            post,
            data = mapOf(
                "op" to "embed",
                "file_code" to code,
                "auto" to "1",
                "referer" to ""
            ),
            headers = mapOf(
                "Referer" to url,
                "User-Agent" to ua,
                "Accept-Language" to lang
            )
        )

        val src = Regex("""file\s*:\s*"(.*?)"""").find(res.text)?.groupValues?.get(1) ?: return
        callback(
            newExtractorLink(
                source = name,
                name = name,
                url = src,
                type = ExtractorLinkType.M3U8
            ) {
                this.headers = mapOf(
                    "Referer" to "$mainUrl/",
                    "Origin" to mainUrl,
                    "User-Agent" to ua,
                    "Accept-Language" to lang,
                )
            }
        )
    }
}


class SendvidExtractor : ExtractorApi() {
    override val name = "Sendvid"
    override val mainUrl = "https://sendvid.com"
    override val requiresReferer = true

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val response = app.get(url, referer = referer)
        Log.d("Sendvid", "URL: $url | ResponseCode: ${response.code}")
        val responseText = response.text

        val videoUrl =
            Regex("""property="og:video"\s+content="(.*?)"""").find(responseText)?.groupValues?.get(1)
                ?: Regex("""<source\s+src="(.*?)"\s+type="video/mp4"""").find(responseText)?.groupValues?.get(1)
                ?: Regex("""var\s+video_source\s+=\s+"(.*?)"""").find(responseText)?.groupValues?.get(1)

        Log.d("Sendvid", "Video url: $videoUrl")

        videoUrl?.let { link ->
            callback.invoke(
                newExtractorLink(
                    source = this.name,
                    name = this.name,
                    url = link,
                    type = ExtractorLinkType.VIDEO
                ) {
                    headers = mutableMapOf("Referer" to url)
                    quality = getQualityFromName(link)
                }
            )
        }
    }
}


class Coflix : VidStackExt() {
    override var mainUrl = "https://coflix.upn.one"
}

class Serix : VidStackExt() {
    override var mainUrl = "https://serix.upns.live"
}

class Flemmix : VidStackExt() {
    override var mainUrl = "https://flemmix.upns.pro"
}

class Embedseek : VidStackExt() {
    override var mainUrl = "https://movix1.embedseek.com"
}

class Dismoiceline : VidStackExt() {
    override var mainUrl = "https://dismoiceline.uns.bio"
}

class Neocine : VidStackExt() {
    override var mainUrl = "https://neocine.embedseek.com"
}

class Doremifasol : VidStackExt() {
    override var mainUrl = "https://doremifasol.ezplayer.me"
}

class MarcusP2P : VidStackExt() {
    override var mainUrl = "https://marcus.p2pstream.vip"
}

class BllEmbedseek : VidStackExt() {
    override var mainUrl = "https://bll.embedseek.com"
}

class Lukefirst : FilemoonV2() {
    override var mainUrl = "https://lukefirst.lol"
}

class LuluVdo : LuluStream() {
    override var mainUrl = "https://luluvdo.com"
}

class Bysebuho : FilemoonV2() {
    override var mainUrl = "https://bysebuho.com"
}

class Kaydendown : FilemoonV2() {
    override var mainUrl = "https://kaydendown.lol"
}

class Ansembed : Vidmoly() {
    override var mainUrl = "https://ansembed.net"
}

private val mapper = jacksonObjectMapper()

open class MailRu : ExtractorApi() {
    override val name = "MailRu"
    override val mainUrl = "https://my.mail.ru"
    override val requiresReferer = false

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val initialreq = app.get(url)
        val responsetext = initialreq.text
        val videokey = initialreq.cookies["video_key"] ?: ""

        val metadataregex = """"metadataUrl"\s*:\s*"([^"]+)"""".toRegex()
        val metamatch = metadataregex.find(responsetext)
        val extractedmetapath = metamatch?.groupValues?.get(1) ?: return

        val fullmetaurl =
            if (extractedmetapath.startsWith("//")) "https:$extractedmetapath" else extractedmetapath

        val timestamp = System.currentTimeMillis()
        val finalajaxurl = if (fullmetaurl.contains("?")) {
            "$fullmetaurl&_=$timestamp&ajax_call=1&ext=1"
        } else {
            "$fullmetaurl?_=$timestamp&ajax_call=1&ext=1"
        }

        val outputrequest = app.get(
            finalajaxurl,
            headers = mapOf(
                "Accept" to "application/json, text/javascript, */*; q=0.01",
                "Referer" to url,
                "X-Requested-With" to "XMLHttpRequest",
                "Sec-GPC" to "1",
                "Sec-Fetch-Dest" to "empty",
                "Sec-Fetch-Mode" to "cors",
                "Sec-Fetch-Site" to "same-origin"
            ),
            cookies = mapOf("video_key" to videokey)
        )

        val videodata = try {
            mapper.readValue<MailRuData>(outputrequest.text)
        } catch (e: Exception) {
            null
        }

        videodata?.videos?.forEach { video ->
            val videourl = if (video.url.startsWith("//")) "https:${video.url}" else video.url

            callback.invoke(
                newExtractorLink(
                    source = this.name,
                    name = this.name,
                    url = videourl,
                ) {
                    this.headers = mapOf("Cookie" to "video_key=$videokey")
                    this.quality = getQualityFromName(video.key)
                }
            )
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class MailRuData(
        @JsonProperty("videos") val videos: List<MailRuVideoData>? = null
    )

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class MailRuVideoData(
        @JsonProperty("url") val url: String = "",
        @JsonProperty("key") val key: String = ""
    )
}







class BlinkFluxExtractor : ExtractorApi() {
    override val name            = "BlinkFlux"
    override val mainUrl         = "https://blinkflux.lol"
    override val requiresReferer = true

    private val apiKey       = "ff_5ae9661d6220e612a00645cb2889d6da5231504cbb68cc32214030b1a783e8e3"
    private val userAgent    = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:154.0) Gecko/20100101 Firefox/154.0"

    private val baseHeaders  = mapOf(
        "User-Agent"      to userAgent,
        "Accept"          to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        "Accept-Language" to "tr-TR,tr;q=0.9,en-US;q=0.8,en;q=0.7"
    )

    private val payloadRegex  = Regex("""ENCRYPTED_PAYLOAD\s*=\s*"([^"]+)"""")
    private val ivRegex       = Regex("""ENCRYPTED_IV\s*=\s*"([0-9a-fA-F]+)"""")
    private val subsUrlRegex  = Regex("""SUBS_URL\s*=\s*"([^"]+)"""")

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        Log.d("BlinkFlux", "$url")
        val fullUrl   = if (url.startsWith("http")) url else fixUrl(url)
        val docHeaders = if (referer.isNullOrEmpty()) baseHeaders else baseHeaders + ("Referer" to referer)

        val playerHtml = try {
            app.get(fullUrl, headers = docHeaders).text
        } catch (e: Exception) {
            Log.d("BlinkFlux", "${e.message}")
            return
        }

        val encryptedPayload = payloadRegex.find(playerHtml)?.groupValues?.get(1)
            ?.replace("\\/", "/")
        val encryptedIv = ivRegex.find(playerHtml)?.groupValues?.get(1)
        val subsRel    = subsUrlRegex.find(playerHtml)?.groupValues?.get(1)?.replace("\\/", "/")

        if (encryptedPayload == null || encryptedIv == null) {
            Log.d("BlinkFlux", "$fullUrl")
            return
        }
        Log.d("BlinkFlux", "$encryptedIv")

        val unlockUrl = "$mainUrl/api/v1/index.php?route=unlock&api_key=$apiKey"
        val jsonBody  = """{"token":"","payload":"$encryptedPayload","iv":"$encryptedIv"}"""
        val postHeaders = mapOf(
            "Content-Type" to "application/json",
            "User-Agent"   to userAgent,
            "Accept"       to "*/*",
            "Origin"       to mainUrl,
            "Referer"      to fullUrl
        )

        Log.d("BlinkFlux", "$unlockUrl")
        val unlockResp = try {
            app.post(
                unlockUrl,
                requestBody = jsonBody.toRequestBody("application/json".toMediaType()),
                headers    = postHeaders
            ).text
        } catch (e: Exception) {
            Log.d("BlinkFlux", "${e.message}")
            return
        }

        val unlockJson = JSONObject(unlockResp)
        val isSuccess = unlockJson.optBoolean("success", false)
        Log.d("BlinkFlux", "$isSuccess")
        if (!isSuccess) return

        val videoUrl = unlockJson.optString("url").ifEmpty {
            Log.d("BlinkFlux", unlockResp)
            return
        }
        val isM3u8 = videoUrl.contains(".m3u8")
        Log.d("BlinkFlux", "$videoUrl")

        callback.invoke(
            newExtractorLink(
                source  = name,
                name    = name,
                url     = videoUrl,
                type    = if (isM3u8) ExtractorLinkType.M3U8 else ExtractorLinkType.VIDEO
            ) {
                this.referer = "$mainUrl/"
                this.quality = Qualities.Unknown.value
                this.headers = mapOf(
                    "User-Agent" to userAgent,
                    "Referer"    to "$mainUrl/"
                )
            }
        )

        if (!subsRel.isNullOrEmpty()) {
            val subsUrl  = if (subsRel.startsWith("http")) subsRel else fixUrl(subsRel)
            Log.d("BlinkFlux", "$subsUrl")
            val subsResp = try {
                app.get(subsUrl, headers = baseHeaders).text
            } catch (e: Exception) {
                Log.d("BlinkFlux", "${e.message}")
                return
            }
            val subsJson = JSONObject(subsResp)
            val tracks   = subsJson.optJSONArray("tracks")
            if (tracks != null) {
                Log.d("BlinkFlux", "${tracks.length()}")
                for (i in 0 until tracks.length()) {
                    val t   = tracks.optJSONObject(i) ?: continue
                    val src = t.optString("src").ifEmpty { continue }
                    val lang = t.optString("srclang").ifEmpty { "und" }
                    Log.d("BlinkFlux", "$src")
                    subtitleCallback.invoke(newSubtitleFile(lang, src))
                }
            }
        }
    }
}
