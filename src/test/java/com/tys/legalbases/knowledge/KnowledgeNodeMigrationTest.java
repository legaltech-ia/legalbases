package com.tys.legalbases.knowledge;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.FileCopyUtils;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Fija la forma de {@code legal_bases.knowledge_nodes}: que Flyway la crea, que su unicidad
 * es el par oficina-concepto y que la copia de overrides trae lo que debe. Casi todo va por
 * JDBC crudo porque lo que se mide es la migracion, no el mapeo de una entidad; la unica
 * excepcion es {@link #twoOfficesSharingAConceptIdOverwriteEachOtherThroughJpa()}, que mide
 * precisamente la distancia entre lo que la tabla permite y lo que el mapeo hace con ello.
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
        // El sync del bundle no se dispara aqui: llenaria la tabla de nodos reales y
        // lo que se mide es la migracion.
        "okf.sync-on-startup=false",
})
class KnowledgeNodeMigrationTest {

    // pgvector y no postgres a secas: el almacen de conceptos OKF arranca con
    // CREATE EXTENSION vector, asi que una imagen sin la extension tumba el contexto.
    private static final DockerImageName PGVECTOR = DockerImageName
            .parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres");

    /** El esquema lo crea el script: Flyway corre dentro de el, no lo inventa. */
    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(PGVECTOR)
            .withInitScript("testcontainers-init/legal-bases-schema.sql");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private KnowledgeNodeRepository repository;

    @Test
    void theKnowledgeNodesTableExistsInLegalBasesSchema() {
        Integer tables = jdbcTemplate.queryForObject("""
                SELECT count(*) FROM information_schema.tables
                 WHERE table_schema = 'legal_bases' AND table_name = 'knowledge_nodes'
                """, Integer.class);

        assertThat(tables).isEqualTo(1);
    }

    /**
     * El almacen de conceptos OKF lo declara una migracion, y no el arranque de un
     * servicio.
     *
     * <p>Hasta el 27 nov 2026 lo creaba el {@code initializeSchema(true)} de `legal`. Al
     * dejar `legal` de buscar el OKF, ese bean se queda sin DDL y <b>nadie</b> crearia la
     * tabla: en un entorno nuevo el almacen se quedaria a cero y el unico aviso seria el
     * {@code log.error} del barrido. Vive en {@code public} --el esquema que
     * {@code PgVectorStore} asume-- y no en {@code legal_bases}, asi que se comprueba por
     * su nombre cualificado.
     */
    @Test
    void theOkfEmbeddingsTableIsDeclaredByAMigrationAndNotByAServiceStartup() {
        Integer tables = jdbcTemplate.queryForObject("""
                SELECT count(*) FROM information_schema.tables
                 WHERE table_schema = 'public' AND table_name = 'okf_concepts_embeddings'
                """, Integer.class);

        assertThat(tables).as("public.okf_concepts_embeddings no existe: nadie la crea").isEqualTo(1);
    }

    /**
     * Y con la dimension que embebe Titan. Un {@code vector(n)} distinto no da un error de
     * tipos al arrancar: lo da en el primer INSERT, cerebro a cerebro, dentro del
     * {@code Advisory} del barrido, que lo registra como WARN y deja el servicio verde con
     * la tabla vacia.
     */
    @Test
    void theEmbeddingColumnHolds1024Dimensions() {
        // Tipo y dimension por separado: `format_type` cualifica o no segun el search_path
        // de quien pregunta, y eso no es lo que se mide.
        assertThat(jdbcTemplate.queryForMap("""
                SELECT t.typname AS tipo, a.atttypmod AS dimensiones
                  FROM pg_attribute a
                  JOIN pg_class c ON c.oid = a.attrelid
                  JOIN pg_namespace n ON n.oid = c.relnamespace
                  JOIN pg_type t ON t.oid = a.atttypid
                 WHERE n.nspname = 'public' AND c.relname = 'okf_concepts_embeddings'
                   AND a.attname = 'embedding'
                """))
                .containsEntry("tipo", "vector")
                .containsEntry("dimensiones", 1024);
    }

