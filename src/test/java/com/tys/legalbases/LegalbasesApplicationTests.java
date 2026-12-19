package com.tys.legalbases;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Que el contexto arranque es lo unico que ve un bean mal cableado o una columna
 * que la entidad declara y el esquema no tiene: los tests unitarios siguen verdes
 * porque construyen a mano.
 *
 * <p>Llevaba rojo con {@code claims to not accept jdbcUrl,
 * ${LEGALBASES_SPRING_DATASOURCE_URL}} —un placeholder sin resolver, no «pide
 * Docker»—. Ahora levanta el suyo. Con {@code ddl-auto: validate} el esquema lo
 * monta Flyway, asi que esto es lo unico que comprueba que las migraciones describen
 * todas las entidades —las seis de {@code V1} mas la de nodos de {@code V2}—: una
 * columna que la entidad declara y la migracion no tiene tumba el arranque aqui, y
 * en ningun otro sitio.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
// Las credenciales de AWS y el puerto son placeholders de entorno sin valor por
// defecto; aqui no se llama a S3 ni se abre puerto.
@TestPropertySource(properties = {
		"LEGALBASES_AWS_ACCESSKEY=test",
		"LEGALBASES_AWS_SECRETKEY=test",
		// default_schema solo manda en Hibernate; hay SQL crudo por JdbcTemplate en el
		// arranque que escribe sin cualificar, igual que en produccion lo hace
		// currentSchema en la URL.
		"spring.datasource.hikari.schema=legal_bases",
		// El sync del bundle OKF no se dispara aqui: lo que se mide es que el contexto arranca.
		"okf.sync-on-startup=false",
})
class LegalbasesApplicationTests {

	// pgvector y no postgres a secas: el almacen de conceptos OKF arranca con
	// CREATE EXTENSION vector, asi que una imagen sin la extension tumba el contexto.
	private static final DockerImageName PGVECTOR = DockerImageName
			.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres");

	@Container
	@ServiceConnection
	// El esquema lo crea el script: ddl-auto crea tablas, no esquemas.
	static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(PGVECTOR)
			.withInitScript("testcontainers-init/legal-bases-schema.sql");

	@Test
	void contextLoads() {
	}

}
