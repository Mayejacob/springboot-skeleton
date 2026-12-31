package com.mayeconcept.skeleton.infrastructure.mail;

public enum MailTemplate {
    WELCOME("welcome"),
    VERIFY("verify"),
    RESET("reset"),
    PASSWORD_CHANGED("password-changed");

    final String view;

    MailTemplate(String view) {
        this.view = view;
    }
}
