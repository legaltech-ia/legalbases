package com.tys.legalbases.knowledge.okf;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.tys.legalbases.knowledge.KnowledgeNodeQueryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;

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

    private final ListAppender<ILoggingEvent> logged = new ListAppender<>();

    @BeforeEach
    void captureTheSweepLog() {
        logged.start();
        sweepLogger().addAppender(logged);
    }

    @AfterEach
    void releaseTheSweepLog() {
        sweepLogger().detachAppender(logged);
        logged.stop();
    }

    private static Logger sweepLogger() {
        return (Logger) LoggerFactory.getLogger(OkfSyncService.class);
    }

    private List<String> errorsLogged() {
        return logged.list.stream()
                .filter(event -> event.getLevel() == Level.ERROR)
                .map(ILoggingEvent::getFormattedMessage)
                .toList();
    }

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

    /**
     * El fallo que importa no es que un cerebro reviente, es que revienten todos: sin permiso
     * de invocación en Bedrock cada uno se queda en un WARN y el servicio arranca verde con el
     * almacén en cero. El barrido tiene que gritar, porque ese grito es el único síntoma.
     */
    @Test
    void aSweepThatEmbedsNothingShouts() {
        recordIngestions("derecho-policia-convivencia", "plataforma-legaltech");
        when(knowledgeNodes.findKnownBrainIds())
                .thenReturn(List.of("derecho-policia-convivencia", "plataforma-legaltech"));

        okfSyncService.dailySync();

        assertThat(errorsLogged())
                .as("un barrido que embebe cero teniendo cerebros tiene que dejar un ERROR")
                .hasSize(1)
                .allSatisfy(message -> assertThat(message).contains("0 chunks").contains("2 brain(s)"));
    }

    /** Y uno que sí embebe no grita: un ERROR que sale siempre no lo lee nadie. */
    @Test
    void aSweepThatEmbedsSomethingDoesNotShout() {
        recordIngestions();
        when(knowledgeNodes.findKnownBrainIds())
                .thenReturn(List.of("derecho-policia-convivencia", "plataforma-legaltech"));

        okfSyncService.dailySync();

        assertThat(errorsLogged()).isEmpty();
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
