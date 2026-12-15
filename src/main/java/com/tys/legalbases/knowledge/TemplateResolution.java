package com.tys.legalbases.knowledge;

// level is one of "inspector", "oficina" or "sistema" — the cascade tier that resolved this documento.
public record TemplateResolution(String documentKey, String resolvedConceptId, String resolvedSourceKey, String level) {
}
