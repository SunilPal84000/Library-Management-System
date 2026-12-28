package com.library.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "LibraNova Smart Library Management System API",
                version = "1.0.0",
                description = "Enterprise REST API for Library Circulation, Inventory, Fines, Payments, Receipts, and Reporting",
                contact = @Contact(name = "LibraNova (Developed by Sunil Pal Developer)", email = "admin@library.edu")
        ),
        security = @SecurityRequirement(name = "bearerAuth")
)
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        description = "Paste JWT token obtained from POST /api/auth/login"
)
public class OpenApiConfig {
}
