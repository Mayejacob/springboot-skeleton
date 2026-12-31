package com.mayeconcept.skeleton.infrastructure.ratelimit;

import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class Limits {
    private final Buckets buckets;
    private final boolean enabled;
    private final int general, login, register, recovery;

    public Limits(
            Buckets buckets,
            @Value("${app.rate.enabled}") boolean enabled,
            @Value("${RATE_GENERAL:120}") int general,
            @Value("${RATE_LOGIN:5}") int login,
            @Value("${RATE_REGISTER:5}") int register,
            @Value("${RATE_RECOVERY:3}") int recovery) {
        this.buckets = buckets;
        this.enabled = enabled;
        this.general = general;
        this.login = login;
        this.register = register;
        this.recovery = recovery;
    }

    public long waitSeconds(String key, String action) {
        if (!enabled) return 0;
        int count =
                switch (action) {
                    case "register" -> register;
                    case "login" -> login;
                    case "resend-verification", "forgot-password" -> recovery;
                    default -> general;
                };
        int minutes =
                action.equals("forgot-password") || action.equals("resend-verification") ? 15 : 1;
        var probe =
                buckets.get(action + ":" + key, count, Duration.ofMinutes(minutes))
                        .tryConsumeAndReturnRemaining(1);
        return probe.isConsumed()
                ? 0
                : Math.max(1, (probe.getNanosToWaitForRefill() + 999999999) / 1000000000);
    }
}
