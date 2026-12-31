package com.mayeconcept.skeleton.infrastructure.http;

import com.mayeconcept.skeleton.common.exception.Problem;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class HttpClientConfig {
    @Bean
    @Scope("prototype")
    public RestClient.Builder integrationClient() {
        var factory =
                new JdkClientHttpRequestFactory(
                        HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(10));
        return RestClient.builder()
                .requestFactory(factory)
                .defaultStatusHandler(
                        s -> s.isError(),
                        (req, res) -> {
                            throw new Problem(HttpStatus.BAD_GATEWAY, "UPSTREAM_ERROR");
                        });
    }
}
