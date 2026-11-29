package br.com.bikinho.api.comum;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Todos os controllers da API ficam sob /api/v1. */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    public static final String PREFIXO = "/api/v1";

    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        configurer.addPathPrefix(PREFIXO,
                HandlerTypePredicate.forBasePackage("br.com.bikinho.api").and(HandlerTypePredicate.forAnnotation(RestController.class)));
    }
}
