package tv.lumo.api.legal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tv.lumo.api.auth.AccountService;
import tv.lumo.api.auth.DeviceRepository;
import tv.lumo.api.auth.PasswordHasher;
import tv.lumo.api.auth.SessionService;
import tv.lumo.api.auth.UserRepository;
import tv.lumo.api.auth.UserRow;
import tv.lumo.api.generated.model.DeviceRegistration;
import tv.lumo.api.generated.model.ErrorCode;
import tv.lumo.api.generated.model.Platform;
import tv.lumo.api.generated.model.RegisterRequest;
import tv.lumo.api.shared.error.ApiException;
import tv.lumo.api.support.PostgresContainerInitializer;
import tv.lumo.api.support.PostgresIntegrationTest;

/**
 * Acceptance of the terms of use by version (S16B-09, ADR 0016), over HTTP with
 * real tokens: registering, publishing with and without the demand, accepting.
 */
@Import(PostgresContainerInitializer.class)
class TermsAcceptanceIntegrationTest extends PostgresIntegrationTest {

    private static final String PASSWORD = "correct horse battery";
    private static final String VERSIONS = "/v1/admin/legal/versions";
    private static final String STATUS = "/v1/me/terms-acceptance";

    @LocalServerPort
    private int port;

    @Autowired private AccountService accounts;
    @Autowired private JdbcClient jdbc;
    @Autowired private ObjectMapper json;
    @Autowired private UserRepository users;
    @Autowired private DeviceRepository devices;
    @Autowired private SessionService sessions;
    @Autowired private PasswordHasher passwords;

    private String adminToken;

    @BeforeEach
    void clean() {
        jdbc.sql("DELETE FROM legal_acceptance").update();
        jdbc.sql("DELETE FROM legal_document_version").update();
        jdbc.sql("UPDATE app_settings SET registration_open = true").update();

        UserRow admin = account();
        jdbc.sql("UPDATE \"user\" SET is_admin = true WHERE id = :id").param("id", admin.id()).update();
        adminToken = token(admin);
    }

    @Test
    @DisplayName("sans CGU publiée : rien à demander, et s'inscrire sans version fonctionne")
    void nothingPublished() throws Exception {
        JsonNode status = status(register(email(), null));
        assertThat(status.get("acceptance_required").asBoolean()).isFalse();
        assertThat(status.get("current_version_id").isNull()).isTrue();
    }

    @Test
    @DisplayName("l'inscription enregistre la version cochée, et n'invite pas à l'accepter de nouveau")
    void registrationRecordsTheVersion() throws Exception {
        UUID terms = publish("TERMS_OF_USE", false);

        JsonNode status = status(register(email(), terms));
        assertThat(status.get("acceptance_required").asBoolean()).isFalse();
        assertThat(status.get("accepted_version").asInt()).isEqualTo(1);
        assertThat(status.get("accepted_at").isNull()).isFalse();
    }

    @Test
    @DisplayName("une version périmée refuse l'inscription, sans créer de compte")
    void staleVersionRefusesRegistration() {
        UUID first = publish("TERMS_OF_USE", false);
        publish("TERMS_OF_USE", false);
        String email = email();

        assertThatThrownBy(() -> register(email, first))
                .isInstanceOfSatisfying(ApiException.class, refused -> assertThat(refused.code())
                        .isEqualTo(ErrorCode.LEGAL_VERSION_NOT_CURRENT));
        assertThat(jdbc.sql("SELECT count(*) FROM \"user\" WHERE email = :email")
                .param("email", email).query(Integer.class).single()).isZero();
    }

