package com.mayeconcept.skeleton.infrastructure.mail;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.mail.Multipart;
import jakarta.mail.internet.MimeMessage;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSenderImpl;

class MailServiceTest {
    static class Capture extends JavaMailSenderImpl {
        MimeMessage sent;

        @Override
        protected void doSend(MimeMessage[] messages, Object[] originals) {
            sent = messages[0];
        }
    }

    private final Capture sender = new Capture();
    private final MailService mail = new MailService(sender, "hello@example.org", "Test App");

    @Test
    void rendersSharedLayoutAndEscapesUserContent() throws Exception {
        for (var template : MailTemplate.values()) {
            mail.send(
                    "user@example.org",
                    "Account",
                    "Fallback",
                    template,
                    Map.of(
                            "name",
                            "<Alex>",
                            "actionUrl",
                            "https://example.org/token",
                            "expiresIn",
                            "15 minutes"));
            Multipart root = (Multipart) sender.sent.getContent();
            Multipart related = (Multipart) root.getBodyPart(0).getContent();
            Multipart parts = (Multipart) related.getBodyPart(0).getContent();
            assertThat(parts.getBodyPart(0).getContent()).isEqualTo("Fallback");
            String html = (String) parts.getBodyPart(1).getContent();
            assertThat(html)
                    .contains("Test App", "&lt;Alex&gt;", "Account")
                    .doesNotContain(" th:", "<Alex>");
            if (template == MailTemplate.VERIFY || template == MailTemplate.RESET) {
                assertThat(html).contains("href=\"https://example.org/token\"", "15 minutes");
            }
        }
    }

    @Test
    void supportsTextAndAttachments() throws Exception {
        mail.send("user@example.org", "Note", "Hello");
        assertThat(sender.sent.getContent()).isEqualTo("Hello");
        mail.send(
                "user@example.org",
                "Note",
                "Hello",
                new MailService.Attachment("note.txt", new ByteArrayResource(new byte[] {1})));
        Multipart root = (Multipart) sender.sent.getContent();
        assertThat(root.getBodyPart(1).getFileName()).isEqualTo("note.txt");
    }
}
