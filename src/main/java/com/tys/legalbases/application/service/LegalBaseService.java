package com.tys.legalbases.application.service;

import com.tys.legalbases.application.dtos.IngestResult;
import com.tys.legalbases.application.dtos.NormBranchDTO;
import com.tys.legalbases.application.dtos.LegalBaseDTO;
import com.tys.legalbases.domain.model.ArticleLabel;
import com.tys.legalbases.application.dtos.LegalBaseSearchCriteria;
import com.tys.legalbases.application.dtos.PagedResponseDTO;
import com.tys.legalbases.application.mappers.NationalNormMapper;
import com.tys.legalbases.application.dtos.NationalNormArticleDTO;
import com.tys.legalbases.domain.model.entity.ArticleEntity;
import com.tys.legalbases.domain.model.entity.NationalNormEntity;
import com.tys.legalbases.domain.model.repository.NationalNormRepository;
import com.tys.legalbases.domain.model.repository.NationalNormSpecification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.util.Strings;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.Objects;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.function.Consumer;

@Service
@RequiredArgsConstructor
@Slf4j
public class LegalBaseService {

    private final NationalNormRepository nationalNormRepository;
    private final NationalNormMapper nationalNormMapper;
    private final S3Service s3Service;
    private final DeclaredBranches declaredBranches;

    @Transactional(readOnly = true)
    public PagedResponseDTO<LegalBaseDTO> findAllLegalBases(LegalBaseSearchCriteria criteria) {
        Sort sort = criteria.getSortDir().equalsIgnoreCase("asc")
                ? Sort.by(criteria.getSortBy()).ascending()
                : Sort.by(criteria.getSortBy()).descending();

        Pageable pageable = PageRequest.of(criteria.getPage(), criteria.getSize(), sort);

        Page<NationalNormEntity> resultPage = nationalNormRepository.findAll(
                NationalNormSpecification.searchAllFields(criteria.getSearch()), pageable
        );

        List<LegalBaseDTO> content = nationalNormMapper.toDtoList(resultPage.getContent());

        return new PagedResponseDTO<>(
                content,
                resultPage.getNumber(),
                resultPage.getSize(),
                resultPage.getTotalElements(),
                resultPage.getTotalPages(),
                resultPage.isLast()
        );
    }

    @Transactional(readOnly = true)
    public Optional<LegalBaseDTO> findLegalBaseById(Long id) {
        return nationalNormRepository.findByIdWithArticles(id)
                .map(nationalNormMapper::toDetailDto);
    }

    public IngestResult save(LegalBaseDTO data, MultipartFile file) {
        // Upload only after the duplicate check inside ingest, via the enrich callback.
        return ingest(data, entity -> Optional.ofNullable(file)
                .filter(f -> !f.isEmpty())
                .map(f -> s3Service.uploadFile(f, Strings.EMPTY))
                .ifPresent(entity::setSourceUrl));
    }

