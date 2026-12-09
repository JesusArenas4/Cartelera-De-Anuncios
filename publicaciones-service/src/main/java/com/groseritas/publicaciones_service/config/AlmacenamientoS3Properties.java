package com.groseritas.publicaciones_service.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "almacenamiento.s3")
public record AlmacenamientoS3Properties(
        String endpoint,
        String region,
        String accessKey,
        String secretKey,
        String bucket,
        boolean crearBucketAutomaticamente
) {
}