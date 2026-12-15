package com.tys.legalbases.knowledge.okf;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/knowledge/okf")
@RequiredArgsConstructor
public class OkfIngestController {

    private final OkfEmbeddingService okfEmbeddingService;

    @PostMapping("/ingest")
    public ResponseEntity<String> ingestOkf(@RequestParam String brain) {
        int chunks = okfEmbeddingService.ingestOkfConcepts(brain);
        return ResponseEntity.ok("Ingested " + chunks + " chunks for brain: " + brain);
    }
}
