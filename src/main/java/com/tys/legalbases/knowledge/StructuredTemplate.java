package com.tys.legalbases.knowledge;

import java.util.List;
import java.util.Map;

/**
 * Una plantilla OKF tal como la necesita el cliente: con su estructura intacta.
 * MarkdownTemplateEngine aplana la plantilla a texto, que sirve para leerla pero
 * no para armar el PDF; el renderizador del frontend necesita las secciones y
 * las órdenes por separado.
 */
public record StructuredTemplate(
        String key,
        String documentType,
        List<String> slots,
        Header header,
        List<Section> sections,
        List<String> commonOperativeClauses,
        Map<String, List<String>> operativeClausesBySentido,
        List<DataRow> dataTable,
        List<Signature> signatures,
        String operativeHeading,
        String closing,
        List<String> signatureStatements) {

    /**
     * Una fila de la tabla de datos del documento. Trae {@code slot} cuando el valor sale
     * del expediente y {@code value} cuando es literal; {@code condition} la deja fuera
     * cuando no aplica, como el inmueble en una querella que no versa sobre uno.
     */
    public record DataRow(String label, String slot, String value, String condition) {}

    /**
     * Quien firma y en calidad de que. Un auto lleva una sola firma, la del inspector; el
     * fallo de querella lleva las de las dos partes como notificadas, porque notificar solo
     * a quien pierde deja al otro sin constancia.
     */
    public record Signature(String name, String role, String kind, String condition) {}

    /**
     * {@code epigraphBySentido} existe porque {@code fallo-querella.yaml} declara un
     * epigrafe por sentido del fallo, como declara las ordenes por sentido. Una plantilla
     * trae una forma o la otra, nunca las dos.
     */
    public record Header(String entity, String title, String epigraph,
                         Map<String, String> epigraphBySentido) {}

    /**
     * Un aparte del documento.
     *
     * <p>{@code content} es lo que se imprime: texto con slots, presente cuando
     * el aparte es formulario y no depende del caso. {@code guidance} es la
     * instrucción de qué debe escribir quien redacta —la IA o el inspector—
     * cuando solo el expediente puede decirlo.
     *
     * <p>Van separados a propósito: la guía NUNCA se imprime. Volcarla en
     * {@code content} metería "relata en orden cronológico…" dentro de un fallo
     * firmado. Un aparte puede traer las dos, una, o solo el título.
     *
     * <p>{@code formulaic} marca los apartes que NO dependen del caso —la
     * competencia, los recursos, los fundamentos de derecho—: su texto es el
     * mismo en todo fallo del despacho. Se rinden desde la plantilla y no se le
     * piden al modelo. Que la competencia cambiara de una generación a otra era
     * exactamente el síntoma de estarla generando.
     */
    public record Section(String id, String title, String content, String guidance, boolean formulaic) {}

    public static StructuredTemplate empty() {
        return new StructuredTemplate("", "", List.of(), new Header("", "", "", Map.of()),
                List.of(), List.of(), Map.of(), List.of(), List.of(), "", "", List.of());
    }
}
