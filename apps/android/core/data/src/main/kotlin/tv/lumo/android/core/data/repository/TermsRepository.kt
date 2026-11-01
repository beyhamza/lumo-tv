package tv.lumo.android.core.data.repository

import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import tv.lumo.android.core.data.LumoError
import tv.lumo.android.core.data.LumoResult
import tv.lumo.android.core.data.internal.ApiCaller
import tv.lumo.android.core.data.map
import tv.lumo.android.network.generated.api.LegalApi
import tv.lumo.android.network.generated.model.AcceptTermsRequest
import tv.lumo.android.network.generated.model.ErrorCode
import tv.lumo.android.network.generated.model.LegalDocumentType
import tv.lumo.android.network.generated.model.TermsAcceptanceStatus

/**
 * The terms of use, as far as this application deals with them (ADR 0016).
 *
 * Only identifiers: the text is read on the website, where it is rendered. Whether
 * to invite an account is the server's answer, never worked out here.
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

    /** The version this account is invited to accept, or a success holding null when none is. */
    suspend fun versionToAccept(): LumoResult<UUID?> =
        calls.call { legal.getTermsAcceptance() }.map { it.versionToAccept() }

    /** @return what is left to accept afterwards, by the same reading as [versionToAccept]. */
    suspend fun accept(versionId: UUID): LumoResult<UUID?> =
        calls.call { legal.acceptTerms(AcceptTermsRequest(versionId)) }.map { it.versionToAccept() }

    private fun TermsAcceptanceStatus.versionToAccept(): UUID? =
        if (acceptanceRequired) currentVersionId else null
}
