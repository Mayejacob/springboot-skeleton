package com.mayeconcept.skeleton.job;

import com.mayeconcept.skeleton.event.EmailEvent;
import com.mayeconcept.skeleton.infrastructure.mail.MailService;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "true")
public class EmailJob {
    private final MailService mail;

    private final java.util.Optional<NotificationQueue> queue;

    public EmailJob(MailService mail, java.util.Optional<NotificationQueue> queue) {
        this.queue = queue;
        this.mail = mail;
    }

    @Async("emailExecutor")
    @TransactionalEventListener
    public void deliver(EmailEvent event) {
        if (queue.isPresent() && !event.variables().containsKey("actionUrl")) {
            queue.get().enqueue(event);
            return;
        }
        for (int i = 0; i < 3; i++) {
            try {
                mail.send(
                        event.to(),
                        event.subject(),
                        event.text(),
                        event.template(),
                        event.variables());
                return;
            } catch (org.springframework.mail.MailException ex) {
                if (i == 2) {
                    LoggerFactory.getLogger(getClass())
                            .error("Delivery failed for {}", event.template());
                    return;
                }
                try {
                    Thread.sleep(500L << i);
                } catch (InterruptedException stop) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }
}
