// ! Bu araç @byayzen tarafından | @CS-Karma için yazılmıştır.
package com.byayzen

import com.cskarma.ortak.extractor.*
import com.lagradost.cloudstream3.extractors.OkRuSSL
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin

@CloudstreamPlugin
class DoramasLatinoXPlugin: Plugin() {
    override fun load() {
        registerMainAPI(DoramasLatinoX())
        registerExtractorAPI(DoramasLatinoXExtractor())
        registerExtractorAPI(OkRuSSL())
        registerExtractorAPI(AbyssExtractor())
        registerExtractorAPI(PlayerAbyss())
    }
}