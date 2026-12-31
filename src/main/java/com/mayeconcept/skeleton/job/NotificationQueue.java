package com.mayeconcept.skeleton.job;

import com.mayeconcept.skeleton.event.EmailEvent;

public interface NotificationQueue {
    void enqueue(EmailEvent event);
}
