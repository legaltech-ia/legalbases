package com.tys.legalbases.knowledge;

import java.util.List;

/**
 * Una tipología del catálogo del cerebro: qué campos pide al radicar, qué máquina
 * de estados gobierna su trámite, y si abre expediente o se adjunta a uno que ya existe.
 *
 * <p>El código no conoce ninguna tipología por su nombre: esto es dato que llega del OKF.
 */
public record CaseTypeCatalogEntry(
        String key,
        String label,
        FilingMode filing,
        String stateMachine,
        String initialState,
        List<String> states,
        String citedArticle,
        Integer termDays,
        List<CatalogField> fields,
        List<AdmissionRequirement> admissionRequirements) {

    /** CREATE abre expediente; ATTACH se adjunta a uno que ya está en el sistema. */
    public enum FilingMode { CREATE, ATTACH }

    public record CatalogField(String key, String label, FieldType type, boolean required) {

        public enum FieldType { TEXT, LONG_TEXT, DATE, NUMBER, PARTY }
    }

    public record AdmissionRequirement(String key, String label, String citedArticle) {}
}
