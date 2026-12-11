package com.tys.legalbases.application.service;

import com.tys.legalbases.application.dtos.LegalGraphDTOs.EdgeRequest;
import com.tys.legalbases.application.dtos.LegalGraphDTOs.NodeRequest;
import com.tys.legalbases.application.dtos.LegalGraphDTOs.SeedReport;
import com.tys.legalbases.domain.model.ModificationClause;
import com.tys.legalbases.domain.model.ModificationClauseReader;
import com.tys.legalbases.domain.model.entity.ArticleEntity;
import com.tys.legalbases.domain.model.entity.NationalNormEntity;
import com.tys.legalbases.domain.model.repository.NationalNormRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Siembra el grafo normativo con lo que el corpus ya declara en el texto de sus artículos.
 *
 * <p>La fuente natural del grafo sería la ficha de vigencia de SUIN, que no responde; pero
 * 34 artículos de las 8 normas abren con una cláusula de modificación que nombra otra norma,
 * y seis apuntan a la Ley 1801. El {@code status} no lo escribe nadie de aquí: lo produce
 * {@link LegalGraphService#createEdge} a partir de la arista.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LegalGraphSeeder {

    private static final Pattern TYPED_TITLE =
            Pattern.compile("^(Ley|Decreto)\\b", Pattern.CASE_INSENSITIVE);
    private static final int NODES_PER_CLAUSE = 3;

    private final NationalNormRepository normRepository;
    private final LegalGraphService graphService;

    public SeedReport seedFromCorpus() {
        List<NationalNormEntity> corpus = normRepository.findAllWithArticles();

        int normNodes = corpus.stream()
                .filter(norm -> typable(norm.getTitle()))
                .map(this::declareNormNode)
                .toList()
                .size();

        List<Candidate> detected = corpus.stream()
                .flatMap(norm -> articlesOf(norm).stream().map(article -> new Candidate(norm, article)))
                .filter(candidate ->
                        ModificationClauseReader.declaresModification(candidate.article().getContent()))
                .toList();

        List<Integer> seeded = detected.stream()
                .map(this::seedClause)
                .flatMap(Optional::stream)
                .toList();

        SeedReport report = new SeedReport(
                normNodes + seeded.stream().mapToInt(Integer::intValue).sum(),
                seeded.size(),
                detected.size(),
                detected.size() - seeded.size());
        log.info("grafo=sembrado nodos-declarados={} aristas-declaradas={} clausulas={} "
                        + "sin-interpretar={}", report.nodesDeclared(), report.edgesDeclared(),
                report.clausesDetected(), report.clausesUnread());
        return report;
    }

    private Optional<Integer> seedClause(Candidate candidate) {
        return ModificationClauseReader.read(candidate.article().getContent())
                .flatMap(clause -> referenceOf(candidate.norm().getTitle(),
                        candidate.article().getArticleLabel())
                        .map(source -> declare(source, candidate, clause)));
    }

    private int declare(String source, Candidate candidate, ModificationClause clause) {
        String target = clause.targetNormTitle() + ", art. " + clause.targetArticleLabel();
        Long targetNormId = normRepository.findByTitle(clause.targetNormTitle())
                .map(NationalNormEntity::getId)
                .orElse(null);

        graphService.createNode(new NodeRequest("articulo", source, null, null, null,
                candidate.norm().getId(), candidate.article().getArticleLabel()));
        graphService.createNode(new NodeRequest(typeOf(clause.targetNormTitle()),
                clause.targetNormTitle(), null, null, null, targetNormId, null));
        graphService.createNode(new NodeRequest("articulo", target, null, null, null,
                targetNormId, clause.targetArticleLabel()));
        graphService.createEdge(new EdgeRequest(source, target, clause.relationType(), null));
        return NODES_PER_CLAUSE;
    }

    private String declareNormNode(NationalNormEntity norm) {
        graphService.createNode(new NodeRequest(typeOf(norm.getTitle()), norm.getTitle(),
                null, null, null, norm.getId(), null));
        return norm.getTitle();
    }

    /** El formato que ya documenta LegalNodeEntity: «Ley 1801 de 2016, art. 27». */
    private static Optional<String> referenceOf(String normTitle, String articleLabel) {
        return Optional.ofNullable(articleLabel)
                .filter(label -> !label.isBlank())
                .map(label -> normTitle + ", art. " + label);
    }

    private static List<ArticleEntity> articlesOf(NationalNormEntity norm) {
        return Optional.ofNullable(norm.getArticles()).orElseGet(List::of);
    }

    /** NODE_TYPES no tiene dónde poner la Constitución, y un tipo inventado lo rechaza el servicio. */
    private static boolean typable(String title) {
        return Optional.ofNullable(title).filter(t -> TYPED_TITLE.matcher(t).find()).isPresent();
    }

    private static String typeOf(String title) {
        return title.split("\\s+")[0].toLowerCase();
    }

    private record Candidate(NationalNormEntity norm, ArticleEntity article) {}
}
