package com.tys.legalbases.knowledge.okf;

import com.tys.legalbases.knowledge.KnowledgeNodeQueryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Fija lo que la mudanza cambia del barrido: el origen de cerebros es la tabla de este
 * servicio y no una llamada a legalcase, y un cerebro que revienta no se lleva a los demas.
 */
@ExtendWith(MockitoExtension.class)
class OkfSyncServiceTest {

    @Mock
    private KnowledgeNodeQueryService knowledgeNodes;

    @Mock
    private OkfEmbeddingService okfEmbeddingService;

    @InjectMocks
    private OkfSyncService okfSyncService;

    @Test
    void theSyncReadsTheBrainsLocallyAndNotOverHttp() {
        List<String> ingested = recordIngestions();
        when(knowledgeNodes.findKnownBrainIds())
                .thenReturn(List.of("derecho-policia-convivencia", "plataforma-legaltech"));

        okfSyncService.dailySync();

        assertThat(ingested).containsExactly("derecho-policia-convivencia", "plataforma-legaltech");
        assertThat(collaboratorsOfTheSync())
                .as("colaboradores de OkfSyncService: el origen de cerebros es local")
                .noneMatch(name -> name.contains("feign") || name.contains("client"));
    }

    @Test
    void aFailedBrainDoesNotStopTheOthers() {
        List<String> ingested = recordIngestions("derecho-policia-convivencia");
        when(knowledgeNodes.findKnownBrainIds())
                .thenReturn(List.of("derecho-policia-convivencia", "plataforma-legaltech"));

        okfSyncService.dailySync();

        assertThat(ingested).containsExactly("derecho-policia-convivencia", "plataforma-legaltech");
    }

    /** Lo que de verdad se embebio, en orden; el cerebro nombrado revienta al pasar por aqui. */
    private List<String> recordIngestions(String... failing) {
        List<String> ingested = new ArrayList<>();
        List<String> explode = List.of(failing);
        when(okfEmbeddingService.ingestOkfConcepts(anyString())).thenAnswer(call -> {
            String brainId = call.getArgument(0);
            ingested.add(brainId);
            explode.stream().filter(brainId::equals).findAny().ifPresent(boom -> {
                throw new IllegalStateException("bedrock no responde para " + boom);
            });
            return 1;
        });
        return ingested;
    }

    private static List<String> collaboratorsOfTheSync() {
        return Stream.of(OkfSyncService.class.getDeclaredConstructors())
                .flatMap(constructor -> Stream.of(constructor.getParameterTypes()))
                .map(type -> type.getName().toLowerCase())
                .toList();
    }
}
