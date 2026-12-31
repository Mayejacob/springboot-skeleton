package com.mayeconcept.skeleton.controller;

import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.info.BuildProperties;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {
    private final boolean docs;
    private final boolean swagger;

    private final String version;

    public HomeController(
            Optional<BuildProperties> build,
            @Value("${springdoc.api-docs.enabled}") boolean docs,
            @Value("${springdoc.swagger-ui.enabled}") boolean swagger) {
        this.version = build.map(BuildProperties::getVersion).orElse(null);
        this.docs = docs;
        this.swagger = docs && swagger;
    }

    @GetMapping("/")
    public String home(
            Model model,
            @Value("${spring.application.name}") String name,
            @Value("${app.github-url}") String github) {
        model.addAttribute("name", name);
        model.addAttribute("version", version);
        model.addAttribute("docs", docs);
        model.addAttribute("swagger", swagger);
        model.addAttribute(
                "github",
                github.matches("https://github[.]com/[a-zA-Z0-9-]+/[a-zA-Z0-9_.-]+/?")
                        ? github
                        : null);
        return "home";
    }

    @GetMapping("/postman.json")
    public ResponseEntity<Resource> collection() {
        if (!docs) return ResponseEntity.notFound().build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"skeleton.postman_collection.json\"")
                .body(new ClassPathResource("collections/skeleton.postman_collection.json"));
    }
}