    @Test
    @DisplayName("s'inscrire sans version reste possible (ancien client), et l'acceptation est demandée")
    void olderClientIsInvited() throws Exception {
        publish("TERMS_OF_USE", false);

        assertThat(status(register(email(), null)).get("acceptance_required").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("une correction publiée sans demande n'invite pas ceux qui ont accepté")
    void correctionAsksNothing() throws Exception {
        UUID first = publish("TERMS_OF_USE", false);
        String token = register(email(), first);

        UUID correction = publish("TERMS_OF_USE", false);

        JsonNode status = status(token);
        assertThat(status.get("acceptance_required").asBoolean()).isFalse();
        assertThat(status.get("accepted_version").asInt()).isEqualTo(1);
        assertThat(status.get("current_version_id").asString()).isEqualTo(correction.toString());
        assertThat(status.get("current_version").asInt()).isEqualTo(2);
    }

    @Test
    @DisplayName("une version publiée avec demande invite, et l'accepter lève l'invitation")
    void requiringVersionInvitesUntilAccepted() throws Exception {
        String token = register(email(), publish("TERMS_OF_USE", false));

        UUID second = publish("TERMS_OF_USE", true);
        assertThat(status(token).get("acceptance_required").asBoolean()).isTrue();

        Response accepted = accept(token, second);
        assertThat(accepted.status()).isEqualTo(200);
        JsonNode status = json.readTree(accepted.body());
        assertThat(status.get("acceptance_required").asBoolean()).isFalse();
        assertThat(status.get("accepted_version").asInt()).isEqualTo(2);
    }

    @Test
    @DisplayName("une correction après la demande n'efface pas la demande pour qui n'a pas accepté")
    void correctionDoesNotExcuse() throws Exception {
        String token = register(email(), publish("TERMS_OF_USE", false));
        publish("TERMS_OF_USE", true);

        UUID correction = publish("TERMS_OF_USE", false);

        assertThat(status(token).get("acceptance_required").asBoolean()).isTrue();

        // Ce qu'on accepte alors est le texte en vigueur : il couvre la version qui demandait.
        accept(token, correction);
        JsonNode status = status(token);
        assertThat(status.get("acceptance_required").asBoolean()).isFalse();
        assertThat(status.get("accepted_version").asInt()).isEqualTo(3);
    }

    @Test
    @DisplayName("accepter une version qui n'est plus en vigueur est refusé")
    void acceptingAnOldVersion() {
        UUID first = publish("TERMS_OF_USE", false);
        String token = register(email(), first);
        publish("TERMS_OF_USE", true);

        Response refused = accept(token, first);

        assertThat(refused.status()).isEqualTo(409);
        assertThat(refused.body()).contains("LEGAL_VERSION_NOT_CURRENT");
    }

    @Test
    @DisplayName("accepter une autre pièce ou un identifiant inconnu est refusé")
    void acceptingSomethingElse() {
        publish("TERMS_OF_USE", false);
        UUID privacy = publish("PRIVACY_POLICY", false);
        String token = register(email(), null);

        assertThat(accept(token, privacy).status()).isEqualTo(409);
        assertThat(accept(token, UUID.randomUUID()).status()).isEqualTo(409);
    }

    @Test
    @DisplayName("accepter deux fois garde la première date")
    void acceptingTwiceKeepsTheFirstDate() throws Exception {
        UUID terms = publish("TERMS_OF_USE", false);
        String token = register(email(), terms);
        jdbc.sql("UPDATE legal_acceptance SET accepted_at = '2026-01-01T00:00:00Z'").update();

        assertThat(accept(token, terms).status()).isEqualTo(200);

        assertThat(status(token).get("accepted_at").asString()).startsWith("2026-01-01");
    }

    @Test
    @DisplayName("sans jeton 401")
    void anonymous() {
        assertThat(send(HttpMethod.GET, STATUS, null, null).status()).isEqualTo(401);
        assertThat(send(HttpMethod.POST, STATUS, null, "{\"version_id\":\"" + UUID.randomUUID() + "\"}").status())
                .isEqualTo(401);
    }

    @Test
    @DisplayName("une CGU non acceptée ne bloque rien")
    void neverBlocks() {
        publish("TERMS_OF_USE", true);
        String token = register(email(), null);
        assertThat(status(token).get("acceptance_required").asBoolean()).isTrue();

        assertThat(send(HttpMethod.GET, "/v1/me", token, null).status()).isEqualTo(200);
        assertThat(send(HttpMethod.GET, "/v1/sources", token, null).status()).isEqualTo(200);
    }

    @Test
    @DisplayName("seules les CGU prennent la demande, et le drapeau est figé par la publication")
    void flagOnlyOnTerms() throws Exception {
        UUID draft = draft("PRIVACY_POLICY");
        Response refused = send(HttpMethod.POST, VERSIONS + "/" + draft + "/publish", adminToken,
                "{\"requires_acceptance\":true}");
        assertThat(refused.status()).isEqualTo(422);
        assertThat(refused.body()).contains("LEGAL_ACCEPTANCE_NOT_APPLICABLE");
        assertThat(jdbc.sql("SELECT status FROM legal_document_version WHERE id = :id")
                .param("id", draft).query(String.class).single()).isEqualTo("DRAFT");

        UUID terms = publish("TERMS_OF_USE", true);
        JsonNode published = json.readTree(send(HttpMethod.GET, "/v1/legal/TERMS_OF_USE", null, null).body());
        assertThat(published.get("id").asString()).isEqualTo(terms.toString());
        assertThat(published.get("requires_acceptance").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("publier sans corps ne demande rien")
    void publishingWithoutBody() throws Exception {
        UUID draft = draft("TERMS_OF_USE");

        Response published = send(HttpMethod.POST, VERSIONS + "/" + draft + "/publish", adminToken, null);

        assertThat(published.status()).isEqualTo(200);
        assertThat(json.readTree(published.body()).get("requires_acceptance").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("supprimer le compte efface ses acceptations (ADR 0014)")
    void deletionErases() {
        UUID terms = publish("TERMS_OF_USE", false);
        String email = email();
        register(email, terms);
        assertThat(jdbc.sql("SELECT count(*) FROM legal_acceptance").query(Integer.class).single()).isEqualTo(1);

        jdbc.sql("DELETE FROM \"user\" WHERE email = :email").param("email", email).update();

        assertThat(jdbc.sql("SELECT count(*) FROM legal_acceptance").query(Integer.class).single()).isZero();
    }

    // ---- helpers ------------------------------------------------------------

    private UUID draft(String type) {
        Response created = send(HttpMethod.POST, VERSIONS, adminToken, """
                {"document_type":"%s","title_fr":"Titre","title_en":"Title","body_fr":"Texte","body_en":"Text"}
                """.formatted(type));
        assertThat(created.status()).isEqualTo(201);
        return UUID.fromString(json.readTree(created.body()).get("id").asString());
    }

    private UUID publish(String type, boolean requiresAcceptance) {
        UUID id = draft(type);
        Response published = send(HttpMethod.POST, VERSIONS + "/" + id + "/publish", adminToken,
                "{\"requires_acceptance\":" + requiresAcceptance + "}");
        assertThat(published.status()).isEqualTo(200);
        return id;
    }

    /**
     * Through the service: {@code POST /auth/register} allows five calls a minute per
     * address, and a context of its own to relax that exhausts the test database's
     * connections. The field on the wire is covered by the e2e journey.
     */
    private String register(String email, UUID termsVersion) {
        RegisterRequest request = new RegisterRequest(email, PASSWORD, new DeviceRegistration(Platform.WEB));
        request.setAcceptedTermsVersionId(termsVersion);
        return accounts.register(request).getAccessToken();
    }

    private Response accept(String token, UUID version) {
        return send(HttpMethod.POST, STATUS, token, "{\"version_id\":\"" + version + "\"}");
    }

    private JsonNode status(String token) {
        Response response = send(HttpMethod.GET, STATUS, token, null);
        assertThat(response.status()).isEqualTo(200);
        return json.readTree(response.body());
    }

    private static String email() {
        return "terms-" + UUID.randomUUID() + "@test.example";
    }

    private UserRow account() {
        return users.insert(UUID.randomUUID(), email(), passwords.hash(PASSWORD), null, "fr");
    }

    private String token(UserRow user) {
        UUID deviceId = devices.insert(user.id(), Platform.WEB.getValue(), null, null, null);
        return sessions.openSession(user, deviceId).getAccessToken();
    }

    private Response send(HttpMethod method, String path, String token, String payload) {
        RestClient.RequestBodySpec request = RestClient.create("http://localhost:" + port)
                .method(method).uri(path);
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (payload != null) {
            request.contentType(MediaType.APPLICATION_JSON).body(payload);
        }
        return request.exchange((req, res) -> new Response(
                res.getStatusCode().value(),
                new String(res.getBody().readAllBytes(), StandardCharsets.UTF_8)));
    }

    private record Response(int status, String body) {
    }
}
