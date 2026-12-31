package com.mayeconcept.skeleton.event;

import com.mayeconcept.skeleton.infrastructure.mail.MailTemplate;
import java.util.Map;

public record EmailEvent(
        java.util.UUID deliveryId,
        String to,
        String subject,
        String text,
        MailTemplate template,
        Map<String, Object> variables) {
    public EmailEvent(
            String to,
            String subject,
            String text,
            MailTemplate template,
            Map<String, Object> variables) {
        this(java.util.UUID.randomUUID(), to, subject, text, template, Map.copyOf(variables));
    }

    @Override
    public String toString() {
        return template.name();
    }
}