    public List<LegalBaseDTO> findAll() {
        return nationalNormRepository.findAll()
                .stream()
                .map(nationalNormMapper::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LegalBaseDTO> findAllForRag() {
        return nationalNormMapper.toDetailDtoList(nationalNormRepository.findAllWithArticles());
    }

    /**
     * La puerta de ingesta. Lo que entra por aqui <b>no lo ha firmado nadie</b>: el
     * pasaje existe y su texto es el que publica la fuente, asi que entra como
     * {@code PENDIENTE_VALIDACION} y por aqui no se puede entrar como validado, ni
     * pidiendolo. Validar es un acto de un abogado, no de una llamada HTTP.
     */
    public IngestResult ingestFromDto(LegalBaseDTO data) {
        String status = ingestableStatus(data.validationStatus());
        String branch = branchWithinColumn(data.branchOfLaw());
        return ingest(data, entity -> {
            entity.setValidationStatus(status);
            entity.setBranchOfLaw(branch);
        });
    }

    /**
     * La columna son 40 caracteres y el vocabulario de ramas cabe de sobra. Se rechaza
     * nombrandola en vez de recortarla: una rama recortada mapearia a un cerebro
     * equivocado o a ninguno, y nadie sabria por que.
     */
    private static final int BRANCH_LENGTH = 40;

    private static String branchWithinColumn(String declared) {
        return Optional.ofNullable(declared)
                .map(String::trim)
                .filter(branch -> !branch.isBlank())
                .map(branch -> {
                    if (branch.length() > BRANCH_LENGTH) {
                        throw new IllegalArgumentException("La rama del derecho no cabe en la "
                                + "columna (" + BRANCH_LENGTH + " caracteres): '" + branch + "'");
                    }
                    return branch;
                })
                .orElse(null);
    }

    /**
     * Rellena la rama que falta y dice si la escribio. Una rama ya escrita no se pisa, igual
     * que el texto de un articulo; y el booleano es lo que decide si hay que persistir, porque
     * el camino de «ningun articulo nuevo» salia sin guardar y la rama se perdia.
     *
     * <p>«Ya escrita» significa escrita <b>y declarada</b>. Una palabra que el vocabulario de
     * OKF no lista no es dato y esta guarda no la protege: el 16 dic 2026 la Ley 2452 de 2025
     * llevaba {@code procesal}, el catalogador razono {@code laboral} por su art. 1, y el
     * relleno salio con el log diciendo que escribia mientras la columna no se movia.
     */
    private boolean fillMissingBranch(NationalNormEntity existente, LegalBaseDTO data) {
        return Optional.ofNullable(existente.getBranchOfLaw())
                .filter(written -> !written.isBlank())
                .filter(declaredBranches::declares)
                .isEmpty()
                && Optional.ofNullable(branchWithinColumn(data.branchOfLaw()))
                        .map(branch -> {
                            existente.setBranchOfLaw(branch);
                            return true;
                        })
                        .orElse(false);
    }

    /**
     * Sin ids vienen todas, que es lo que necesita el relleno para encontrar las normas sin
     * rama. Una norma que no existe simplemente no sale.
     */
    public List<NormBranchDTO> branchesOf(List<Long> ids) {
        List<NationalNormEntity> norms = Optional.ofNullable(ids)
                .filter(asked -> !asked.isEmpty())
                .map(nationalNormRepository::findAllById)
                .orElseGet(nationalNormRepository::findAll);
        return norms.stream()
                .map(norm -> new NormBranchDTO(norm.getId(), norm.getBranchOfLaw()))
                .toList();
    }

    /**
     * Los valores del enumerado de plataforma ({@code ValidationStatus}), menos el
     * que esta puerta no otorga. Texto y no enumerado porque este modulo no depende
     * de plataforma; la lista esta en un solo sitio y su guarda, aqui.
     */
    private static final String PENDING_VALIDATION = "PENDIENTE_VALIDACION";
    private static final Set<String> INGESTABLE_STATUSES = Set.of(PENDING_VALIDATION, "INFERIDO");

    private static String ingestableStatus(String declared) {
        return Optional.ofNullable(declared)
                .filter(status -> !status.isBlank())
                .map(status -> INGESTABLE_STATUSES.stream()
                        .filter(allowed -> allowed.equalsIgnoreCase(status.trim()))
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Estado de validacion no ingerible: '" + status.trim()
                                        + "'. Por esta puerta solo entra " + INGESTABLE_STATUSES
                                        + ": lo que se ingiere no lo ha firmado nadie.")))
                .orElse(PENDING_VALIDATION);
    }

    private IngestResult ingest(LegalBaseDTO data, Consumer<NationalNormEntity> enrich) {
        Optional<NationalNormEntity> existente = nationalNormRepository.findByTitle(data.title());
        if (existente.isPresent()) {
            return completarArticulado(existente.get(), data);
        }
        var entity = buildEntity(data);
        enrich.accept(entity);
        nationalNormRepository.save(entity);
        log.debug("Ingested national norm: {}", data.title());
        return IngestResult.created();
    }

