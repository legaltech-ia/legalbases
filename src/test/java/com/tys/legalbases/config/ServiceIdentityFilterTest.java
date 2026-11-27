package com.tys.legalbases.config;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Este servicio guarda la instrucción que gobierna cómo razona el agente —plantillas del
 * inspector, nodos del cerebro, el corpus— y hasta hoy se podía escribir sin credencial.
 */
class ServiceIdentityFilterTest {

    private static final String TOKEN = "token-de-servicio-de-prueba-0123456789";
    private static final String HEADER = "X-Service-Identity";

    @Test
    void aRequestWithoutTheServiceTokenIsRefused() throws Exception {
        Attempt attempt = attempt(TOKEN, null, "GET", "/api/knowledge-nodes");

        assertThat(attempt.status()).isEqualTo(403);
        assertThat(attempt.passedThrough()).isFalse();
        // Una negativa no es sitio para filtrar lo negado.
        assertThat(attempt.body()).isEmpty();
    }

    @Test
    void aRequestWithAWrongTokenIsRefused() throws Exception {
        Attempt attempt = attempt(TOKEN, "token-de-servicio-de-prueba-012345678", "GET", "/api/knowledge-nodes");

        assertThat(attempt.status()).isEqualTo(403);
        assertThat(attempt.passedThrough()).isFalse();
    }

    @Test
    void aRequestWithTheTokenPassesThrough() throws Exception {
        Attempt attempt = attempt(TOKEN, TOKEN, "GET", "/api/knowledge-nodes");

        assertThat(attempt.status()).isEqualTo(200);
        assertThat(attempt.passedThrough()).isTrue();
    }

    @Test
    void anUnconfiguredTokenOpensNothing() throws Exception {
        // null es la propiedad ausente del todo, "" la declarada vacia: ninguna es la llave.
        java.util.Arrays.asList(null, "", "   ").forEach(unconfigured -> {
            Attempt blank = attemptQuietly(unconfigured, "", "GET", "/api/knowledge-nodes");
            Attempt guessing = attemptQuietly(unconfigured, "cualquier-cosa", "GET", "/api/knowledge-nodes");

            assertThat(blank.status()).isEqualTo(403);
            assertThat(blank.passedThrough()).isFalse();
            assertThat(guessing.status()).isEqualTo(403);
            assertThat(guessing.passedThrough()).isFalse();
        });
    }

    /**
     * Trinquete, no cobertura de rutas: el filtro es ciego a la ruta, asi que esto pasaria igual
     * con rutas inventadas. Lo que fija es que nadie exima ninguna --un {@code shouldNotFilter}
     * futuro--, y por eso enumera las escrituras de contenido del despacho: si una queda fuera, el
     * mensaje la nombra. Que la puerta este INSTALADA lo mide ServiceIdentityGateInstalledTest.
     */
    @Test
    void noPathIsExemptFromTheFilter() {
        List<String[]> writes = List.of(
                new String[]{"PUT", "/api/inspector-templates/fallo-comparendo"},
                new String[]{"DELETE", "/api/inspector-templates/fallo-comparendo"},
                new String[]{"POST", "/api/knowledge-graph/sync"},
                new String[]{"POST", "/api/knowledge/okf/ingest"},
                new String[]{"POST", "/api/national-norms/ingest"},
                new String[]{"POST", "/api/legal-graph/nodes"});

        writes.forEach(write -> {
            Attempt attempt = attemptQuietly(TOKEN, null, write[0], write[1]);

            assertThat(attempt.status()).as(write[0] + " " + write[1]).isEqualTo(403);
            assertThat(attempt.passedThrough()).as(write[0] + " " + write[1]).isFalse();
        });
    }

    /**
     * Fail closed y fail loud. Cerrado y en silencio, el sintoma llega como «el chat dejo de
     * contestar» y hay que recorrer cuatro servicios para dar con la causa.
     */
    @Test
    void anUnconfiguredTokenIsAnnouncedAtStartup() {
        List<String> announced = errorsLoggedWhileBuilding("");

        assertThat(announced).hasSize(1);
        assertThat(announced.getFirst())
                .contains("legalbases.service-identity.token")
                .contains("LEGALBASES_SERVICE_IDENTITY_TOKEN")
                .contains("403");
    }

    @Test
    void aConfiguredTokenAnnouncesNothing() {
        assertThat(errorsLoggedWhileBuilding(TOKEN)).isEmpty();
    }

    private static List<String> errorsLoggedWhileBuilding(String configuredToken) {
        Logger logger = (Logger) LoggerFactory.getLogger(ServiceIdentityFilter.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            new ServiceIdentityFilter(configuredToken);
        } finally {
            logger.detachAppender(appender);
        }
        return appender.list.stream()
                .filter(event -> event.getLevel() == Level.ERROR)
                .map(ILoggingEvent::getFormattedMessage)
                .toList();
    }

    private record Attempt(int status, String body, boolean passedThrough) {
    }

    private static Attempt attempt(String configuredToken, String offeredToken, String method, String path)
            throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        java.util.Optional.ofNullable(offeredToken).ifPresent(token -> request.addHeader(HEADER, token));
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        new ServiceIdentityFilter(configuredToken).doFilter(request, response, chain);

        return new Attempt(response.getStatus(), response.getContentAsString(), chain.getRequest() != null);
    }

    private static Attempt attemptQuietly(String configuredToken, String offeredToken, String method, String path) {
        try {
            return attempt(configuredToken, offeredToken, method, path);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
