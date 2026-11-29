package br.com.bikinho.api;

import org.springframework.boot.SpringApplication;

/** Sobe a API local com um PostGIS descartável em container: ./mvnw spring-boot:test-run */
public class TestApiApplication {

    public static void main(String[] args) {
        SpringApplication.from(ApiApplication::main).with(TestcontainersConfiguration.class)
                .run(args);
    }
}
