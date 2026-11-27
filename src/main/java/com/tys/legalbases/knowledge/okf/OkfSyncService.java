package com.tys.legalbases.knowledge.okf;

import com.tys.legalbases.knowledge.KnowledgeNodeQueryService;
import com.tys.legalbases.util.Advisory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * Re-embeds every known brain. La lista sale de la tabla de nodos de este mismo
 * servicio: antes de la mudanza era una llamada Feign a legalcase envuelta en
 * {@link Advisory}, un salto de red que además se comía su propio fallo.
 *
 * <p>No SQS/JMS: a periodic idempotent pull is sufficient since sync is
 * upsert-by-id and runs on a single scheduler instance.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "sync-vector-enabled", havingValue = "true")
public class OkfSyncService {

    private final OkfEmbeddingService okfEmbeddingService;
    private final KnowledgeNodeQueryService knowledgeNodes;

    @EventListener
    public void onApplicationReady(ApplicationReadyEvent event) {
        syncAllBrains();
    }

    @Scheduled(cron = "0 0 3 * * ?")
    public void dailySync() {
        syncAllBrains();
    }

    private void syncAllBrains() {
        log.info("Starting OKF sync for all brains...");
        List<String> brainIds = knowledgeNodes.findKnownBrainIds();

        if (brainIds.isEmpty()) {
            log.warn("No brains found to sync");
            return;
        }

        report(brainIds.size(), brainIds.stream().mapToInt(this::syncBrain).sum());
    }

    /** Un cerebro que revienta no se lleva a los demas; lo que aporta es cero. */
    private int syncBrain(String brainId) {
        return Advisory.get("sync brain " + brainId, () -> okfEmbeddingService.ingestOkfConcepts(brainId))
                .map(count -> {
                    log.info("Synced brain '{}': {} concepts", brainId, count);
                    return count;
                })
                .orElse(0);
    }

    /**
     * Cero fragmentos habiendo cerebros en la tabla no es «no habia nada que embeber»: es que
     * ninguno pudo. Sin esto los fallos se quedaban en un WARN por cerebro y el servicio
     * arrancaba verde con el almacen vacio, que es justo el sintoma que ya costo once cerebros
     * en cero. Es tambien el unico aviso si a la cuenta le falta permiso de invocacion.
     */
    private void report(int brains, int chunks) {
        Optional.of(chunks)
                .filter(total -> total > 0)
                .ifPresentOrElse(
                        total -> log.info("OKF sync completed: {} chunk(s) from {} brain(s)", total, brains),
                        () -> log.error("OKF sync embedded 0 chunks from the {} brain(s) the table does hold: "
                                + "every brain failed (see the WARNs above). The OKF vector store is empty "
                                + "and the agent will answer without the office's own knowledge.", brains));
    }
}
