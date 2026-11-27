package com.tys.legalbases.knowledge.okf;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * La búsqueda semántica del OKF, que es como el agente de IA encuentra lo que el
 * despacho sabe. Va por cuerpo y no por query string: la consulta es el relato de un
 * expediente, no un parámetro de URL.
 */
@RestController
@RequestMapping("/api/knowledge/okf")
@RequiredArgsConstructor
public class OkfSearchController {

    private final OkfContextResolver okfContextResolver;

    @PostMapping("/search")
    public ResponseEntity<OkfSearchResponse> search(@RequestBody OkfSearchRequest request) {
        return ResponseEntity.ok(OkfSearchResponse.of(okfContextResolver.search(request)));
    }
}
