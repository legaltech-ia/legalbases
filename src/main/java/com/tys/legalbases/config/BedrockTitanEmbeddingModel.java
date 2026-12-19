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
 * Bedrock Titan Embed Text v2 at 1024 dims — replaces Gemini 768-dim embeddings.
 *
 * <p>La propiedad conserva el nombre que le dio legal: los dos servicios escriben en
 * la misma tabla y tienen que embeber con el mismo modelo, o los vectores viejos son
 * de otro espacio. Un nombre distinto por servicio es la deriva garantizada.
 */
@Primary
@Component("bedrockEmbedding")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "legal.embedding.model", havingValue = "titan", matchIfMissing = true)
public class BedrockTitanEmbeddingModel implements EmbeddingModel {

    private static final String MODEL_ID = "amazon.titan-embed-text-v2:0";
    private static final int DIMENSIONS = 1024;

    private final BedrockRuntimeClient client;
    private final ObjectMapper mapper = new ObjectMapper();

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<String> inputs = request.getInstructions();
        return new EmbeddingResponse(IntStream.range(0, inputs.size())
                .mapToObj(i -> new Embedding(embedSingle(inputs.get(i)), i))
                .toList());
    }

    @Override
    public float[] embed(Document document) {
        return embedSingle(document.getText());
    }

    @Override
    public int dimensions() {
        return DIMENSIONS;
    }

    @SuppressWarnings("unchecked")
    private float[] embedSingle(String text) {
        try {
            String body = mapper.writeValueAsString(Map.of(
                    "inputText", text,
                    "dimensions", DIMENSIONS,
                    "normalize", true
            ));
            var req = InvokeModelRequest.builder()
                    .modelId(MODEL_ID)
                    .contentType("application/json")
                    .accept("application/json")
                    .body(SdkBytes.fromUtf8String(body))
                    .build();
            var resp = client.invokeModel(req);
            Map<String, Object> parsed = mapper.readValue(resp.body().asByteArray(), Map.class);
            List<Number> raw = (List<Number>) parsed.get("embedding");
            float[] result = new float[raw.size()];
            IntStream.range(0, raw.size()).forEach(i -> result[i] = raw.get(i).floatValue());
            return result;
        } catch (Exception e) {
            throw new RuntimeException("Titan embed failed for model " + MODEL_ID, e);
        }
    }
}
