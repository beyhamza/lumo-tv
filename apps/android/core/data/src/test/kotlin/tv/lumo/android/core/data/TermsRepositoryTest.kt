package tv.lumo.android.core.data

import com.google.common.truth.Truth.assertThat
import java.util.UUID
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import tv.lumo.android.core.data.internal.ApiCaller
import tv.lumo.android.core.data.internal.ProblemReader
import tv.lumo.android.core.data.repository.TermsRepository
import tv.lumo.android.network.generated.api.LegalApi
import tv.lumo.android.network.generated.infrastructure.Serializer
import tv.lumo.android.network.generated.model.ErrorCode

/** The terms of use on the wire (ADR 0016): whether to invite is only ever the server's answer. */
class TermsRepositoryTest {

    private val version: UUID = UUID.fromString("7c52f258-8226-4f83-a956-faac0a389773")

    private lateinit var server: MockWebServer
    private lateinit var repository: TermsRepository

    @Before
    fun start() {
        server = MockWebServer()
        server.start()
        val moshi = Serializer.moshiBuilder.build()
        val api = Retrofit.Builder()
            .baseUrl(server.url("/").toString())
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(LegalApi::class.java)
        repository = TermsRepository(api, ApiCaller(ProblemReader(moshi)))
    }

    @After
    fun stop() = server.shutdown()

    @Test
    fun `an invited account is given the version in force`() = runBlocking {
        server.enqueue(status(required = true))

        assertThat(repository.versionToAccept()).isEqualTo(LumoResult.Success(version))
    }

    @Test
    fun `terms in force that ask nothing invite nobody`() = runBlocking {
        server.enqueue(status(required = false))

        assertThat(repository.versionToAccept()).isEqualTo(LumoResult.Success(null))
    }

    @Test
    fun `accepting names the version, and reports what is left`() = runBlocking {
        server.enqueue(status(required = false))

        assertThat(repository.accept(version)).isEqualTo(LumoResult.Success(null))

        assertThat(server.takeRequest().body.readUtf8()).contains("\"version_id\":\"$version\"")
    }

    @Test
    fun `a version no longer in force comes back as its code`() = runBlocking {
        server.enqueue(problem(409, "LEGAL_VERSION_NOT_CURRENT"))

        val error = repository.accept(version).errorOrNull()

        assertThat((error as LumoError.Api).code).isEqualTo(ErrorCode.LEGAL_VERSION_NOT_CURRENT)
    }

    @Test
    fun `no terms published is an answer and not a failure`() = runBlocking {
        server.enqueue(problem(404, "LEGAL_DOCUMENT_NOT_PUBLISHED"))

        assertThat(repository.versionInForce()).isEqualTo(LumoResult.Success(null))
    }

    private fun status(required: Boolean) = MockResponse().setResponseCode(200).setBody(
        """{"acceptance_required":$required,"current_version_id":"$version","current_version":2}""",
    )

    private fun problem(status: Int, code: String) = MockResponse()
        .setResponseCode(status)
        .setHeader("Content-Type", "application/problem+json")
        .setBody("""{"type":"about:blank","title":"t","status":$status,"code":"$code"}""")
}