    /**
     * Completes a registered norm article by article; existing text is never rewritten.
     * The guard used to be per NORM, which made a partial articulado impossible to
     * finish — the Ley 1801 came in with 193 of its 243 articles.
     */
    private IngestResult completarArticulado(NationalNormEntity existente, LegalBaseDTO data) {
        boolean ramaRellenada = fillMissingBranch(existente, data);
        // La coleccion no se inicializa en la entidad: una norma cargada sin
        // articulos la trae en null, y sumarle ahi mismo explotaria.
        if (existente.getArticles() == null) {
            existente.setArticles(new ArrayList<>());
        }
        Set<String> yaEscritos = existente.getArticles().stream()
                .map(LegalBaseService::designacionDe)
                .collect(Collectors.toSet());

        // Same rule twice: the payload may not repeat an article, nor one already written.
        List<NationalNormArticleDTO> entrantes = Optional.ofNullable(data.articles()).orElseGet(List::of);
        List<NationalNormArticleDTO> nuevos = entrantes.stream()
                .filter(dto -> Objects.nonNull(dto) && Objects.nonNull(dto.content()))
                .collect(Collectors.toMap(
                        LegalBaseService::designacionDe, dto -> dto, (primero, ignorado) -> primero,
                        LinkedHashMap::new))
                .entrySet().stream()
                .filter(entrada -> !yaEscritos.contains(entrada.getKey()))
                .map(Map.Entry::getValue)
                .toList();

        if (nuevos.isEmpty()) {
            // La rama rellenada se persiste aunque no entre ningun articulo: por aqui pasa el
            // relleno de las normas ya ingeridas, que manda titulo y rama y ningun articulo.
            Optional.of(ramaRellenada).filter(Boolean::booleanValue)
                    .ifPresent(filled -> nationalNormRepository.save(existente));
            log.warn("Ingesta de '{}': ninguno de los {} articulo(s) del payload aporta algo nuevo; "
                            + "rama rellenada={}",
                    data.title(), entrantes.size(), ramaRellenada);
            return IngestResult.alreadyExists();
        }

        Optional.of(entrantes.size() - nuevos.size())
                .filter(descartados -> descartados > 0)
                .ifPresent(descartados -> log.warn(
                        "Ingesta de '{}': {} articulo(s) descartados por repetidos o ya presentes",
                        data.title(), descartados));

        // Se MUTA la coleccion que ya trae la entidad, no se reemplaza: sustituir
        // el PersistentBag de Hibernate por una lista inmutable de toList() hace
        // que el flush estalle con UnsupportedOperationException.
        nuevos.stream()
                .map(dto -> {
                    var article = nationalNormMapper.toArticleEntity(dto);
                    article.setNationalNorm(existente);
                    return article;
                })
                .forEach(existente.getArticles()::add);
        nationalNormRepository.save(existente);
        log.info("Articulado completado en norma ya registrada: {} (+{} articulos, {} en total). "
                + "Ahora si entran al vector store y el analizador puede citarlos.",
                data.title(), nuevos.size(), existente.getArticles().size());
        return IngestResult.articlesAdded();
    }

    private static String designacionDe(ArticleEntity entity) {
        return Optional.ofNullable(entity.getArticleLabel())
                .filter(label -> !label.isBlank())
                .orElseGet(() -> ArticleLabel.fromLegacy(entity.getArticleNumber(), entity.getArticleSuffix()));
    }

    /** Dos articulos con la misma designacion son el mismo articulo. */
    private static String designacionDe(NationalNormArticleDTO dto) {
        return Optional.ofNullable(dto.articleLabel())
                .filter(label -> !label.isBlank())
                .orElseGet(() -> ArticleLabel.fromLegacy(dto.articleNumber(), dto.articleSuffix()));
    }

    private NationalNormEntity buildEntity(LegalBaseDTO data) {
        var entity = nationalNormMapper.toEntity(data);
        Optional.ofNullable(data.articles())
                .filter(articles -> !articles.isEmpty())
                .map(articles -> articles.stream()
                        .map(dto -> {
                            var article = nationalNormMapper.toArticleEntity(dto);
                            article.setNationalNorm(entity);
                            return article;
                        })
                        .toList())
                .ifPresent(entity::setArticles);
        return entity;
    }
}