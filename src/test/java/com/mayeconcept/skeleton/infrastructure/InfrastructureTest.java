package com.mayeconcept.skeleton.infrastructure;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.mayeconcept.skeleton.common.exception.Problem;
import com.mayeconcept.skeleton.event.EmailEvent;
import com.mayeconcept.skeleton.infrastructure.http.HttpClientConfig;
import com.mayeconcept.skeleton.infrastructure.mail.*;
import com.mayeconcept.skeleton.infrastructure.ratelimit.*;
import com.mayeconcept.skeleton.infrastructure.storage.*;
import com.mayeconcept.skeleton.job.EmailJob;
import com.mayeconcept.skeleton.service.StorageService;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.unit.DataSize;

class InfrastructureTest {
    @Test
    void limits() {
        var l = new Limits(new LocalBuckets(), true, 120, 1, 1, 1);
        assertThat(l.waitSeconds("a", "login")).isZero();
        assertThat(l.waitSeconds("a", "login")).isPositive();
        assertThat(l.waitSeconds("b", "login")).isZero();
    }

    @Test
    void storage(@TempDir Path root) throws Exception {
        var local = new LocalStore(root.toString());
        var files = new StorageService(local, DataSize.ofKilobytes(5));
        assertThatThrownBy(() -> local.read("../pom.xml"))
                .isInstanceOf(IllegalArgumentException.class);
        try {
            signIn();
            assertThatThrownBy(() -> files.upload(new ByteArrayInputStream(new byte[6000])))
                    .isInstanceOf(Problem.class);
            assertThatThrownBy(() -> files.upload(new ByteArrayInputStream("fake".getBytes())))
                    .isInstanceOf(Problem.class);
            var bytes = new ByteArrayOutputStream();
            javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(2, 2, 1), "png", bytes);
            var id = files.upload(new ByteArrayInputStream(bytes.toByteArray()));
            try (var in = files.download(id)) {
                assertThat(in.readAllBytes()).isEqualTo(bytes.toByteArray());
            }
            signIn();
            assertThatThrownBy(() -> files.download(id)).isInstanceOf(NoSuchFileException.class);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    void signIn() {
        SecurityContextHolder.getContext()
                .setAuthentication(
                        new UsernamePasswordAuthenticationToken(
                                UUID.randomUUID().toString(), null, List.of()));
    }

    @Test
    void retry() {
        var mail = mock(MailService.class);
        var event = new EmailEvent("a@example.org", "Test", "Text", MailTemplate.WELCOME, Map.of());
        doThrow(new org.springframework.mail.MailSendException("offline"))
                .doNothing()
                .when(mail)
                .send(
                        event.to(),
                        event.subject(),
                        event.text(),
                        event.template(),
                        event.variables());
        new EmailJob(mail, Optional.empty()).deliver(event);
        verify(mail, times(2))
                .send(
                        event.to(),
                        event.subject(),
                        event.text(),
                        event.template(),
                        event.variables());
    }

    @Test
    void upstream() {
        var server = new WireMockServer(0);
        server.start();
        try {
            server.stubFor(post("/example").willReturn(aResponse().withStatus(503)));
            var client =
                    new HttpClientConfig().integrationClient().baseUrl(server.baseUrl()).build();
            assertThatThrownBy(() -> client.post().uri("/example").retrieve().toBodilessEntity())
                    .isInstanceOf(Problem.class);
            server.verify(1, postRequestedFor(urlEqualTo("/example")));
        } finally {
            server.stop();
        }
    }
}
