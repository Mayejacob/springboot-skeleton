package com.mayeconcept.skeleton.integration;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.mayeconcept.skeleton.dto.Contracts.RoleInput;
import com.mayeconcept.skeleton.event.EmailEvent;
import com.mayeconcept.skeleton.infrastructure.mail.*;
import com.mayeconcept.skeleton.infrastructure.ratelimit.Limits;
import com.mayeconcept.skeleton.infrastructure.storage.ObjectStore;
import com.mayeconcept.skeleton.job.NotificationQueue;
import com.mayeconcept.skeleton.seeder.SeederRunner;
import com.mayeconcept.skeleton.service.RoleService;
import java.io.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.postgresql.PostgreSQLContainer;
import software.amazon.awssdk.services.s3.S3Client;

@SpringBootTest(
        properties = {
            "app.cache=redis",
            "app.rate.backend=redis",
            "JOBS_ENABLED=true",
            "app.mail.enabled=true",
            "JOB_WORKER_ENABLED=true",
            "app.storage=s3",
            "S3_BUCKET=testing",
            "S3_REGION=us-east-1",
            "RATE_LOGIN=1",
            "jobrunr.background-job-server.worker-count=2"
        })
@Testcontainers
@ActiveProfiles("test")
class OptionalTest {
    @Container
    static final PostgreSQLContainer database = new PostgreSQLContainer("postgres:17-alpine");

    @Container
    static final GenericContainer<?> redis =
            new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @Container
    static final GenericContainer<?> storage =
            new GenericContainer<>(
                            "rustfs/rustfs@sha256:2b7ab5b97481d4670de29826b09999ec809ad94e1825cec39642023477742620")
                    .withEnv("RUSTFS_ACCESS_KEY", "testuser")
                    .withEnv("RUSTFS_SECRET_KEY", "test-password")
                    .withExposedPorts(9000)
                    .withCommand("/data");

    @DynamicPropertySource
    static void config(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", database::getJdbcUrl);
        r.add("spring.datasource.username", database::getUsername);
        r.add("spring.datasource.password", database::getPassword);
        r.add("spring.data.redis.host", redis::getHost);
        r.add("spring.data.redis.port", redis::getFirstMappedPort);
        r.add(
                "S3_ENDPOINT",
                () -> "http://" + storage.getHost() + ":" + storage.getFirstMappedPort());
    }

    @BeforeAll
    static void setCredentials() {
        System.setProperty("aws.accessKeyId", "testuser");
        System.setProperty("aws.secretAccessKey", "test-password");
    }

    @AfterAll
    static void clearCredentials(@Autowired org.jobrunr.server.BackgroundJobServer worker) {
        worker.stop();
        System.clearProperty("aws.accessKeyId");
        System.clearProperty("aws.secretAccessKey");
    }

    @MockitoBean MailService mail;

    @Test
    @WithMockUser(authorities = "roles:manage")
    void cacheAndLimit(
            @Autowired RoleService roles, @Autowired Limits limits, @Autowired SeederRunner seed) {
        seed.seed();
        assertThat(roles.all()).hasSize(3);
        assertThat(roles.all()).hasSize(3);
        roles.save(UUID.randomUUID(), null, new RoleInput("VIEWER", Set.of("users:read")));
        assertThat(roles.all()).hasSize(4);
        assertThat(limits.waitSeconds("ip:1", "login")).isZero();
        assertThat(limits.waitSeconds("ip:1", "login")).isPositive();
    }

    @Test
    void objectStorage(@Autowired S3Client s3, @Autowired ObjectStore store) throws Exception {
        s3.createBucket(b -> b.bucket("testing"));
        byte[] test = "test".getBytes();
        store.write("sample", new ByteArrayInputStream(test), test.length, "text/plain");
        try (var in = store.read("sample")) {
            assertThat(in.readAllBytes()).isEqualTo(test);
        }
        try (var in = store.signedUrl("sample").orElseThrow().toURL().openStream()) {
            assertThat(in.readAllBytes()).isEqualTo(test);
        }
        store.delete("sample");
        assertThat(s3.listObjectsV2(b -> b.bucket("testing")).contents()).isEmpty();
    }

    @Test
    void worker(
            @Autowired NotificationQueue queue,
            @Autowired org.springframework.jdbc.core.JdbcTemplate db) {
        var message =
                new EmailEvent(
                        "test@example.org",
                        "Welcome",
                        "Welcome",
                        MailTemplate.WELCOME,
                        Map.of("name", "Alex"));
        queue.enqueue(message);
        queue.enqueue(message);
        assertThat(
                        db.queryForObject(
                                "select count(*) from jobrunr_jobs where id=?",
                                Integer.class,
                                message.deliveryId().toString()))
                .isEqualTo(1);
        verify(mail, timeout(30000))
                .send(
                        message.to(),
                        message.subject(),
                        message.text(),
                        message.template(),
                        message.variables());
        assertThatThrownBy(() ->
                        queue.enqueue(
                                new EmailEvent(
                                        message.to(),
                                        "Reset",
                                        "Reset",
                                        MailTemplate.RESET,
                                        Map.of())))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
