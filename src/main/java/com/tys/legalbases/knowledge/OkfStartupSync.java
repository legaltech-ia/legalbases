package com.tys.legalbases.knowledge;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Corre {@link KnowledgeGraphSyncService#syncAll()} al arrancar, porque nada más lo
 * corre: el sync solo se dispara a mano con {@code POST /api/knowledge-graph/sync}, y
 * ningún consumidor de la tabla de nodos lo lanza.
 *
 * <p>Sin esto un despliegue nuevo queda con la tabla en cero y el contenedor en verde:
 * {@code /api/workspace-context} da 404 y {@code /api/template-resolution} devuelve
 * {@code 200} con {@code []}, que el llamador no distingue de «este despacho no ha
 * personalizado nada».
 *
 * <p>Va aparte del servicio de sync a propósito: <b>cuándo</b> sincronizar no es
 * <b>cómo</b> sincronizar, y así desactivarlo no toca el servicio.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "okf.sync-on-startup", havingValue = "true", matchIfMissing = true)
public class OkfStartupSync {

    private final KnowledgeGraphSyncService syncService;

    /**
     * Después de que el contexto esté listo, no en {@code @PostConstruct}: el
     * sync escribe en BBDD y necesita el contexto en pie.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void syncAtStartup() {
        sync().ifPresent(this::report);
    }

    private Optional<SyncResult> sync() {
        try {
            return Optional.of(syncService.syncAll());
        } catch (RuntimeException e) {
            // Arrancar sin corpus deja el servicio fail-closed, no corrupto: se
            // registra fuerte y se sigue, que es lo que no pasaba antes.
            log.error("OKF startup sync failed; knowledge_nodes keeps whatever it had. "
                    + "Templates and workspace resolution stay as they are.", e);
            return Optional.empty();
        }
    }

    private void report(SyncResult result) {
        log.info("OKF startup sync: {} upserted, {} skipped, {} errors",
                result.upserted(), result.skipped(), result.errors().size());
        result.errors().forEach(error -> log.error("OKF startup sync error: {}", error));
    }
}
