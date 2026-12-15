package com.tys.legalbases.knowledge;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * El playbook de un abogado sin oficina. Hasta el 15 dic 2026 personalizar exigia workspace e
 * instancia —y sin las tres coordenadas la peticion salia 400—, asi que solo podia hacerlo quien
 * pertenece a un despacho. La identidad sola basta, y es la misma que ya decide el acceso al
 * expediente (`owner_sub`, legalcase V20).
 */
@ExtendWith(MockitoExtension.class)
class PersonalPlaybookTest {

    @Mock
    private KnowledgeNodeRepository repository;

    private static final String DOC = "demanda-restitucion";
    private static final String PERSON = "3f2b9c14-7e8a-4a1d-9c55-1b0e6d4a7f21";
    private static final String PERSON_KEY = "people/" + PERSON + "/formatos/" + DOC + "/index.md";

    @Test
    void theLawyerWithoutAnOfficeWritesAtTheirOwnCoordinate() {
        InspectorTemplateService service = new InspectorTemplateService(repository);
        when(repository.findBySourceKey(PERSON_KEY)).thenReturn(Optional.empty());
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        KnowledgeNodeEntity result = service.upsert(
                DOC, null, null, PERSON, new InspectorTemplateRequest("# Mi playbook", "Mi playbook"));

        assertThat(result.getSourceKey()).isEqualTo(PERSON_KEY);
        assertThat(result.getConceptId()).isEqualTo("persona-" + PERSON + "-formato-" + DOC);
        assertThat(result.getConceptType()).isEqualTo("formato");
        assertThat(result.getDocumentBody()).isEqualTo("# Mi playbook");
    }

    /**
     * Sellarlo con el cerebro de policia es la fuga que la medida del 10 dic 2026 cerro: al
     * nucleo no se le presta el area de otra oficina. La ausencia se dice con el centinela
     * {@code global} que la V2 declaro, no con un nulo: `workspace_type` es la mitad de la
     * clave primaria de la tabla.
     */
    @Test
    void aPersonalPlaybookBelongsToNoBrainAndNoOffice() {
        InspectorTemplateService service = new InspectorTemplateService(repository);
        when(repository.findBySourceKey(anyString())).thenReturn(Optional.empty());
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        KnowledgeNodeEntity result = service.upsert(
                DOC, null, null, PERSON, new InspectorTemplateRequest("x", null));

        assertThat(result.getBrainId()).isEqualTo("global");
        assertThat(result.getWorkspaceType()).isEqualTo("global");
    }

    /**
     * El barrido del bundle borra lo que ya no tiene fichero detras. El playbook de una persona
     * nunca lo tuvo, asi que sin esto el primer arranque se lo lleva.
     */
    @Test
    void theSweepNeverPrunesAPersonalPlaybook() {
        assertThat(InspectorTemplateService.isPersonalOverride(PERSON_KEY)).isTrue();
        assertThat(InspectorTemplateService.isPersonalOverride(
                "professional-role/inspector-policia/plantillas/" + DOC + ".yaml")).isFalse();
    }

    /** Media coordenada de oficina escribiria donde nadie pidio. */
    @Test
    void upsertRejectsAHalfOfficeCoordinate() {
        InspectorTemplateService service = new InspectorTemplateService(repository);
        assertThatThrownBy(() -> service.upsert(
                DOC, "inspeccion-convivencia-y-paz", null, PERSON, new InspectorTemplateRequest("x", null)))
                .isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(repository);
    }

    /** Sin identidad no hay de quien sea el playbook. */
    @Test
    void upsertRejectsAMissingIdentity() {
        InspectorTemplateService service = new InspectorTemplateService(repository);
        assertThatThrownBy(() -> service.upsert(DOC, null, null, "  ", new InspectorTemplateRequest("x", null)))
                .isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(repository);
    }

    /** Lo que se escribe sin oficina se borra sin oficina. */
    @Test
    void deleteRemovesThePersonalPlaybook() {
        InspectorTemplateService service = new InspectorTemplateService(repository);
        when(repository.deleteBySourceKey(PERSON_KEY)).thenReturn(1L);

        assertThat(service.delete(DOC, null, null, PERSON)).isEqualTo(1L);
    }
}
