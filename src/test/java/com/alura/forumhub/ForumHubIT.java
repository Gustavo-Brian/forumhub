package com.alura.forumhub;

import com.alura.forumhub.dto.topico.TopicoCreateRequest;
import com.alura.forumhub.repository.CursoRepository;
import com.alura.forumhub.repository.UsuarioRepository;
import com.alura.forumhub.service.TopicoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ForumHubIT {
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @LocalServerPort int port;
    @Autowired TopicoService topics;
    @Autowired CursoRepository courses;
    @Autowired UsuarioRepository users;
    @Autowired PasswordEncoder encoder;

    @DynamicPropertySource
    static void isolatedDatabase(DynamicPropertyRegistry registry) {
        int port = Integer.parseInt(System.getenv().getOrDefault("TEST_DB_PORT", "3306"));
        String password = System.getenv("TEST_DB_PASSWORD");
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("Set TEST_DB_PASSWORD for the disposable forumhub_test schema");
        }
        String secret = UUID.randomUUID().toString();
        registry.add("spring.datasource.url", () -> "jdbc:mysql://127.0.0.1:" + port + "/forumhub_test");
        registry.add("spring.datasource.username", () -> "forumhub_test");
        registry.add("spring.datasource.password", () -> password);
        registry.add("server.address", () -> "127.0.0.1");
        registry.add("security.jwt.secret", () -> secret);
    }

    @Test
    void checksCredentialsAndStoresOnlyAPasswordHash() throws Exception {
        String email = email();
        String password = UUID.randomUUID().toString();
        var registration = Map.of("nome", "Author", "email", email, "senha", password);
        request("POST", "/auth/register", null, registration, 201);
        assertThat(encoder.matches(password, users.findByEmail(email).orElseThrow().getSenha())).isTrue();
        request("POST", "/auth/register", null, registration, 409);
        request("POST", "/auth/login", null, Map.of("email", email, "senha", UUID.randomUUID().toString()), 401);
        request("POST", "/auth/login", null, Map.of("email", email, "senha", "é".repeat(37)), 400);
        var result = json(request("POST", "/auth/login", null, Map.of("email", email, "senha", password), 200));
        assertThat(result.path("type").asString()).isEqualTo("Bearer");
        assertThat(result.has("senha")).isFalse();
    }

    @Test
    void challengesAnonymousAndMalformedBearerRequests() throws Exception {
        var response = request("GET", "/topicos", null, null, 401);
        assertThat(response.headers().firstValue("WWW-Authenticate")).contains("Bearer");
        request("GET", "/topicos", "invalid", null, 401);
        request("POST", "/auth/login", null, "{", 400);
    }

    @Test
    void enforcesOwnershipAndPersistsOnlyValidChanges() throws Exception {
        String author = registerAndLogin(email());
        String other = registerAndLogin(email());
        String course = UUID.randomUUID().toString();
        var body = Map.of("titulo", "Transactions", "mensagem", "Why rollback?", "nomeCurso", course);
        var created = request("POST", "/topicos", author, body, 201);
        String path = "/topicos/" + json(created).path("id").asLong();
        assertThat(created.headers().firstValue("Location")).contains(path);
        assertThat(json(created).has("email")).isFalse();

        var edit = Map.of("titulo", "Atomic writes");
        request("PUT", path, other, edit, 403);
        request("DELETE", path, other, null, 403);
        request("PUT", path, author, Map.of("titulo", "  "), 400);
        request("PUT", path, author, Map.of(), 400);
        assertThat(json(request("GET", path, other, null, 200)).path("titulo").asString())
                .isEqualTo("Transactions");

        request("PUT", path, author, edit, 200);
        var saved = json(request("GET", path, author, null, 200));
        assertThat(saved.path("titulo").asString()).isEqualTo("Atomic writes");
        assertThat(saved.path("mensagem").asString()).isEqualTo("Why rollback?");

        var duplicateCourse = Map.of("titulo", "Second", "mensagem", "Another topic", "nomeCurso", course.toUpperCase());
        var second = json(request("POST", "/topicos", author, duplicateCourse, 201));
        assertThat(second.path("cursoId")).isEqualTo(saved.path("cursoId"));
        var page = json(request("GET", "/topicos?curso=" + course + "&size=1", author, null, 200));
        assertThat(page.path("totalPages").asInt()).isEqualTo(2);
        assertThat(page.path("first").asBoolean()).isTrue();
        assertThat(page.path("last").asBoolean()).isFalse();
        assertThat(page.has("pageable")).isFalse();
        assertThat(page.path("totalElements").asLong()).isEqualTo(2);
        assertThat(page.at("/content/0/id")).isEqualTo(second.path("id"));
        request("DELETE", path, author, null, 204);
        request("GET", path, author, null, 404);
    }

    @Test
    void rejectsInvalidInputsAtTheHttpBoundary() throws Exception {
        String token = registerAndLogin(email());
        var response = request("POST", "/topicos", token,
                Map.of("titulo", "Title", "mensagem", "Body", "nomeCurso", "A".repeat(51)), 400);
        assertThat(json(response).path("fields").has("nomeCurso")).isTrue();
        for (String suffix : new String[]{"?page=-1", "?size=0", "?size=101", "?size=text", "/abc", "/0"}) {
            request("GET", "/topicos" + suffix, token, null, 400);
        }
    }

    @Test
    void rollsBackCourseWhenTopicCannotBePersisted() throws Exception {
        String email = email();
        registerAndLogin(email);
        String course = UUID.randomUUID().toString();
        var principal = UsernamePasswordAuthenticationToken.unauthenticated(email, null);
        // Bypass MVC so entity validation fails after the course insert, inside the service transaction.
        var invalid = new TopicoCreateRequest(" ", "Body", course);
        assertThatThrownBy(() -> topics.create(invalid, principal))
                .isInstanceOf(jakarta.validation.ConstraintViolationException.class);
        assertThat(courses.findByNomeIgnoreCase(course)).isEmpty();
    }

    @Test
    void documentsThePublicAndProtectedOperations() throws Exception {
        var spec = json(request("GET", "/v3/api-docs", null, null, 200));
        assertThat(spec.at("/components/securitySchemes/bearerAuth/scheme").asString()).isEqualTo("bearer");
        assertThat(spec.at("/paths/~1auth~1login/post/security").isMissingNode()).isTrue();
        for (String operation : new String[]{"~1topicos/get", "~1topicos/post", "~1topicos~1{id}/get",
                "~1topicos~1{id}/put", "~1topicos~1{id}/delete"}) {
            assertThat(spec.at("/paths/" + operation + "/security/0/bearerAuth").isArray()).isTrue();
        }
        assertThat(spec.at("/components/schemas/TopicoCreateRequest/properties/nomeCurso/maxLength")
                .asInt()).isEqualTo(50);
        assertThat(spec.at("/components/schemas/TopicoPage/properties").has("totalElements")).isTrue();
        assertThat(spec.at("/paths/~1topicos/post/responses").has("201")).isTrue();
        assertThat(spec.at("/paths/~1topicos~1{id}/put/responses").has("403")).isTrue();
        assertThat(spec.at("/paths/~1topicos~1{id}/delete/responses").has("204")).isTrue();
    }

    private String email() {
        return UUID.randomUUID() + "@example.test";
    }

    private String registerAndLogin(String email) throws Exception {
        String password = UUID.randomUUID().toString();
        request("POST", "/auth/register", null, Map.of("nome", "Author", "email", email, "senha", password), 201);
        var login = request("POST", "/auth/login", null, Map.of("email", email, "senha", password), 200);
        return json(login).path("token").asString();
    }

    private JsonNode json(HttpResponse<String> response) {
        return JSON.readTree(response.body());
    }

    private HttpResponse<String> request(String method, String path, String token, Object body, int status)
            throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(30));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        var publisher = HttpRequest.BodyPublishers.noBody();
        if (body != null) {
            builder.header("Content-Type", "application/json");
            publisher = HttpRequest.BodyPublishers.ofString(body instanceof String raw ? raw : JSON.writeValueAsString(body));
        }
        var response = HTTP.send(builder.method(method, publisher).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as("%s %s", method, path).isEqualTo(status);
        if (status >= 400) {
            assertThat(json(response).path("status").asInt()).isEqualTo(status);
            assertThat(json(response).has("trace")).isFalse();
        }
        return response;
    }
}
