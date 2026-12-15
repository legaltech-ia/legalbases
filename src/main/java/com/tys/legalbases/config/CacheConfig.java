package com.tys.legalbases.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
@EnableCaching
public class CacheConfig {

    public static final String KNOWLEDGE_NODES = "knowledgeNodes";
    public static final String KNOWLEDGE_NODES_BY_TYPE = "knowledgeNodesByType";
    public static final String WORKSPACE_CONTEXT = "workspaceContext";

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager(KNOWLEDGE_NODES, KNOWLEDGE_NODES_BY_TYPE, WORKSPACE_CONTEXT);
        // Nodes change only on explicit sync; TTL is a safety net, eviction on sync is the real invalidation.
        manager.setCaffeine(Caffeine.newBuilder().maximumSize(2_000).expireAfterWrite(Duration.ofHours(6)));
        return manager;
    }
}
