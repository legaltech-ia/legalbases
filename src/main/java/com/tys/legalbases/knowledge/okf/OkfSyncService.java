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

        brainIds.forEach(brainId -> Advisory.run("sync brain " + brainId, () -> {
            int count = okfEmbeddingService.ingestOkfConcepts(brainId);
            log.info("Synced brain '{}': {} concepts", brainId, count);
        }));

        log.info("OKF sync completed");
    }
}
