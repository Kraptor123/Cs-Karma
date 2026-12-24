package com.byayzen

import android.annotation.SuppressLint
import android.app.Dialog
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import com.lagradost.cloudstream3.CommonActivity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import com.cskarma.ortak.extractor.*
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.base64Decode
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.INFER_TYPE
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.newExtractorLink
import org.json.JSONObject

class Tubeless : Voe() {
    override val name = "Tubeless"
    override val mainUrl = "https://tubelessceliolymph.com"
}

class Simpulumlamerop : Voe() {
    override val name = "Simplum"
    override var mainUrl = "https://simpulumlamerop.com"
}

class Urochsunloath : Voe() {
    override val name = "Uroch"
    override var mainUrl = "https://urochsunloath.com"
}

class NathanFromSubject : Voe() {
    override val mainUrl = "https://nathanfromsubject.com"
}

class Yipsu : Voe() {
    override val name = "Yipsu"
    override var mainUrl = "https://yip.su"
}

class MetaGnathTuggers : Voe() {
    override val name = "Metagnath"
    override val mainUrl = "https://metagnathtuggers.com"
}

class Voe1 : Voe() {
    override val mainUrl = "https://donaldlineelse.com"
}

class CrystalTreatmentEast : Voe() {
    override val name = "CrystalTreatment"
    override val mainUrl = "https://crystaltreatmenteast.com"
}

/** Cookie from the last "confirm you're human" page the user answered, shared by every Voe host, kept 24 h. */
private const val VOE_COOKIE_TTL = 24 * 60 * 60 * 1000L

private fun voePrefs() = CommonActivity.activity?.getSharedPreferences("gnula_voe", 0)

private var voeCookie: String?
    get() = voePrefs()?.takeIf { System.currentTimeMillis() - it.getLong("at", 0L) < VOE_COOKIE_TTL }
        ?.getString("cookie", null)
    set(value) {
        voePrefs()?.edit()?.putString("cookie", value)?.putLong("at", System.currentTimeMillis())?.apply()
    }

/** Shows [url] on screen and returns the first m3u8 its player asks for, with that request's headers. */
@SuppressLint("SetJavaScriptEnabled")
private suspend fun playInVisibleWebView(url: String, referer: String?): Pair<String, Map<String, String>>? {
    val activity = CommonActivity.activity ?: return null
    val result = CompletableDeferred<Pair<String, Map<String, String>>?>()
    var dialog: Dialog? = null
    var web: WebView? = null
    return try {
        withContext(Dispatchers.Main) {
            web = WebView(activity).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                        val found = request.url.toString()
                        if (found.contains(".m3u8")) result.complete(found to request.requestHeaders.toMap())
                        return null
                    }
                }
                loadUrl(url, referer?.let { mapOf("Referer" to it) } ?: emptyMap())
            }
            dialog = Dialog(activity, android.R.style.Theme_DeviceDefault_NoActionBar).apply {
                setContentView(web!!)
                setOnDismissListener { result.complete(null) }
                show()
            }
        }
        withTimeoutOrNull(90_000L) { result.await() }
    } finally {
        withContext(NonCancellable + Dispatchers.Main) {
            val cookies = CookieManager.getInstance()
            val ok = result.isCompleted && runCatching { result.getCompleted() }.getOrNull() != null
            if (ok) {
                // The verification is kept as the browser's cookie; the next Voe request sends it.
                voeCookie = listOfNotNull(web?.url?.let { cookies.getCookie(it) }, cookies.getCookie("https://voe.sx/"))
                    .filter { it.isNotBlank() }.joinToString("; ").ifEmpty { null }
            }
            dialog?.dismiss()
            web?.destroy()
        }
    }
}

open class Voe : ExtractorApi() {
    override val name = "Voe"
    override val mainUrl = "https://voe.sx"
    override val requiresReferer = true
    private val redirectRegex = Regex("""window\.location\.href\s*=\s*'([^']+)'""")

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        var currentUrl = url
        // The cookie was issued to the WebView, so it is sent with the WebView's User-Agent.
        val cookieHeader = voeCookie?.let { cookie ->
            val agent = CommonActivity.activity?.let { WebSettings.getDefaultUserAgent(it) }
            listOfNotNull("Cookie" to cookie, agent?.let { "User-Agent" to it }).toMap()
        } ?: emptyMap()
        var res = app.get(currentUrl, referer = referer, headers = cookieHeader)
        val redirectMatch = redirectRegex.find(res.document.data())
        if (redirectMatch != null) {
            val redirectUrl = redirectMatch.groupValues[1]
            res = app.get(redirectUrl, referer = referer, headers = cookieHeader)
            currentUrl = redirectUrl
        }
        val encodedString = res.document.selectFirst("script[type=application/json]")?.data()?.trim()?.substringAfter("[\"")?.substringBeforeLast("\"]")
        if (encodedString == null) {
            // "Confirm you're human" page: the user answers it in a visible WebView.
            val (video, headers) = playInVisibleWebView(currentUrl, referer) ?: return
            callback.invoke(
                newExtractorLink(source = name, name = name, url = video, type = ExtractorLinkType.M3U8) {
                    this.referer = headers["Referer"] ?: currentUrl
                    this.headers = headers
                }
            )
            return
        }

        val json = decryptF7(encodedString)
        val m3u8 = json.optString("source")
        val mp4 = json.optString("direct_access_url")

        if (m3u8.isNotEmpty()) {
            // The master is passed whole: Voe serves audio as a separate rendition,
            // splitting it into variant urls plays without sound.
            callback.invoke(
                newExtractorLink(source = name, name = name, url = m3u8, type = ExtractorLinkType.M3U8) {
                    this.referer = "$mainUrl/"
                    this.headers = mapOf("Origin" to mainUrl)
                }
            )
        }
        if (mp4.isNotEmpty()) {
            callback.invoke(
                newExtractorLink(
                    source = "$name MP4",
                    name = "$name MP4",
                    url = mp4,
                    type = INFER_TYPE
                ) {
                    this.referer = currentUrl
                    this.quality = Qualities.Unknown.value
                }
            )
        }
    }

    private fun decryptF7(p8: String): JSONObject {
        return try {
            val vF = rot13(p8)
            val vF2 = replacePatterns(vF)
            val vF3 = removeUnderscores(vF2)
            val vF4 = base64Decode(vF3)
            val vF5 = charShift(vF4, 3)
            val vF6 = reverse(vF5)
            val vAtob = base64Decode(vF6)

            JSONObject(vAtob)
        } catch (e: Exception) {
            JSONObject()
        }
    }

    private fun rot13(input: String): String {
        return input.map { c ->
            when (c) {
                in 'A'..'Z' -> ((c - 'A' + 13) % 26 + 'A'.code).toChar()
                in 'a'..'z' -> ((c - 'a' + 13) % 26 + 'a'.code).toChar()
                else -> c
            }
        }.joinToString("")
    }

    private fun replacePatterns(input: String): String {
        val patterns = listOf("@$", "^^", "~@", "%?", "*~", "!!", "#&")
        var result = input
        for (pattern in patterns) {
            result = result.replace(pattern, "_")
        }
        return result
    }

    private fun removeUnderscores(input: String): String = input.replace("_", "")

    private fun charShift(input: String, shift: Int): String {
        return input.map { (it.code - shift).toChar() }.joinToString("")
    }

    private fun reverse(input: String): String = input.reversed()
}

class GDTVid : VidStackExt() {
    override var name = "GDTVid"
    override var mainUrl = "https://gdtvid.p2pplay.pro"
}
