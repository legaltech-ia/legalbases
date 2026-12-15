package com.tys.legalbases.knowledge;

/** PUT body for an inspector-uploaded plantilla override; v1 is text-only (content is raw markdown/text). */
public record InspectorTemplateRequest(String content, String title) {
}
