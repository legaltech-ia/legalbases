package com.tys.legalbases.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;

/**
 * El cliente de Bedrock con el que se embebe el OKF.
 *
 * <p>Las credenciales las resuelve la cadena por omisión, igual que en legal y al
 * contrario que {@link S3Config}: en local el contenedor monta {@code ~/.aws} en solo
 * lectura y las lee del perfil, y en la demo las entrega el rol de la instancia. Así
 * ninguna llave de Bedrock viaja por el entorno ni se ve en {@code docker inspect}.
 */
@Configuration
public class EmbeddingConfig {

    @Value("${aws.bedrock.region}")
    private String region;

    @Bean
    public BedrockRuntimeClient bedrockRuntimeClient() {
        return BedrockRuntimeClient.builder()
                .region(Region.of(region))
                .credentialsProvider(DefaultCredentialsProvider.create())
                .build();
    }
}
