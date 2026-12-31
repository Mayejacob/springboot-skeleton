package com.mayeconcept.skeleton;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class SkeletonApplication {

    public static void main(String[] args) {
        var context = SpringApplication.run(SkeletonApplication.class, args);
        String command = context.getEnvironment().getProperty("app.command", "serve");
        if (command.equals("seed") || command.equals("migrate")) {
            try (context) {
                if (command.equals("seed"))
                    context.getBean(com.mayeconcept.skeleton.seeder.SeederRunner.class).seed();
            }
        }
    }
}
