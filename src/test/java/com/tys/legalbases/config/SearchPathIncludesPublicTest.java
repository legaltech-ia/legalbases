package com.tys.legalbases.config;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Trinquete, no verificacion: vigila que nadie quite `public` del search_path.
 *
 * <p>No puede medir lo que importa. Los testcontainers crean la extension pgvector en el esquema
 * por omision de una base vacia, asi que la busqueda semantica pasa en verde en las pruebas
 * mientras muere en todos los entornos reales con
 * "operator does not exist: public.vector &lt;=&gt; public.vector" — que es lo que ocurrio el 27 nov
 * 2026 contra la base real. La unica verificacion es en vivo: pedir
 * POST /api/knowledge/okf/search con una consulta de verdad y recibir conceptos.
 *
 * <p>Si se pone rojo, lo que encontro es esto: la configuracion ya no garantiza que el operador
 * de distancia coseno sea visible, y la busqueda OKF devolvera 500 en cuanto se despliegue.
 */
class SearchPathIncludesPublicTest {

    @Test
    void theSearchPathStillIncludesPublicWherePgvectorPutsItsOperators() throws Exception {
        try (InputStream yaml = new ClassPathResource("application.yaml").getInputStream()) {
            Map<String, Object> root = new Yaml().load(yaml);
            Object initSql = nested(root, "spring", "datasource", "hikari", "connection-init-sql");

            assertThat(initSql)
                    .as("spring.datasource.hikari.connection-init-sql debe fijar el search_path")
                    .isNotNull();
            assertThat(initSql.toString())
                    .as("el search_path debe incluir `public`: pgvector instala ahi el operador `<=>`")
                    .contains("public")
                    .contains("legal_bases");
        }
    }

    @SuppressWarnings("unchecked")
    private static Object nested(Map<String, Object> root, String... path) {
        Object current = root;
        for (String key : path) {
            if (!(current instanceof Map)) {
                return null;
            }
            current = ((Map<String, Object>) current).get(key);
        }
        return current;
    }
}
