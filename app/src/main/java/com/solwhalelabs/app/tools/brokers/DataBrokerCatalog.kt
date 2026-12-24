package com.solwhalelabs.app.tools.brokers

import android.content.Context

data class DataBrokerEntry(
    val id: String,
    val name: String,
    val region: String,
    val optOutUrl: String,
    val privacyEmail: String,
    val summary: String,
)

enum class ErasureRegime(val label: String) {
    UK_GDPR("UK GDPR (Article 17)"),
    EU_GDPR("EU GDPR (Article 17)"),
}

interface BrokerChecklistKv {
    fun getCompletedIds(): Set<String>
    fun setCompletedIds(ids: Set<String>)
    fun clear()
}

private class PrefsBrokerChecklistKv(context: Context) : BrokerChecklistKv {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    override fun getCompletedIds(): Set<String> = prefs.getStringSet(KEY_DONE, emptySet())?.toSet() ?: emptySet()
    override fun setCompletedIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_DONE, ids).apply()
    }
    override fun clear() {
        prefs.edit().clear().apply()
    }
    companion object {
        private const val PREFS_NAME = "solwhale_broker_checklist"
        private const val KEY_DONE = "completed_ids"
    }
}

class DataBrokerChecklistStore(private val kv: BrokerChecklistKv) {
    constructor(context: Context) : this(PrefsBrokerChecklistKv(context))

    fun completedIds(): Set<String> = kv.getCompletedIds()

    fun toggle(brokerId: String): Set<String> {
        val next = kv.getCompletedIds().toMutableSet()
        if (!next.add(brokerId)) next.remove(brokerId)
        kv.setCompletedIds(next)
        return next
    }

    fun clear() = kv.clear()
}

object DataBrokerCatalog {
    val brokers: List<DataBrokerEntry> = listOf(
        DataBrokerEntry("192", "192.com", "UK", "https://www.192.com/misc/c01/", "privacy@192.com", "UK electoral roll & address directory"),
        DataBrokerEntry("spokeo", "Spokeo", "US / Global", "https://www.spokeo.com/optout", "privacy@spokeo.com", "People-search aggregator & phone lookup"),
        DataBrokerEntry("whitepages", "Whitepages", "US / Global", "https://www.whitepages.com/suppression-requests", "privacy@whitepages.com", "Contact & address directory"),
        DataBrokerEntry("beenverified", "BeenVerified", "US / Global", "https://www.beenverified.com/app/optout/search", "privacy@beenverified.com", "Background & contact profile broker"),
        DataBrokerEntry("peoplefinders", "PeopleFinders", "US / Global", "https://www.peoplefinders.com/opt-out", "privacy@peoplefinders.com", "People-search & address history"),
        DataBrokerEntry("radaris", "Radaris", "Global", "https://radaris.com/control/privacy", "privacy@radaris.com", "Aggregated profile & phone records"),
        DataBrokerEntry("truepeoplesearch", "TruePeopleSearch", "US", "https://www.truepeoplesearch.com/removal", "privacy@truepeoplesearch.com", "Directory of addresses & relatives"),
        DataBrokerEntry("intelius", "Intelius", "US", "https://www.intelius.com/opt-out/submit/", "privacy@intelius.com", "People-search & background records"),
        DataBrokerEntry("zoominfo", "ZoomInfo", "Global", "https://privacyrequest.zoominfo.com/remove/verify", "privacy@zoominfo.com", "B2B contact & work-email database"),
        DataBrokerEntry("acxiom", "Acxiom", "UK / US / EU", "https://www.acxiom.com/about-us/privacy/us-opt-out/", "privacy@acxiom.com", "Marketing data broker & audience segments"),
        DataBrokerEntry("lexisnexis", "LexisNexis", "Global", "https://optout.lexisnexis.com/", "privacy.information@lexisnexis.com", "Identity & records aggregator"),
        DataBrokerEntry("peekyou", "PeekYou", "Global", "https://www.peekyou.com/about/contact/optout/", "privacy@peekyou.com", "Social profile & web-mention indexer"),
    )

    fun buildErasureTemplate(
        regime: ErasureRegime,
        brokerName: String,
        fullName: String,
        email: String,
        postcodeOrCity: String = "",
    ): Pair<String, String> {
        val law = when (regime) {
            ErasureRegime.UK_GDPR -> "Article 17 of the UK GDPR and the Data Protection Act 2018"
            ErasureRegime.EU_GDPR -> "Article 17 of the EU General Data Protection Regulation (GDPR)"
        }
        val nameLine = fullName.trim().ifBlank { "[Your Name]" }
        val emailLine = email.trim().ifBlank { "[Your Email]" }
        val locLine = postcodeOrCity.trim().takeIf { it.isNotEmpty() }?.let { "\nCity / Postcode: $it" }.orEmpty()
        val subject = "Formal Request for Erasure under ${regime.label} — $nameLine"
        val body = buildString {
            append("Dear $brokerName Privacy Team,\n\n")
            append("I am exercising my right to erasure under $law. ")
            append("Please permanently delete all personal data you hold, index, or sell about me, ")
            append("and suppress my details from future collection or republication.\n\n")
            append("Identifiers to locate and erase my record:\n")
            append("Name: $nameLine\n")
            append("Email: $emailLine$locLine\n\n")
            append("Please confirm in writing within one calendar month that my data has been erased.\n\n")
            append("Regards,\n$nameLine")
        }
        return subject to body
    }
}
