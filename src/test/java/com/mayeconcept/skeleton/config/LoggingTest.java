package com.mayeconcept.skeleton.config;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.joran.JoranConfigurator;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.time.*;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.MDC;

class LoggingTest {
    @TempDir Path directory;

    private LoggerContext configure(String size) throws Exception {
        var context = new LoggerContext();
        context.setMDCAdapter(MDC.getMDCAdapter());
        context.putProperty("directory", directory.toString());
        context.putProperty("maxSize", size);
        context.putProperty("totalCap", "1GB");
        context.putProperty("history", "14");
        var parser = new JoranConfigurator();
        parser.setContext(context);
        String config =
                """
                <configuration>
                    <include resource="rolling-files.xml"/>
                    <root level="INFO">
                        <appender-ref ref="APPLICATION"/>
                        <appender-ref ref="ERRORS"/>
                    </root>
                </configuration>
                """;
        parser.doConfigure(new ByteArrayInputStream(config.getBytes(StandardCharsets.UTF_8)));
        context.start();
        return context;
    }

    private String archived(String name) throws Exception {
        try (var in = new GZIPInputStream(Files.newInputStream(directory.resolve(name)))) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void rollsYesterdayOnFirstWriteAndSeparatesErrors() throws Exception {
        var yesterday = LocalDate.now(ZoneOffset.UTC).minusDays(1);
        for (String name : new String[] {"application", "error"}) {
            var file = Files.writeString(directory.resolve(name + ".log"), "previous day");
            Files.setLastModifiedTime(
                    file, FileTime.from(yesterday.atTime(12, 0).toInstant(ZoneOffset.UTC)));
        }
        var context = configure("10MB");
        try (var ignored = MDC.putCloseable("requestId", "trace-123")) {
            var log = context.getLogger("test");
            log.info("normal request");
            log.error("failed request");
        } finally {
            context.stop();
        }
        for (String name : new String[] {"application", "error"}) {
            assertThat(archived(name + "-" + yesterday + ".0.log.gz")).isEqualTo("previous day");
        }
        assertThat(Files.readString(directory.resolve("application.log")))
                .contains("trace-123", "normal request", "failed request");
        assertThat(Files.readString(directory.resolve("error.log")))
                .contains("trace-123", "failed request")
                .doesNotContain("normal request");
    }

    @Test
    void splitsBySizeWithinTheSameDay() throws Exception {
        var context = configure("1KB");
        try {
            var log = context.getLogger("test");
            log.info("large entry " + "x".repeat(2048));
            log.info("next entry");
        } finally {
            context.stop();
        }
        assertThat(archived("application-" + LocalDate.now(ZoneOffset.UTC) + ".0.log.gz"))
                .contains("large entry");
        assertThat(Files.readString(directory.resolve("application.log"))).contains("next entry");
    }

    @Test
    void cleansExpiredArchivesOnStartupWithoutDeletingRecentLogs() throws Exception {
        var today = LocalDate.now(ZoneOffset.UTC);
        var expired = directory.resolve("application-" + today.minusDays(16) + ".0.log.gz");
        var recent = directory.resolve("application-" + today.minusDays(2) + ".0.log.gz");
        Files.createFile(expired);
        Files.createFile(recent);
        var context = configure("10MB");
        try {
            org.awaitility.Awaitility.await()
                    .atMost(5, TimeUnit.SECONDS)
                    .until(() -> Files.notExists(expired));
            assertThat(recent).exists();
        } finally {
            context.stop();
        }
    }

    @Test
    void workerPropagatesAndClearsRequestId() throws Exception {
        var executor = new Tasks().emailExecutor();
        executor.setCorePoolSize(1);
        executor.initialize();
        try {
            try (var ignored = MDC.putCloseable("requestId", "trace-456")) {
                assertThat(executor.submit(() -> MDC.get("requestId")).get(5, TimeUnit.SECONDS))
                        .isEqualTo("trace-456");
            }
            assertThat(executor.submit(() -> MDC.get("requestId")).get(5, TimeUnit.SECONDS))
                    .isNull();
        } finally {
            executor.shutdown();
        }
    }
}
