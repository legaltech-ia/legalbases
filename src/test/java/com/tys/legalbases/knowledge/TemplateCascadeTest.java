package com.tys.legalbases.knowledge;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * La cascada inspector → oficina → sistema, que es lo unico que no puede romperse al
 * mudarse de legalcase: la plantilla que el despacho personalizo tiene que seguir
 * ganandole a la del sistema, y la de un inspector no puede alcanzar a otro.
 */
@ExtendWith(MockitoExtension.class)
class TemplateCascadeTest {

    private static final String DOC = "fallo-comparendo";
    private static final String WORKSPACE = "inspeccion-convivencia-y-paz";
    private static final String INSTANCE = "17001-icp";
    private static final String INSPECTOR = "ejemplo-inspector";

    private static final String SISTEMA_SOURCE_KEY = "professional-role/inspector-policia/plantillas/" + DOC + ".yaml";
    private static final String OFICINA_PREFIX = "workspaces/" + WORKSPACE + "/formatos/" + DOC + "/";
    private static final String INSPECTOR_PREFIX = "workspaces/" + WORKSPACE + "/instancias/" + INSTANCE
            + "/inspectores/" + INSPECTOR + "/formatos/" + DOC + "/";

    private static final String PERSON = "3f2b9c14-7e8a-4a1d-9c55-1b0e6d4a7f21";
    private static final String PERSON_PREFIX = "people/" + PERSON + "/formatos/" + DOC + "/";

    // Segunda instancia de la MISMA oficina: la herencia por instancia que pidio David.
    private static final String OTRA_INSTANCE = "17001-icp-segunda";
    private static final String OTRA_INSTANCE_PREFIX = "workspaces/" + WORKSPACE + "/instancias/" + OTRA_INSTANCE
            + "/inspectores/" + INSPECTOR + "/formatos/" + DOC + "/";

    @Mock
    private KnowledgeNodeRepository repository;

    @Test
    void theInspectorOverrideWinsOverTheOfficeAndTheSystem() {
        stubDefaultsEmpty();
        when(repository.findBySourceKeyStartingWith(INSPECTOR_PREFIX))
                .thenReturn(List.of(node("inspector-id", INSPECTOR_PREFIX + "index.md")));
        lenient().when(repository.findBySourceKeyStartingWith(OFICINA_PREFIX))
                .thenReturn(List.of(node("oficina-id", OFICINA_PREFIX + "index.md")));
        lenient().when(repository.findBySourceKey(SISTEMA_SOURCE_KEY))
                .thenReturn(Optional.of(node("sistema-id", SISTEMA_SOURCE_KEY)));

        TemplateResolution resolution = resolved(WORKSPACE, INSTANCE, INSPECTOR);

        assertThat(resolution.level()).isEqualTo("inspector");
        assertThat(resolution.resolvedConceptId()).isEqualTo("inspector-id");
        assertThat(resolution.resolvedSourceKey()).isEqualTo(INSPECTOR_PREFIX + "index.md");
    }

    @Test
    void withoutAnInspectorOverrideTheOfficeWins() {
        stubDefaultsEmpty();
        when(repository.findBySourceKeyStartingWith(OFICINA_PREFIX))
                .thenReturn(List.of(node("oficina-id", OFICINA_PREFIX + "index.md")));
        lenient().when(repository.findBySourceKey(SISTEMA_SOURCE_KEY))
                .thenReturn(Optional.of(node("sistema-id", SISTEMA_SOURCE_KEY)));

        TemplateResolution resolution = resolved(WORKSPACE, INSTANCE, INSPECTOR);

        assertThat(resolution.level()).isEqualTo("oficina");
        assertThat(resolution.resolvedConceptId()).isEqualTo("oficina-id");
    }

    @Test
    void withNeitherTheSystemTemplateWins() {
        stubDefaultsEmpty();
        when(repository.findBySourceKey(SISTEMA_SOURCE_KEY))
                .thenReturn(Optional.of(node("sistema-id", SISTEMA_SOURCE_KEY)));

        TemplateResolution resolution = resolved(WORKSPACE, INSTANCE, INSPECTOR);

        assertThat(resolution.level()).isEqualTo("sistema");
        assertThat(resolution.resolvedConceptId()).isEqualTo("sistema-id");
    }

