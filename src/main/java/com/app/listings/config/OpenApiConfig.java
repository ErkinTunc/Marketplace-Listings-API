package com.app.listings.config;

import io.swagger.v3.oas.models.info.Info;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.reflect.Method;

/**
 * Defines separate OpenAPI documentation groups for V1 and V2.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public GroupedOpenApi listingsV1OpenApi() {
        return GroupedOpenApi.builder()
                .group("listings-v1")
                .pathsToMatch("/listings", "/listings/**")
                .addOpenApiMethodFilter(method -> hasVersion(method, "1"))
                .addOpenApiCustomizer(openApi -> openApi.info(
                        new Info().title("Listings API V1").version("1")))
                .build();
    }

    @Bean
    public GroupedOpenApi listingsV2OpenApi() {
        return GroupedOpenApi.builder()
                .group("listings-v2")
                .pathsToMatch("/listings", "/listings/**")
                .addOpenApiMethodFilter(method -> hasVersion(method, "2"))
                .addOpenApiCustomizer(openApi -> openApi.info(
                        new Info().title("Listings API V2").version("2")))
                .build();
    }

    private boolean hasVersion(Method method, String version) {
        RequestMapping mapping = AnnotatedElementUtils
                .findMergedAnnotation(method, RequestMapping.class);

        return mapping != null && mapping.version().equals(version);
    }
}