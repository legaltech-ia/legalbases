package com.tys.legalbases.knowledge.okf;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Resolves the OKF (knowledge/config) context for the calling workspace.
 * Loop-invariant for the caller: fetched once per analysis, before the consensus loop.
 * Only queries the OKF vector store when the request carries a brain; the search is
 * scoped to that brain via a filter expression so it never returns another brain's
 * concepts.
 */
@Service
@RequiredArgsConstructor
public class OkfContextResolver {

    private static final Logger log = LoggerFactory.getLogger(OkfContextResolver.class);

    /** El mismo topK con el que legal venía recuperando. */
    private static final int TOP_K = 3;

    @Qualifier("vectorOkfConcepts")
    private final VectorStore vectorOkfConcepts;

    private final KnowledgeNodeGate gate;

    /**
     * El oficio que ejerce quien firma. Es el único nodo de identidad que entra
     * al prompt, y entra por tipo y no por parecido: un nodo de configuración
     * no se parece al relato de un expediente, así que la búsqueda por
     * similitud no lo traía nunca y el analizador redactaba sin saber bajo qué
     * rol lo hacía.
     *
     * <p><b>Los otros dos candidatos se quedan fuera a propósito.</b> El nodo
     * {@code brain} son 32 caracteres con el nombre del área, que la persona
     * del prompt ya dice. Y {@code oficina-config} son datos del despacho
     * --municipio, membrete, nombre y cargo, días de término-- que por la regla
     * 1 llenan ranuras de la plantilla y los calcula el código: no son algo
     * sobre lo que el modelo tenga que razonar. Traerlos costaba 4.224
     * caracteres por petición y además metía la configuración de <i>otras</i>
     * oficinas --un juzgado municipal y un consultorio jurídico-- con sus
     * propias tablas de plazos, que es la peor contaminación posible para un
     * fallo: el término es lo único que no puede salir mal.
     */
    private static final List<String> TIPOS_DE_IDENTIDAD = List.of("rol");

    /**
     * El catálogo de comportamientos contrarios a la convivencia es el nodo que
     * de verdad habla del caso: emparejar unos hechos con un comportamiento es
     * media motivación. Son prosa, no configuración, así que se buscan como las
     * bases legales --mismo modelo de embedding, mismo umbral-- y no con el
     * 0.50 del resto del OKF, que medido contra el almacén real no dejaba pasar
     * nada.
     */
    private static final String TIPO_DE_LA_LABOR = "comportamiento";

    /**
     * El cerebro donde la plataforma guarda lo que sabe de sí misma: qué es
     * Legaltech, cómo funciona el corpus OKF, qué áreas hay y hasta dónde llega
     * el asistente. No es un área del derecho y ningún workspace lo declara,
     * así que se nombra aquí como se nombran los tipos de nodo.
     */
    private static final String CEREBRO_DE_LA_PLATAFORMA = "plataforma-legaltech";

    /** Y de ese cerebro, el nodo que viaja siempre. El resto entra por parecido. */
    private static final String TIPO_DE_LA_PLATAFORMA = "plataforma";

    /** El punto de entrada del endpoint: cada alcance sabe qué camino pedir. */
    public List<Document> search(OkfSearchRequest request) {
        // Una consulta sin texto no se queda callada: la Tarea 4 la manda desde legal, y un
        // cableado que la pierda tiene que dejar rastro en vez de devolver vacio en silencio.
        if (request.queryText().isEmpty()) {
            log.warn("OKF search asked with no query text (scope {}): returning nothing",
                    request.scopeOrCase());
        }
        return request.scopeOrCase().resolvedBy(this, request);
    }

    public List<Document> resolve(OkfSearchRequest request) {
        List<Document> okfContext = request.brainRef()
                .map(brainRef -> contextForBrain(request, brainRef))
                .orElseGet(List::of);

        return request.activeConcept()
                .map(conceptId -> Stream.concat(okfContext.stream(), gate.nodeContext(conceptId).stream()).toList())
                .orElse(okfContext);
    }

