package com.tys.legalbases.config;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * El almacén de conceptos OKF. Sigue en el esquema {@code public} —el que
 * {@code PgVectorStore} asume— y no en {@code legal_bases}: las tablas de
 * embeddings son terreno compartido de la plataforma y no se mudan con el código.
 */
@Configuration
public class VectorStoreConfig {

    @Bean("vectorOkfConcepts")
    public PgVectorStore vectorStoreOkfConcepts(
            JdbcTemplate jdbcTemplate,
            @Qualifier("bedrockEmbedding") EmbeddingModel embeddingModel) {
        return PgVectorStore.builder(jdbcTemplate, embeddingModel)
                .vectorTableName("okf_concepts_embeddings")
                .dimensions(1024)
                // Sin DDL: la tabla la declara V4__okf_concepts_embeddings.sql.
                // CREATE EXTENSION / CREATE TABLE / CREATE INDEX sin cualificar y en paralelo
                // no son seguras en Postgres, y en la demo los dos servicios arrancan juntos.
                .initializeSchema(false)
                .build();
    }
}
