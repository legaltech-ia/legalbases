package com.tys.legalbases.knowledge;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Fija la forma de {@code legal_bases.knowledge_nodes}: que Flyway la crea y que su
 * unicidad es el par oficina-concepto. Va por JDBC crudo y no por JPA porque lo que
 * se mide es la migracion, no el mapeo de una entidad.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Transactional
@TestPropertySource(properties = {
        "LEGALBASES_AWS_ACCESSKEY=test",
        "LEGALBASES_AWS_SECRETKEY=test",
        // default_schema solo manda en Hibernate; estas sentencias van sin cualificar,
        // igual que en produccion lo hace currentSchema en la URL.
        "spring.datasource.hikari.schema=legal_bases",
})
class KnowledgeNodeMigrationTest {

    /** El esquema lo crea el script: Flyway corre dentro de el, no lo inventa. */
    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withInitScript("testcontainers-init/legal-bases-schema.sql");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void theKnowledgeNodesTableExistsInLegalBasesSchema() {
        Integer tables = jdbcTemplate.queryForObject("""
                SELECT count(*) FROM information_schema.tables
                 WHERE table_schema = 'legal_bases' AND table_name = 'knowledge_nodes'
                """, Integer.class);

        assertThat(tables).isEqualTo(1);
    }

    /** Varias oficinas tienen el mismo concepto: la clave es el par, no el concepto solo. */
    @Test
    void twoOfficesCanHoldTheSameConceptId() {
        insertNode("inspeccion-primera", "fallo-comparendo", "workspaces/inspeccion-primera/formatos/fallo-comparendo/index.md");
        insertNode("inspeccion-segunda", "fallo-comparendo", "workspaces/inspeccion-segunda/formatos/fallo-comparendo/index.md");

        Integer nodes = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM knowledge_nodes WHERE concept_id = 'fallo-comparendo'", Integer.class);
        assertThat(nodes).isEqualTo(2);

        assertThatThrownBy(() -> insertNode(
                "inspeccion-primera", "fallo-comparendo", "workspaces/inspeccion-primera/otra/ruta.md"))
                .isInstanceOf(DuplicateKeyException.class);
    }

    /**
     * La coordenada del override (oficina, instancia, inspector) vive dentro de
     * {@code source_key}: es la forma que reconoce {@code InspectorTemplateService} para que
     * el barrido del bundle no pode una fila sin fichero detras. Si la columna no da la
     * talla, Postgres no recorta: el INSERT falla con {@code value too long} y la fila
     * nunca llega.
     *
     * <p>Usa las coordenadas de una ruta de override real del bundle, no una de juguete,
     * porque es la longitud lo que se mide: su {@code source_key} son 125 caracteres y su
     * {@code concept_id} —el slug de esa ruta— son 116. Con la columna en 100, que es la
     * forma que tenia legalcase antes de V10, esto revienta. Y {@code ddl-auto: validate}
     * no compara longitudes, asi que el arranque no lo veria.
     */
    @Test
    void anInspectorOverrideKeepsItsSourceKeyShape() {
        String conceptId = "workspaces-inspeccion-convivencia-y-paz-instancias-17001-icp-"
                + "inspectores-ejemplo-inspector-formatos-fallo-comparendo";
        String sourceKey = "workspaces/inspeccion-convivencia-y-paz/instancias/17001-icp/inspectores/"
                + "ejemplo-inspector/formatos/fallo-comparendo/index.md";
        assertThat(conceptId).hasSizeGreaterThan(100);

        insertNode("inspeccion-convivencia-y-paz", conceptId, sourceKey);

        String stored = jdbcTemplate.queryForObject(
                "SELECT source_key FROM knowledge_nodes WHERE concept_id = ?", String.class, conceptId);
        assertThat(stored).isEqualTo(sourceKey);
    }

    private void insertNode(String workspaceType, String conceptId, String sourceKey) {
        jdbcTemplate.update("""
                INSERT INTO knowledge_nodes (concept_id, title, concept_type, brain_id, workspace_type, source_key)
                VALUES (?, 'Fallo de comparendo', 'formato', 'derecho-policia-convivencia', ?, ?)
                """, conceptId, workspaceType, sourceKey);
    }
}
