package it.edicola

private val AD_DOMAINS = setOf(
    "doubleclick.net", "googlesyndication.com", "googleadservices.com", "google-analytics.com", "googletagmanager.com",
    "googletagservices.com", "adservice.google.com", "adservice.google.it", "amazon-adsystem.com", "adnxs.com", "criteo.com",
    "criteo.net", "taboola.com", "outbrain.com", "rubiconproject.com", "pubmatic.com", "openx.net", "casalemedia.com",
    "smartadserver.com", "adform.net", "teads.tv", "seedtag.com", "scorecardresearch.com", "quantserve.com", "hotjar.com",
    "chartbeat.com", "chartbeat.net", "moatads.com", "adsafeprotected.com", "doubleverify.com", "33across.com",
    "bidswitch.net", "mathtag.com", "adsrvr.org", "yieldlove.com", "indexww.com", "sharethrough.com", "triplelift.com",
    "smaato.net", "mgid.com", "revcontent.com", "onesignal.com", "connect.facebook.net", "ads-twitter.com",
    "clickiocdn.com", "clickio.com", "evolutionadv.it", "4strokemedia.com", "4wnet.com", "italiaonline-adv.it",
    "ligatus.com", "zemanta.com", "imrworldwide.com", "webtrekk.net", "permutive.com", "permutive.app",
)

fun isAdHost(host: String?): Boolean {
    var h = host?.lowercase() ?: return false
    while (true) {
        if (h in AD_DOMAINS) return true
        val dot = h.indexOf('.')
        if (dot < 0) return false
        h = h.substring(dot + 1)
    }
}
