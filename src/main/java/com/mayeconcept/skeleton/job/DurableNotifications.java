package com.mayeconcept.skeleton.job;

import com.mayeconcept.skeleton.event.EmailEvent;
import com.mayeconcept.skeleton.infrastructure.mail.*;
import java.util.*;
import org.jobrunr.jobs.annotations.Job;
import org.jobrunr.scheduling.JobScheduler;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        name = {"app.jobs", "app.mail.enabled"},
        havingValue = "true")
public class DurableNotifications implements NotificationQueue {
    private final JobScheduler jobs;
    private final MailService mail;

    public DurableNotifications(JobScheduler jobs, MailService mail) {
        this.jobs = jobs;
        this.mail = mail;
    }

    public void enqueue(EmailEvent event) {
        if (event.template() != MailTemplate.WELCOME
                && event.template() != MailTemplate.PASSWORD_CHANGED)
            throw new IllegalArgumentException("Sensitive mail cannot be persisted");
        String name = (String) event.variables().get("name");
        String template = event.template().name();
        String to = event.to();
        String title = event.subject();
        jobs.enqueue(event.deliveryId(), () -> send(to, title, template, name));
    }

    @Job(name = "Account notification", retries = 3)
    public void send(String to, String title, String template, String name) {
        mail.send(to, title, title, MailTemplate.valueOf(template), Map.of("name", name));
    }
}
