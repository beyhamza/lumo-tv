package tv.lumo.android.feature.auth

/** Where the terms of use are read: `https://lumo-tv.com/fr/terms` from the activation page's address. */
internal object TermsLink {

    private val ORIGIN = Regex("^https?://[^/\\s]+")

    /** @return null when the build value has no origin to build on: no link rather than a dead one. */
    fun urlOf(activationUrl: String, language: String?): String? {
        val origin = ORIGIN.find(activationUrl.trim())?.value ?: return null
        return "$origin/${if (language == "fr") "fr" else "en"}/terms"
    }
}