    /**
     * Y se puede volver a correr sobre una base donde ya existe sin tocar una fila, que es
     * el caso real: la tabla lleva meses con los embeddings de once cerebros dentro.
     */
    @Test
    void declaringTheOkfEmbeddingsTableTwiceKeepsItsRows() throws IOException {
        jdbcTemplate.update("""
                INSERT INTO public.okf_concepts_embeddings (content, metadata, embedding)
                VALUES ('procedimiento del despacho', '{}'::json, ?::public.vector)
                """, "[" + "0,".repeat(1023) + "0]");

        jdbcTemplate.execute(migrationSql("V4__okf_concepts_embeddings.sql"));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM public.okf_concepts_embeddings", Integer.class)).isEqualTo(1);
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

    /**
     * La base permite dos oficinas con el mismo concepto; el mapeo de JPA no lo aprovecha.
     * Las dos cosas son ciertas, y esta fija la que de verdad corre: por el camino de
     * {@code findById(conceptId)} —el que usa {@code KnowledgeGraphSyncService} para decidir
     * si upsertea o crea— la segunda oficina <b>sobrescribe</b> la fila de la primera en vez
     * de añadir la suya, porque la identidad de JPA es solo {@code concept_id} y no el par.
     *
     * <p>Es lo contrario de lo que promete {@link #twoOfficesCanHoldTheSameConceptId()}, y por
     * eso se escribe: hacer la identidad compuesta ({@code @IdClass}) es su propio ticket, y
     * hasta entonces esto es el comportamiento, no el esquema. Hoy no muerde porque el
     * {@code concept_id} de lo especifico de una oficina ya lleva la oficina dentro
     * ({@code ws-inst-insp-key}): medidas 91 filas con 91 conceptos distintos, sin colisiones.
     */
    @Test
    void twoOfficesSharingAConceptIdOverwriteEachOtherThroughJpa() {
        String concepto = "fallo-comparendo";
        insertNode("inspeccion-primera", concepto, "workspaces/inspeccion-primera/formatos/fallo-comparendo/index.md");

        // El camino del sync: busca por concepto, encuentra la fila de la OTRA oficina y la reusa.
        KnowledgeNodeEntity reused = repository.findById(concepto).orElseGet(KnowledgeNodeEntity::new);
        assertThat(reused.getWorkspaceType()).isEqualTo("inspeccion-primera");

        reused.setWorkspaceType("inspeccion-segunda");
        reused.setSourceKey("workspaces/inspeccion-segunda/formatos/fallo-comparendo/index.md");
        repository.saveAndFlush(reused);

        assertThat(jdbcTemplate.queryForList(
                "SELECT workspace_type FROM knowledge_nodes WHERE concept_id = ? ORDER BY workspace_type",
                String.class, concepto))
                .as("la segunda oficina sobrescribio a la primera en vez de quedar al lado")
                .containsExactly("inspeccion-segunda");
    }

    /**
     * Lo que {@code V3__copy_inspector_overrides.sql} tiene que traer y lo que NO.
     *
     * <p>Hoy la base en marcha tiene cero overrides reales, asi que una prueba del tipo
     * «cuenta en el origen = cuenta en el destino» pasaria con 0 = 0 sin medir nada. Lo que
     * mide es sembrar las dos formas: un override de verdad —cuatro segmentos bajo
     * {@code formatos/}— y un fichero del bundle que el selector del plan si capturaba
     * ({@code formatos/README.md}). Ese segundo si se copiara, legalbases escribiria la misma
     * fila otra vez al sincronizar el bundle y {@code findBySourceKey} reventaria al leer.
     */
    @Test
    void theInspectorOverridesSurvivedTheMove() throws IOException {
        String override = "workspaces/inspeccion-convivencia-y-paz/instancias/17001-icp/inspectores/"
                + "ejemplo-inspector/formatos/fallo-comparendo/index.md";
        String bundleFile = "workspaces/inspeccion-convivencia-y-paz/instancias/17001-icp/inspectores/"
                + "ejemplo-inspector/formatos/README.md";
        assertThat(InspectorTemplateService.isPersonalOverride(override)).isTrue();
        assertThat(InspectorTemplateService.isPersonalOverride(bundleFile)).isFalse();

        createLegacyKnowledgeNodes();
        insertLegacyNode("inspeccion-convivencia-y-paz", "override-concepto", override);
        insertLegacyNode("inspeccion-convivencia-y-paz", "readme-concepto", bundleFile);

        jdbcTemplate.execute(copyMigrationSql());

        assertThat(copiedSourceKeys()).containsExactly(override);
    }

    /** La copia se repite sin duplicar: Flyway no la reejecuta, pero un rollback manual si. */
    @Test
    void copyingTwiceLeavesOneRowPerOverride() throws IOException {
        String override = "workspaces/inspeccion-convivencia-y-paz/instancias/17001-icp/inspectores/"
                + "otro-inspector/formatos/acta-firmeza/index.md";
        createLegacyKnowledgeNodes();
        insertLegacyNode("inspeccion-convivencia-y-paz", "otro-override-concepto", override);

        jdbcTemplate.execute(copyMigrationSql());
        jdbcTemplate.execute(copyMigrationSql());

        assertThat(copiedSourceKeys()).containsExactly(override);
    }

    private java.util.List<String> copiedSourceKeys() {
        return jdbcTemplate.queryForList(
                "SELECT source_key FROM knowledge_nodes WHERE source_key LIKE 'workspaces/%/instancias/%' ORDER BY source_key",
                String.class);
    }

    private static String copyMigrationSql() throws IOException {
        return migrationSql("V3__copy_inspector_overrides.sql");
    }

    private static String migrationSql(String fileName) throws IOException {
        ClassPathResource migration = new ClassPathResource("db/migration/" + fileName);
        return FileCopyUtils.copyToString(
                new InputStreamReader(migration.getInputStream(), StandardCharsets.UTF_8));
    }

    /** El origen tal como lo dejaron V7 y V10 de legalcase; aqui no existe hasta que se crea. */
    private void createLegacyKnowledgeNodes() {
        jdbcTemplate.execute("CREATE SCHEMA IF NOT EXISTS oficina_inspeccion_convivencia_paz");
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS oficina_inspeccion_convivencia_paz.legal_knowledge_nodes (
                    concept_id      VARCHAR(255) PRIMARY KEY,
                    title           VARCHAR(255) NOT NULL,
                    concept_type    VARCHAR(50)  NOT NULL,
                    brain_id        VARCHAR(100) NOT NULL,
                    workspace_type  VARCHAR(100) NOT NULL,
                    ia_enabled      BOOLEAN      NOT NULL DEFAULT FALSE,
                    last_verified   DATE,
                    version         VARCHAR(10),
                    metadata_config JSONB        NOT NULL DEFAULT '{}'::jsonb,
                    document_body   TEXT,
                    links_to        JSONB        NOT NULL DEFAULT '[]'::jsonb,
                    source_key      VARCHAR(500) NOT NULL,
                    synced_at       TIMESTAMP    NOT NULL DEFAULT now()
                )
                """);
    }

    private void insertLegacyNode(String workspaceType, String conceptId, String sourceKey) {
        jdbcTemplate.update("""
                INSERT INTO oficina_inspeccion_convivencia_paz.legal_knowledge_nodes
                    (concept_id, title, concept_type, brain_id, workspace_type, source_key)
                VALUES (?, 'Plantilla del inspector', 'formato', 'derecho-policia-convivencia', ?, ?)
                """, conceptId, workspaceType, sourceKey);
    }

    private void insertNode(String workspaceType, String conceptId, String sourceKey) {
        jdbcTemplate.update("""
                INSERT INTO knowledge_nodes (concept_id, title, concept_type, brain_id, workspace_type, source_key)
                VALUES (?, 'Fallo de comparendo', 'formato', 'derecho-policia-convivencia', ?, ?)
                """, conceptId, workspaceType, sourceKey);
    }

    /**
     * El playbook de un abogado sin oficina se guarda de verdad. La prueba va contra Postgres y
     * no con un repositorio simulado porque lo que fallaba era la tabla, no el mapeo: con
     * {@code brain_id} y {@code workspace_type} sin poner, seis pruebas unitarias verdes y la
     * primera peticion real devolvia 500 (medido en vivo el 15 dic 2026). Una persona no tiene
     * area ni clase de oficina, y eso se dice con el centinela {@code global} de la V2:
     * {@code workspace_type} no puede ser nulo porque es la mitad de la clave primaria.
     */
    @Test
    void aPersonalPlaybookPersistsUnderTheNoOfficeSentinel() {
        KnowledgeNodeEntity node = new KnowledgeNodeEntity();
        node.setConceptId("persona-3f2b9c14-formato-demanda-restitucion");
        node.setSourceKey("people/3f2b9c14/formatos/demanda-restitucion/index.md");
        node.setConceptType("formato");
        node.setTitle("Mi playbook");
        node.setDocumentBody("# Mi playbook");
        node.setBrainId("global");
        node.setWorkspaceType("global");

        KnowledgeNodeEntity saved = repository.saveAndFlush(node);

        assertThat(saved.getBrainId()).isEqualTo("global");
        assertThat(repository.findBySourceKey(node.getSourceKey())).isPresent();
    }
}
