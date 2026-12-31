package com.mayeconcept.skeleton.infrastructure.mail;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.InputStreamSource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

@Service
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "true")
public class MailService {
    private final JavaMailSender sender;
    private final String from;
    private final String appName;
    private final SpringTemplateEngine engine = new SpringTemplateEngine();

    public MailService(
            JavaMailSender sender,
            @Value("${app.mail.from}") String from,
            @Value("${spring.application.name}") String appName) {
        Assert.hasText(from, "MAIL_FROM is required when mail is enabled");
        this.sender = sender;
        this.from = from;
        this.appName = appName;
        var resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/emails/");
        resolver.setSuffix(".html");
        resolver.setCharacterEncoding("UTF-8");
        engine.setTemplateResolver(resolver);
    }

    public record Attachment(String filename, InputStreamSource source) {}

    public void send(String to, String subject, String text, Attachment... attachments) {
        send(to, subject, text, null, Map.of(), attachments);
    }

    public void send(
            String to,
            String subject,
            String text,
            MailTemplate template,
            Map<String, Object> variables,
            Attachment... attachments) {
        sender.send(message -> {
            var mail =
                    new MimeMessageHelper(
                            message, template != null || attachments.length > 0, "UTF-8");
            mail.setValidateAddresses(true);
            mail.setFrom(from);
            mail.setTo(to);
            mail.setSubject(subject);
            if (template == null) {
                mail.setText(text);
            } else {
                var context = new Context();
                context.setVariables(variables);
                context.setVariable("appName", appName);
                context.setVariable("subject", subject);
                mail.setText(text, engine.process(template.view, context));
            }
            for (var attachment : attachments) {
                mail.addAttachment(attachment.filename(), attachment.source());
            }
        });
    }
}
