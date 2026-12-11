package com.tys.legalbases.application.service;

import com.tys.legalbases.application.dtos.LegalGraphDTOs.EdgeRequest;
import com.tys.legalbases.application.dtos.LegalGraphDTOs.NodeRequest;
import com.tys.legalbases.application.dtos.LegalGraphDTOs.SeedReport;
import com.tys.legalbases.domain.model.entity.ArticleEntity;
import com.tys.legalbases.domain.model.entity.NationalNormEntity;
import com.tys.legalbases.domain.model.repository.NationalNormRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * La siembra deriva el grafo del texto del corpus, que es la fuente: las clausulas son
 * las medidas el 11 dic 2026 sobre legal_bases.articles.
 */
@ExtendWith(MockitoExtension.class)
class LegalGraphSeederTest {

    private static final String CLAUSULA_DEL_205 =
            "(Modificado por el Art. 21 del Decreto 207 de 2022). Modifíquese el numeral 4, y "
                    + "adiciónense los numerales 19, 20 y 21 al Artículo 205 de la Ley 1801 de 2016, "
                    + "el cual quedará así: ARTÍCULO 205. Atribuciones...";

    private static final String CLAUSULA_DEL_264A =
            "Adiciónese un Artículo 264A a la Ley 599 de 2000, del siguiente tenor: "
                    + "ARTÍCULO 264A. Avasallamiento de bien inmueble...";

    private static final String CLAUSULA_DEL_CODIGO_CIVIL =
            "Modifíquese el artículo 655 del Código Civil, así: ARTÍCULO 655. Muebles.";

    @Mock
    private NationalNormRepository normRepository;

    @Mock
    private LegalGraphService graphService;

    @InjectMocks
    private LegalGraphSeeder seeder;

    private final ArgumentCaptor<NodeRequest> nodes = ArgumentCaptor.forClass(NodeRequest.class);

    private NationalNormEntity norm(Long id, String title, ArticleEntity... articles) {
        NationalNormEntity norm = new NationalNormEntity();
        norm.setId(id);
        norm.setTitle(title);
        norm.setArticles(Arrays.asList(articles));
        return norm;
    }

    private ArticleEntity article(String label, String content) {
        ArticleEntity article = new ArticleEntity();
        article.setArticleLabel(label);
        article.setContent(content);
        return article;
    }

    private void corpusConLey2197Modificando1801() {
        when(normRepository.findAllWithArticles()).thenReturn(List.of(
                norm(1014L, "Ley 2197 de 2022", article("41", CLAUSULA_DEL_205))));
        when(normRepository.findByTitle("Ley 1801 de 2016"))
                .thenReturn(Optional.of(norm(1005L, "Ley 1801 de 2016")));
    }

    @Test
    void siembraLaAristaDelArticulo41DeLaLey2197AlArticulo205DeLaLey1801() {
        corpusConLey2197Modificando1801();

        SeedReport report = seeder.seedFromCorpus();

        ArgumentCaptor<EdgeRequest> edges = ArgumentCaptor.forClass(EdgeRequest.class);
        verify(graphService, atLeastOnce()).createEdge(edges.capture());
        assertThat(edges.getAllValues()).containsExactly(new EdgeRequest(
                "Ley 2197 de 2022, art. 41", "Ley 1801 de 2016, art. 205", "modifica", null));
        assertThat(report.clausesDetected()).isEqualTo(1);
        assertThat(report.clausesUnread()).isZero();
    }

    /** El status lo produce el grafo en createEdge; escribirlo aqui pisaria esa regla. */
    @Test
    void elSembradorNoFijaElStatusDeNadie() {
        corpusConLey2197Modificando1801();

        seeder.seedFromCorpus();

        verify(graphService, atLeastOnce()).createNode(nodes.capture());
        assertThat(nodes.getAllValues()).isNotEmpty()
                .allSatisfy(node -> assertThat(node.status()).isNull());
    }

    @Test
    void elNodoDelArticuloDestinoLlevaSuDesignacionYElIdDeLaNorma() {
        corpusConLey2197Modificando1801();

        seeder.seedFromCorpus();

        verify(graphService, atLeastOnce()).createNode(nodes.capture());
        assertThat(nodes.getAllValues()).anySatisfy(node -> {
            assertThat(node.reference()).isEqualTo("Ley 1801 de 2016, art. 205");
            assertThat(node.type()).isEqualTo("articulo");
            assertThat(node.articleLabel()).isEqualTo("205");
            assertThat(node.nationalNormId()).isEqualTo(1005L);
        });
    }

    @Test
    void laNormaDestinoQueNoEstaEnElCorpusEntraSinIdDeNorma() {
        when(normRepository.findAllWithArticles()).thenReturn(List.of(
                norm(1014L, "Ley 2197 de 2022", article("13", CLAUSULA_DEL_264A))));
        when(normRepository.findByTitle("Ley 599 de 2000")).thenReturn(Optional.empty());

        seeder.seedFromCorpus();

        verify(graphService, atLeastOnce()).createNode(nodes.capture());
        assertThat(nodes.getAllValues()).anySatisfy(node -> {
            assertThat(node.reference()).isEqualTo("Ley 599 de 2000, art. 264A");
            assertThat(node.nationalNormId()).isNull();
        });
    }

    @Test
    void elArticuloSinDesignacionNoProduceNodo() {
        when(normRepository.findAllWithArticles()).thenReturn(List.of(
                norm(1005L, "Ley 1801 de 2016", article(null, "texto cualquiera"))));

        seeder.seedFromCorpus();

        verify(graphService, atLeastOnce()).createNode(nodes.capture());
        assertThat(nodes.getAllValues()).noneSatisfy(node ->
                assertThat(node.reference()).contains("null"));
    }

    /** NODE_TYPES no tiene donde poner la Constitucion, y no se inventa un tipo. */
    @Test
    void laNormaQueNoEsLeyNiDecretoQuedaFueraYSeCuenta() {
        when(normRepository.findAllWithArticles())
                .thenReturn(List.of(norm(1007L, "Constitución")));

        SeedReport report = seeder.seedFromCorpus();

        assertThat(report.nodesDeclared()).isZero();
        verify(graphService, never()).createNode(any());
    }

    @Test
    void laClausulaQueElLectorNoEntiendeSeCuentaYNoProduceArista() {
        when(normRepository.findAllWithArticles()).thenReturn(List.of(
                norm(1015L, "Ley 1774 de 2016", article("2", CLAUSULA_DEL_CODIGO_CIVIL))));

        SeedReport report = seeder.seedFromCorpus();

        assertThat(report.clausesDetected()).isEqualTo(1);
        assertThat(report.clausesUnread()).isEqualTo(1);
        verify(graphService, never()).createEdge(any());
    }
}
