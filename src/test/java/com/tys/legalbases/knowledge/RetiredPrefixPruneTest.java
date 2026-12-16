package com.tys.legalbases.knowledge;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Un prefijo retirado se lleva sus nodos, y nada más.
 *
 * <p>La poda del barrido solo visita los subdirectorios que escanea, así que renombrar el eje
 * deja los del nombre viejo vivos y sin fichero que nadie pueda corregir. Medido el 15 dic
 * 2026, tras pasar {@code rol/} a {@code professional-role/}: 15 nodos huérfanos en la tabla
 * y <b>62</b> fragmentos suyos en {@code okf_concepts_embeddings}, más que los 57 del eje
 * nuevo. Una búsqueda de conceptos podía servir la plantilla anterior a la v1.2.0.
 *
 * <p>El playbook de un abogado vive fuera del barrido a propósito: no puede caer con ellos.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Transactional
@TestPropertySource(properties = {
        "LEGALBASES_AWS_ACCESSKEY=test",
        "LEGALBASES_AWS_SECRETKEY=test",
        "spring.datasource.hikari.schema=legal_bases",
        "okf.sync-on-startup=false",
})
class RetiredPrefixPruneTest {

    private static final DockerImageName PGVECTOR = DockerImageName
            .parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(PGVECTOR)
            .withInitScript("testcontainers-init/legal-bases-schema.sql");

    @Autowired
    private KnowledgeNodeRepository repository;

    @Test
    void aRetiredPrefixLosesItsNodes() {
        repository.saveAndFlush(node("roles-profesionales-inspector-policia-plantillas-fallo-comparendo",
                "rol/inspector-policia/plantillas/fallo-comparendo.yaml"));

        assertThat(repository.deleteBySourceKeyPrefix("rol")).isEqualTo(1);
        assertThat(repository.findBySourceKeyStartingWith("rol/")).isEmpty();
    }

    @Test
    void theRenamedAxisKeepsItsNodes() {
        repository.saveAndFlush(node("professional-role-inspector-policia-plantillas-fallo-comparendo",
                "professional-role/inspector-policia/plantillas/fallo-comparendo.yaml"));

        repository.deleteBySourceKeyPrefix("rol");

        assertThat(repository.findBySourceKeyStartingWith("professional-role/")).hasSize(1);
    }

    /** `people/` no lo barre nadie: si la poda lo alcanzara, borraría el playbook de un abogado. */
    @Test
    void aPersonalPlaybookSurvivesTheRetirement() {
        repository.saveAndFlush(node("persona-3f2b9c14-formato-fallo-comparendo",
                "people/3f2b9c14/formatos/fallo-comparendo/index.md"));

        repository.deleteBySourceKeyPrefix("rol");

        assertThat(repository.findBySourceKeyStartingWith("people/")).hasSize(1);
    }

    private static KnowledgeNodeEntity node(String conceptId, String sourceKey) {
        KnowledgeNodeEntity node = new KnowledgeNodeEntity();
        node.setConceptId(conceptId);
        node.setSourceKey(sourceKey);
        node.setConceptType("plantilla");
        node.setTitle("Fallo de comparendo");
        node.setDocumentBody("# Fallo");
        node.setBrainId("global");
        node.setWorkspaceType("global");
        return node;
    }
}
