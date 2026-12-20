package com.moa.backend.global.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration(proxyBeanMethods = false)
@OpenAPIDefinition(info = @Info(title = "MOA API", version = "0.0.1-SNAPSHOT"), security = @SecurityRequirement(name = "moaBearer"))
@SecurityScheme(name = "moaBearer", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class SwaggerConfig {

    @Bean
    OpenApiCustomizer publicAuthEndpoints() {
        return api -> {
            for (String path : List.of("/api/v1/auth/webex/start", "/api/v1/auth/webex/callback", "/api/v1/auth/signup", "/api/v1/auth/login")) {
                if (api.getPaths().containsKey(path)) {
                    api.getPaths().get(path).readOperations().forEach(operation -> operation.setSecurity(List.of()));
                }
            }
        };
    }
}
