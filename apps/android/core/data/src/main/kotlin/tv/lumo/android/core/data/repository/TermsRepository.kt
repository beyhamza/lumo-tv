package tv.lumo.android.core.data.repository

import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import tv.lumo.android.core.data.LumoError
import tv.lumo.android.core.data.LumoResult
import tv.lumo.android.core.data.internal.ApiCaller
import tv.lumo.android.network.generated.api.LegalApi
import tv.lumo.android.network.generated.model.ErrorCode
import tv.lumo.android.network.generated.model.LegalDocumentType

/**
 * The terms of use, as far as creating an account needs them (ADR 0016).
 *
 * Only the identifier of the version in force: the text is read on the website,
 * where it is rendered. Accepting a later version from this application is not
 * done yet (`docs/backlog/sprint-16-bis.md`, S16B-09).
 */
@Singleton
class TermsRepository @Inject internal constructor(
    private val legal: LegalApi,
    private val calls: ApiCaller,
) {

    /** The version to accept, or a success holding null when no terms have been published. */
    suspend fun versionInForce(): LumoResult<UUID?> {
        val result = calls.call { legal.getPublishedLegalDocument(LegalDocumentType.TERMS_OF_USE) }
        return when (result) {
            is LumoResult.Success -> LumoResult.Success(result.value.id)
            is LumoResult.Failure -> {
                val error = result.error
                if (error is LumoError.Api && error.code == ErrorCode.LEGAL_DOCUMENT_NOT_PUBLISHED) {
                    LumoResult.Success(null)
                } else {
                    result
                }
            }
        }
    }
}