    /**
     * El chat general es el de la plataforma, no el de un expediente: responde
     * de cualquier área del derecho y de la plataforma misma, así que al
     * contexto del cerebro activo le suma el nodo de plataforma --que viaja
     * siempre-- y una búsqueda sin filtro de cerebro.
     *
     * <p>Radicar sigue siendo cosa del área del despacho: eso lo decide el
     * agente de recepción, que usa {@link #resolve} y no este camino.
     */
    public List<Document> resolveForGeneralChat(OkfSearchRequest request) {
        return deduplicated(Stream.of(platformOf(request), resolve(request), acrossBrains(request))
                .flatMap(List::stream));
    }

    private List<Document> platformOf(OkfSearchRequest request) {
        return coincidences(request, StrictnessThreshold.IDENTITY,
                "brain == '" + CEREBRO_DE_LA_PLATAFORMA + "' && type == '" + TIPO_DE_LA_PLATAFORMA + "'");
    }

    /** Sin filtro: el corpus entero, que es lo que el chat general debe conocer. */
    private List<Document> acrossBrains(OkfSearchRequest request) {
        return coincidences(request, StrictnessThreshold.OKF, null);
    }

    /**
     * La identidad del despacho más lo que el caso traiga por parecido. Lo
     * primero va siempre; lo segundo es lo que ya había.
     */
    private List<Document> contextForBrain(OkfSearchRequest request, String brainRef) {
        List<Document> identity = identityOf(request, brainRef);
        List<Document> matches = Stream.concat(
                behaviours(request, brainRef).stream(),
                searchByBrain(request, brainRef).stream()).toList();

        List<Document> context = deduplicated(Stream.concat(identity.stream(), matches.stream()));

        log.info("OKF context for brain '{}': {} identity + {} by similarity = {} chunk(s)",
                brainRef, identity.size(), matches.size(), context.size());
        return context;
    }

    private List<Document> identityOf(OkfSearchRequest request, String brainRef) {
        return TIPOS_DE_IDENTIDAD.stream()
                .flatMap(type -> coincidences(request, StrictnessThreshold.IDENTITY,
                        "brain == '" + brainRef + "' && type == '" + type + "'").stream())
                .toList();
    }

    private List<Document> behaviours(OkfSearchRequest request, String brainRef) {
        return coincidences(request, StrictnessThreshold.LOW,
                "brain == '" + brainRef + "' && type == '" + TIPO_DE_LA_LABOR + "'");
    }

    private List<Document> searchByBrain(OkfSearchRequest request, String brainRef) {
        return coincidences(request, StrictnessThreshold.OKF, "brain == '" + brainRef + "'");
    }

    /**
     * La búsqueda que legal hacía por {@code AgentProcess.checkCoincidences}, sin el salto.
     *
     * <p>Sin texto no se busca, y es el único sitio donde hace falta decirlo porque es el único
     * que construye la petición. Una consulta ausente hacía estallar a Spring AI con un
     * {@code IllegalArgumentException} sin manejar —500 con traza—; y una vacía pasaba, pagaba
     * la invocación a Bedrock sobre la cadena vacía y con el umbral de identidad en 0.0 devolvía
     * contexto arbitrario, que es lo que acabaría en el prompt del inspector.
     */
    private List<Document> coincidences(OkfSearchRequest request, StrictnessThreshold threshold, String filterExpression) {
        return request.queryText()
                .map(query -> searchFor(query, threshold, filterExpression))
                .orElseGet(List::of);
    }

    private List<Document> searchFor(String query, StrictnessThreshold threshold, String filterExpression) {
        SearchRequest.Builder search = SearchRequest.builder()
                .query(query)
                .topK(TOP_K)
                .similarityThreshold(threshold.getValue());

        Optional.ofNullable(filterExpression)
                .filter(StringUtils::hasText)
                .ifPresent(search::filterExpression);

        return Optional.ofNullable(vectorOkfConcepts.similaritySearch(search.build())).orElseGet(List::of);
    }

    /** Un nodo que salga por dos caminos se manda una vez, y en el orden en que salió. */
    private static List<Document> deduplicated(Stream<Document> documents) {
        return documents.collect(Collectors.toMap(Document::getId, document -> document,
                        (first, ignored) -> first, LinkedHashMap::new))
                .values().stream().toList();
    }
}
