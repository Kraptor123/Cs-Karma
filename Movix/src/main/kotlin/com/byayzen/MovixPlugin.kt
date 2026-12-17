package com.byayzen

import android.content.Context
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin

@CloudstreamPlugin
class MovixPlugin: Plugin() {
    override fun load(context: Context) {
        registerMainAPI(Movix())
        this.openSettings = { ctx ->
            try {
                MovixSettings.showSettingsDialog(ctx, this.resources)
            } catch (_: Exception) {}
        }
        registerExtractorAPI(BlinkFluxExtractor())
        registerExtractorAPI(Uqload())
        registerExtractorAPI(UqloadIo())
        registerExtractorAPI(DoodStream())
        registerExtractorAPI(Vide0Net())
        registerExtractorAPI(DoodDoply())
        registerExtractorAPI(GhBrisk())
        registerExtractorAPI(VidHidePro())
        registerExtractorAPI(RyderJet())
        registerExtractorAPI(LuluVdo())
        registerExtractorAPI(VtbeTo())
        registerExtractorAPI(SaveFiles())
        registerExtractorAPI(DhcPlay())
        registerExtractorAPI(FileLionsLive())
        registerExtractorAPI(FileLionsOnline())
        registerExtractorAPI(FileLionsTo())
        registerExtractorAPI(KinogerBe())
        registerExtractorAPI(VidHideHub())
        registerExtractorAPI(VidHideVip())
        registerExtractorAPI(VidHidePre())
        registerExtractorAPI(SmoothPre())
        registerExtractorAPI(DhtPre())
        registerExtractorAPI(PeytonePre())
        registerExtractorAPI(MovearnPre())
        registerExtractorAPI(Dintezuvio())
        registerExtractorAPI(Vidzy())
        registerExtractorAPI(Coflix())
        registerExtractorAPI(VeevToExtractor())
        registerExtractorAPI(Embedseek())
        registerExtractorAPI(Ralphy())
        registerExtractorAPI(Uqloadcx())
        registerExtractorAPI(GoodStream())
        registerExtractorAPI(Lukefirst())
        registerExtractorAPI(Bysebuho())
        registerExtractorAPI(BllEmbedseek())
        registerExtractorAPI(Playmogo())
        registerExtractorAPI(Uqloadto())
        registerExtractorAPI(Vidaraa())
        registerExtractorAPI(VidaraTo())
        registerExtractorAPI(AllisonArgue())
        registerExtractorAPI(Bryantenunder())
        registerExtractorAPI(SendvidExtractor())
        registerExtractorAPI(MailRu())
        registerExtractorAPI(Morencius())
        registerExtractorAPI(Serix())
        registerExtractorAPI(Flemmix())
        registerExtractorAPI(Pamelachangemission())
        registerExtractorAPI(Doremifasol())
        registerExtractorAPI(MarcusP2P())
        registerExtractorAPI(Dismoiceline())
        registerExtractorAPI(Neocine())
        registerExtractorAPI(Johnbeyondnation())
        registerExtractorAPI(Uqloadvc())
        registerExtractorAPI(Ansembed())
        registerExtractorAPI(Kaydendown())
        registerExtractorAPI(Teresapoliticallearn())
    }
}
