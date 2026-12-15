package com.tys.legalbases.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelRequest;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * Cohere Embed v4 por Bedrock, alternativa a Titan para el corpus en español.
 *
 * <p>Se pide a 1024 dimensiones —el modelo da 1536 por defecto y admite elegir—
 * para que el cambio no toque el esquema de pgvector y el experimento compare
 * modelos y no dimensionalidades.
 *
 * <p>La diferencia que importa frente a Titan es que Cohere distingue el texto
 * que se <b>indexa</b> del texto con el que se <b>pregunta</b>: no son el mismo
 * tipo de objeto y embeberlos igual desaprovecha el modelo. Aquí
 * {@code embed(Document)} va como {@code search_document} y la consulta como
 * {@code search_query}.
 *
 * <p>Se activa con {@code legal.embedding.model=cohere}. Bean aparte y no un
 * condicional dentro del adaptador de Titan: cuál modelo se usa es
 * configuración, no lógica de negocio.
 */
@Primary
@Component("bedrockEmbedding")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "legal.embedding.model", havingValue = "cohere")
public class BedrockCohereEmbeddingModel implements EmbeddingModel {

    private static final String MODEL_ID = "us.cohere.embed-v4:0";
    private static final int DIMENSIONS = 1024;
    private static final String PARA_INDEXAR = "search_document";
    private static final String PARA_CONSULTAR = "search_query";

    private final BedrockRuntimeClient client;
    private final ObjectMapper mapper = new ObjectMapper();

    /** Lo que llega por aquí son consultas: el almacén indexa por {@link #embed(Document)}. */
    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<String> inputs = request.getInstructions();
        return new EmbeddingResponse(IntStream.range(0, inputs.size())
                .mapToObj(i -> new Embedding(embed(inputs.get(i), PARA_CONSULTAR), i))
                .toList());
    }

    @Override
    public float[] embed(Document document) {
        return embed(document.getText(), PARA_INDEXAR);
    }

    @Override
    public int dimensions() {
        return DIMENSIONS;
    }

    @SuppressWarnings("unchecked")
    private float[] embed(String text, String inputType) {
        try {
            String body = mapper.writeValueAsString(Map.of(
                    "texts", List.of(text),
                    "input_type", inputType,
                    "embedding_types", List.of("float"),
                    "output_dimension", DIMENSIONS));
            var resp = client.invokeModel(InvokeModelRequest.builder()
                    .modelId(MODEL_ID)
                    .contentType("application/json")
                    .accept("application/json")
                    .body(SdkBytes.fromUtf8String(body))
                    .build());

            Map<String, Object> parsed = mapper.readValue(resp.body().asByteArray(), Map.class);
            List<Number> raw = primerVector((Map<String, Object>) parsed.get("embeddings"));
            float[] result = new float[raw.size()];
            IntStream.range(0, raw.size()).forEach(i -> result[i] = raw.get(i).floatValue());
            return result;
        } catch (Exception e) {
            throw new RuntimeException("Cohere embed failed for model " + MODEL_ID, e);
        }
    }

    /** La respuesta anida por tipo de embedding: los vectores llegan bajo la clave "float". */
    @SuppressWarnings("unchecked")
    private static List<Number> primerVector(Map<String, Object> embeddings) {
        return ((List<List<Number>>) embeddings.get("float")).get(0);
    }
}
