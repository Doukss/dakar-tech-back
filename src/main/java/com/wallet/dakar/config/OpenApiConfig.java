package com.wallet.dakar.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Dakar-Tech Wallet API")
                        .version("1.0.0")
                        .description("API REST pour l'application de gestion financière Dakar-Tech Wallet. Permet la gestion de portefeuilles, virements, suivi des prêts, remboursements et calcul de score de solvabilité.")
                        .contact(new Contact()
                                .name("Support Technique Dakar-Tech")
                                .email("tech@dakartech-wallet.sn")));
    }
}
