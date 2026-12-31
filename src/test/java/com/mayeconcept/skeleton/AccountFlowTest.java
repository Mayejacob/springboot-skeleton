package com.mayeconcept.skeleton;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mayeconcept.skeleton.event.EmailEvent;
import com.mayeconcept.skeleton.infrastructure.mail.MailService;
import com.mayeconcept.skeleton.seeder.SeederRunner;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.*;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.*;

@SpringBootTest(
        properties = {
            "app.auth.verification=true",
            "springdoc.swagger-ui.enabled=true",
            "app.github-url=https://github.com/example/demo",
            "spring.application.name=Demo & Test",
            "app.rate.enabled=false",
            "ADMIN_EMAIL=root@example.org",
            "ADMIN_PASSWORD=administrator-password"
        })
@ActiveProfiles("test")
@Testcontainers
@AutoConfigureMockMvc
@RecordApplicationEvents
class AccountFlowTest {
    @Container static final PostgreSQLContainer db = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", db::getJdbcUrl);
        r.add("spring.datasource.username", db::getUsername);
        r.add("spring.datasource.password", db::getPassword);
    }

    @MockitoBean MailService mail;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired SeederRunner seeder;
    @Autowired ApplicationEvents events;
    private static final String AUTH = "/api/v1/auth/",
            USERS = "/api/v1/users",
            ROLES = "/api/v1/roles";

    @BeforeEach
    void setup() {
        seeder.seed();
        seeder.seed();
    }

    JsonNode call(MockHttpServletRequestBuilder req, String bearer, Object body, int code)
            throws Exception {
        if (bearer != null) req.header("Authorization", "Bearer " + bearer);
        if (body != null) req.contentType("application/json").content(json.writeValueAsBytes(body));
        var result =
                mvc.perform(req)
                        .andExpect(status().is(code))
                        .andExpect(header().exists("X-Request-ID"))
                        .andReturn()
                        .getResponse();
        if (code == 204) {
            assertThat(result.getContentAsByteArray()).isEmpty();
            return null;
        }
        var node = json.readTree(result.getContentAsByteArray());
        if (code >= 400)
            assertThat(node.path("requestId").asString())
                    .isEqualTo(result.getHeader("X-Request-ID"));
        return node;
    }

    JsonNode auth(String path, Object body, int code) throws Exception {
        return call(post(AUTH + path), null, body, code).path("data");
    }

    String link() {
        return events.stream(EmailEvent.class)
                .filter(e -> e.variables().containsKey("actionUrl"))
                .reduce((a, b) -> b)
                .orElseThrow()
                .text()
                .split("#token=")[1];
    }

    JsonNode login(String email, String password) throws Exception {
        return auth("login", Map.of("email", email, "password", password), 200);
    }

    String admin() throws Exception {
        return login("root@example.org", "administrator-password").get("accessToken").asString();
    }

    String register(String email) throws Exception {
        String id =
                auth(
                                "register",
                                Map.of(
                                        "email",
                                        email,
                                        "password",
                                        "sample-long-password",
                                        "firstName",
                                        "J",
                                        "lastName",
                                        "K"),
                                201)
                        .get("id")
                        .asString();
        var verify = Map.of("token", link());
        call(post(AUTH + "verify-email"), null, verify, 204);
        call(post(AUTH + "verify-email"), null, verify, 401);
        return id;
    }

    @Test
    void verificationAndRecovery() throws Exception {
        String email = "reset@example.org";
        register(email);
        var user = login(email, "sample-long-password");
        var token = user.get("accessToken").asString();
        call(get(USERS + "/me"), token, null, 200);
        call(get(USERS), token, null, 403);
        call(get(USERS + "/" + UUID.randomUUID()), token, null, 403);
        auth("forgot-password", Map.of("email", email), 202);
        var reset = Map.of("token", link(), "password", "new-long-password");
        call(post(AUTH + "reset-password"), null, reset, 204);
        call(post(AUTH + "reset-password"), null, reset, 401);
        call(get(USERS + "/me"), token, null, 401);
        login(email, "new-long-password");
    }

    @Test
    void refreshRaceRevokesFamily() throws Exception {
        var token =
                login("root@example.org", "administrator-password").get("refreshToken").asString();
        var body = Map.of("refreshToken", token);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Callable<org.springframework.mock.web.MockHttpServletResponse> task =
                    () ->
                            mvc.perform(
                                            post(AUTH + "refresh")
                                                    .contentType("application/json")
                                                    .content(json.writeValueAsBytes(body)))
                                    .andReturn()
                                    .getResponse();
            var replies = pool.invokeAll(List.of(task, task));
            var a = replies.get(0).get();
            var b = replies.get(1).get();
            assertThat(List.of(a.getStatus(), b.getStatus())).containsExactlyInAnyOrder(200, 401);
            String next =
                    json.readTree((a.getStatus() == 200 ? a : b).getContentAsByteArray())
                            .at("/data/refreshToken")
                            .asString();
            auth("refresh", Map.of("refreshToken", next), 401);
        }
    }

    @Test
    void adminAndPagination() throws Exception {
        String email = "suspend@example.org";
        var id = register(email);
        String token = login(email, "sample-long-password").get("accessToken").asString();
        String admin = admin();
        call(get(USERS + "?perPage=101"), admin, null, 400);
        call(get(USERS + "?sort=passwordHash"), admin, null, 400);
        call(get(USERS + "?perPage=0"), admin, null, 400);
        var page = call(get(USERS + "?search=suspend&perPage=1"), admin, null, 200).path("data");
        assertThat(page.path("totalItems").asInt()).isEqualTo(1);
        assertThat(page.path("perPage").asInt()).isEqualTo(1);
        assertThat(page.has("size")).isFalse();
        assertThat(page.path("page").asInt()).isZero();
        assertThat(call(get(USERS), admin, null, 200).at("/data/perPage").asInt()).isEqualTo(20);
        call(patch(USERS + "/" + id + "/status"), admin, Map.of("status", "SUSPENDED"), 200);
        call(get(USERS + "/me"), token, null, 401);
        assertThat(call(get(ROLES), admin, null, 200).get("data").size()).isEqualTo(3);
        var role =
                call(
                                post(ROLES),
                                admin,
                                Map.of("name", "READER", "permissions", List.of("users:read")),
                                201)
                        .at("/data/id")
                        .asString();
        assertThat(call(get(ROLES), admin, null, 200).get("data").size()).isEqualTo(4);
        call(delete(ROLES + "/" + role), admin, null, 204);
    }

    @Test
    void contract() throws Exception {
        call(get(USERS), null, null, 401);
        call(post(AUTH + "register"), null, Map.of(), 400);
        var paths = call(get("/v3/api-docs"), null, null, 200).path("paths");
        assertThat(paths.has(AUTH + "login")).isTrue();
        var parameters = paths.path(USERS).path("get").path("parameters");
        var names = new ArrayList<String>();
        parameters.forEach(parameter -> names.add(parameter.path("name").asString()));
        assertThat(names).contains("page", "perPage").doesNotContain("size");
    }

    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Test
    void expirationAndLogout() throws Exception {
        var session = login("root@example.org", "administrator-password");
        var body = Map.of("refreshToken", session.path("refreshToken").asString());
        call(post(AUTH + "logout"), null, body, 204);
        auth("refresh", body, 401);
        var user = "expiry@example.org";
        var id = register(user);
        var active = login(user, "sample-long-password");
        jdbc.update(
                "update refresh_tokens set expires_at=now()-interval '1 minute' where user_id=?",
                UUID.fromString(id));
        auth("refresh", Map.of("refreshToken", active.path("refreshToken").asString()), 401);
        auth("forgot-password", Map.of("email", user), 202);
        jdbc.update(
                "update verification_tokens set expires_at=now()-interval '1 minute' where user_id=?",
                UUID.fromString(id));
        auth("reset-password", Map.of("token", link(), "password", "new-long-password"), 401);
        String jwt = active.path("accessToken").asString();
        call(post(AUTH + "logout-all"), jwt, null, 204);
        call(get(USERS + "/me"), jwt, null, 401);
    }

    @Test
    void profilePasswordAndRoleChecks() throws Exception {
        String email = "profile@example.org";
        var id = register(email);
        String jwt = login(email, "sample-long-password").path("accessToken").asString();
        assertThat(
                        call(patch(USERS + "/me"), jwt, Map.of("firstName", "Robin"), 200)
                                .at("/data/firstName")
                                .asString())
                .isEqualTo("Robin");
        call(
                put(USERS + "/" + id + "/roles"),
                jwt,
                Map.of("roleIds", List.of(UUID.randomUUID())),
                403);
        call(
                put(USERS + "/me/password"),
                jwt,
                Map.of(
                        "currentPassword",
                        "sample-long-password",
                        "password",
                        "better-example-password"),
                204);
        call(get(USERS + "/me"), jwt, null, 401);
        var admin = admin();
        var adminId = jdbc.queryForObject("select id from roles where name='ADMIN'", UUID.class);
        call(put(USERS + "/" + id + "/roles"), admin, Map.of("roleIds", List.of(adminId)), 200);
        var elevated = login(email, "better-example-password").path("accessToken").asString();
        call(get(USERS), elevated, null, 200);
        call(get(ROLES), elevated, null, 403);
    }

    @Test
    void landingPage() throws Exception {
        var html =
                mvc.perform(get("/"))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        assertThat(html)
                .contains(
                        "Demo &amp; Test",
                        "/swagger-ui.html",
                        "/postman.json",
                        "/v3/api-docs",
                        "https://github.com/example/demo",
                        "/actuator/health/readiness",
                        "v" + build.getVersion());
        mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
        var response =
                mvc.perform(get("/postman.json"))
                        .andExpect(status().isOk())
                        .andExpect(header().exists("Content-Disposition"))
                        .andReturn()
                        .getResponse();
        assertThat(json.readTree(response.getContentAsByteArray()).path("item").size())
                .isPositive();
    }

    @Autowired org.springframework.boot.info.BuildProperties build;
}
