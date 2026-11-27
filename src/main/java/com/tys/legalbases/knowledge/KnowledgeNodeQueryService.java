package com.tys.legalbases.knowledge;

import com.tys.legalbases.config.CacheConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * The only runtime read path for knowledge nodes. Cached (Caffeine) so hot
 * consumers (template resolution, workspace context, legal's Feign calls) avoid
 * repeated DB round-trips; KnowledgeGraphSyncService evicts on every sync.
 */
@Service
@RequiredArgsConstructor
public class KnowledgeNodeQueryService {

    private final KnowledgeNodeRepository repository;

    @Cacheable(cacheNames = CacheConfig.KNOWLEDGE_NODES, key = "#conceptId")
    public Optional<KnowledgeNodeEntity> findByConceptId(String conceptId) {
        return repository.findById(conceptId);
    }

    @Cacheable(cacheNames = CacheConfig.KNOWLEDGE_NODES_BY_TYPE, key = "#brainId + ':' + #conceptType")
    public List<KnowledgeNodeEntity> findByBrainAndType(String brainId, String conceptType) {
        return repository.findByBrainIdAndConceptType(brainId, conceptType);
    }

    @Cacheable(cacheNames = CacheConfig.KNOWLEDGE_NODES_BY_TYPE, key = "#brainId + ':*'")
    public List<KnowledgeNodeEntity> findByBrain(String brainId) {
        return repository.findByBrainId(brainId);
    }

    public List<String> findKnownBrainIds() {
        return repository.findDistinctBrainIds();
    }
}