    /**
     * Mismo {@code workspaceId}, {@code instanceId} distinto: cada instancia resuelve su
     * propio override. Si la coordenada de la instancia se perdiera en la mudanza, las dos
     * caerian en la misma fila y la instruccion de un despacho alcanzaria al otro.
     */
    @Test
    void theCascadeDistinguishesTwoInstancesOfTheSameWorkspace() {
        stubDefaultsEmpty();
        when(repository.findBySourceKeyStartingWith(INSPECTOR_PREFIX))
                .thenReturn(List.of(node("primera-instancia-id", INSPECTOR_PREFIX + "index.md")));
        when(repository.findBySourceKeyStartingWith(OTRA_INSTANCE_PREFIX))
                .thenReturn(List.of(node("segunda-instancia-id", OTRA_INSTANCE_PREFIX + "index.md")));

        assertThat(resolved(WORKSPACE, INSTANCE, INSPECTOR).resolvedConceptId())
                .isEqualTo("primera-instancia-id");
        assertThat(resolved(WORKSPACE, OTRA_INSTANCE, INSPECTOR).resolvedConceptId())
                .isEqualTo("segunda-instancia-id");
    }


    /**
     * El abogado sin oficina resuelve su propio playbook. Sin workspace no hay nivel de inspector
     * ni de oficina, y el suyo tiene que ganarle al del sistema igual que le gana el del inspector.
     */
    @Test
    void thePersonLevelAnswersWithoutAnOffice() {
        stubDefaultsEmpty();
        when(repository.findBySourceKeyStartingWith(PERSON_PREFIX))
                .thenReturn(List.of(node("mi-playbook", PERSON_PREFIX + "index.md")));
        lenient().when(repository.findBySourceKey(SISTEMA_SOURCE_KEY))
                .thenReturn(Optional.of(node("sistema-id", SISTEMA_SOURCE_KEY)));

        TemplateResolution resolution = resolved(null, null, PERSON);

        assertThat(resolution.level()).isEqualTo("persona");
        assertThat(resolution.resolvedConceptId()).isEqualTo("mi-playbook");
    }

    /**
     * Quien si tiene despacho conserva su nivel: la persona dentro de su instancia es mas
     * especifica que la persona a secas, asi que gana aunque existan las dos.
     */
    @Test
    void theOfficeScopedOverrideWinsOverThePlainPersonalOne() {
        stubDefaultsEmpty();
        when(repository.findBySourceKeyStartingWith(INSPECTOR_PREFIX))
                .thenReturn(List.of(node("en-mi-despacho", INSPECTOR_PREFIX + "index.md")));
        lenient().when(repository.findBySourceKeyStartingWith("people/" + INSPECTOR + "/formatos/" + DOC + "/"))
                .thenReturn(List.of(node("mi-playbook", "people/" + INSPECTOR + "/formatos/" + DOC + "/index.md")));

        TemplateResolution resolution = resolved(WORKSPACE, INSTANCE, INSPECTOR);

        assertThat(resolution.level()).isEqualTo("inspector");
    }

    /** Sin playbook propio y sin oficina, el suelo sigue siendo el del sistema. */
    @Test
    void withoutAPersonalPlaybookTheSystemStillAnswers() {
        stubDefaultsEmpty();
        when(repository.findBySourceKey(SISTEMA_SOURCE_KEY))
                .thenReturn(Optional.of(node("sistema-id", SISTEMA_SOURCE_KEY)));

        assertThat(resolved(null, null, PERSON).level()).isEqualTo("sistema");
    }

    private TemplateResolution resolved(String workspaceId, String instanceId, String inspectorId) {
        // El catalogo no participa en la cascada de una sola clave: solo dice cuales se piden.
        return new TemplateResolutionService(repository, new PersonalizableDocumentCatalog(repository))
                .resolveDocument(DOC, workspaceId, instanceId, inspectorId)
                .orElseThrow(() -> new AssertionError("La cascada no resolvio " + DOC));
    }

    /** Todo prefijo que un test no estuble resuelve vacio: los demas niveles y documentos. */
    private void stubDefaultsEmpty() {
        lenient().when(repository.findBySourceKeyStartingWith(anyString())).thenReturn(List.of());
        lenient().when(repository.findBySourceKey(anyString())).thenReturn(Optional.empty());
    }

    private KnowledgeNodeEntity node(String conceptId, String sourceKey) {
        KnowledgeNodeEntity node = new KnowledgeNodeEntity();
        node.setConceptId(conceptId);
        node.setSourceKey(sourceKey);
        return node;
    }
}
