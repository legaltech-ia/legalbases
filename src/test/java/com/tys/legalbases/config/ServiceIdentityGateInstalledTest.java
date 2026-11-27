package com.tys.legalbases.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Que el filtro refuse bien no basta: lo que convierte la pieza en puerta es estar <b>instalada</b>
 * sobre todas las rutas, y eso hoy es el comportamiento por omisión de Spring Boot al registrar un
 * bean {@code Filter}, no una afirmación de nadie.
 *
 * <p>Esta prueba es esa afirmación. Un {@code FilterRegistrationBean} con {@code addUrlPatterns}
 * más estrecho, un {@code setEnabled(false)}, un {@code shouldNotFilter} sobrescrito o mover la
 * clase fuera del paquete escaneado dejan verdes las unitarias del filtro y vuelven a servir el OKF
 * sin credencial. Aquí la petición atraviesa la cadena de filtros que el contenedor registró —no un
 * filtro construido a mano—, así que cualquiera de los cuatro se pone rojo.
 *
 * <p>Con {@code MockMvc} y no con {@code RANDOM_PORT} + {@code TestRestTemplate} porque en esta
 * máquina el loopback está bloqueado y ese bean no se puede ni construir ({@code IOException:
 * Unable to establish loopback connection}); es el mismo fallo de entorno que tumba
 * {@code IaIntegrationApplicationTests} en legal. {@code MockMvc} aplica las mismas registraciones
 * de filtro —sus patrones de URL y su {@code enabled}— sin abrir un socket.
 */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "LEGALBASES_AWS_ACCESSKEY=test",
        "LEGALBASES_AWS_SECRETKEY=test",
        // El contexto web SI vincula server.port, y el yaml lo deja como placeholder de entorno.
        "LEGALBASES_SERVER_PORT=0",
        "spring.datasource.hikari.schema=legal_bases",
        "okf.sync-on-startup=false",
        // El barrido de embeddings llamaria a Bedrock de verdad; aqui se mide la puerta.
        "sync-vector-enabled=false",
        "legalbases.service-identity.token=" + ServiceIdentityGateInstalledTest.TOKEN,
})
class ServiceIdentityGateInstalledTest {

    static final String TOKEN = "token-de-servicio-de-la-puerta-instalada";

    private static final String DATA_PATH = "/api/knowledge-nodes";

    private static final DockerImageName PGVECTOR = DockerImageName
            .parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(PGVECTOR)
            .withInitScript("testcontainers-init/legal-bases-schema.sql");

    @Autowired
    private MockMvc mockMvc;

    @Test
    void theRunningServiceRefusesARequestWithoutTheServiceToken() throws Exception {
        MvcResult result = mockMvc.perform(get(DATA_PATH).param("brainId", "inspector-policia"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
        assertThat(result.getResponse().getContentAsString()).isEmpty();
    }

    /** La otra mitad: si el 403 saliera por otra razon, con el token tambien saldria 403. */
    @Test
    void theRunningServiceServesARequestWithTheServiceToken() throws Exception {
        MvcResult result = mockMvc.perform(get(DATA_PATH)
                        .param("brainId", "inspector-policia")
                        .header("X-Service-Identity", TOKEN))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
    }
}
