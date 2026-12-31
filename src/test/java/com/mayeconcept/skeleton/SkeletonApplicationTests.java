package com.mayeconcept.skeleton;

import static org.assertj.core.api.Assertions.assertThat;

import com.mayeconcept.skeleton.entity.User;
import com.mayeconcept.skeleton.infrastructure.mail.MailService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
@SpringBootTest(properties = {"RATE_LOGIN=1", "springdoc.api-docs.enabled=false"})
@Testcontainers
@ActiveProfiles("test")
class SkeletonApplicationTests {
    @Container
    static final PostgreSQLContainer database = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", database::getJdbcUrl);
        registry.add("spring.datasource.username", database::getUsername);
        registry.add("spring.datasource.password", database::getPassword);
    }

    @Test
    @Transactional
    void migratesEmptyDatabaseAndAuditsUsers(
            @Autowired EntityManager em, @Autowired ApplicationContext context) {
        assertThat(context.getBeansOfType(MailService.class)).isEmpty();
        assertThat(
                        context.getBeansOfType(
                                org.springframework.data.redis.connection.RedisConnectionFactory
                                        .class))
                .isEmpty();
        assertThat(context.getBeansOfType(software.amazon.awssdk.services.s3.S3Client.class))
                .isEmpty();
        assertThat(context.getBeansOfType(org.jobrunr.storage.StorageProvider.class)).isEmpty();
        assertThat(
                        em.createNativeQuery(
                                        "select count(*) from information_schema.tables where table_name like 'jobrunr_%'")
                                .getSingleResult())
                .isEqualTo(0L);
        var user = new User(" Test@example.com ", "test-hash", "Alex", "Lee");
        em.persist(user);
        em.flush();
        em.clear();
        var saved = em.find(User.class, user.getId());
        assertThat(saved.getEmail()).isEqualTo("test@example.com");
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
    }

    @Test
    void rateLimit(@Autowired org.springframework.test.web.servlet.MockMvc mvc) throws Exception {
        for (int status : new int[] {401, 429}) {
            var result =
                    mvc.perform(
                                    org.springframework.test.web.servlet.request
                                            .MockMvcRequestBuilders.post("/api/v1/auth/login")
                                            .contentType("application/json")
                                            .content(
                                                    "{\"email\":\"max@example.org\",\"password\":\"wrong\"}"))
                            .andReturn()
                            .getResponse();
            assertThat(result.getStatus()).isEqualTo(status);
            if (status == 429) assertThat(result.getHeader("Retry-After")).isNotBlank();
        }
    }

    @Test
    void privateDocs(@Autowired org.springframework.test.web.servlet.MockMvc mvc) throws Exception {
        var home =
                mvc.perform(
                                org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                                        .get("/"))
                        .andReturn()
                        .getResponse();
        assertThat(home.getStatus()).isEqualTo(200);
        assertThat(home.getContentAsString())
                .contains("/actuator/health")
                .doesNotContain("/swagger-ui", "/v3/api-docs", "/postman.json", "github.com");
        assertThat(
                        mvc.perform(
                                        org.springframework.test.web.servlet.request
                                                .MockMvcRequestBuilders.get("/postman.json"))
                                .andReturn()
                                .getResponse()
                                .getStatus())
                .isEqualTo(404);
    }
}
