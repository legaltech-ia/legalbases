package com.tys.legalbases.knowledge;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tys.legalbases.config.CacheConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * Mirrors the OKF bundle (repo/S3 mount, property okf.bundles-dir) into
 * knowledge_nodes: upserts what the sweep finds and prunes what it no
 * longer finds. The bundle stays the editing source of truth; runtime reads go
 * to SQL through KnowledgeNodeQueryService's cache, which this sync evicts.
 */
@Slf4j
@Service
public class KnowledgeGraphSyncService {

    private static final Set<String> SCANNED_SUBDIRS = Set.of("brains", "professional-role", "workspaces");
    /**
     * Prefijos que dejaron de escanearse. La poda solo visita los de SCANNED_SUBDIRS, asi que
     * un eje renombrado deja los suyos vivos: `rol/` quedo con 15 nodos tras pasar a
     * `professional-role/`. Se declara aqui y no se adivina «todo lo que no se escanea»,
     * porque el playbook de un abogado vive fuera del barrido a proposito.
     */
    private static final Set<String> RETIRED_SUBDIRS = Set.of("rol");
    private static final Set<String> SUPPORTED_EXTENSIONS = Set.of(".md", ".yaml", ".yml");
    /**
     * La configuración de los agentes no es conocimiento jurídico: si se indexa, el
     * agente se encuentra su propio prompt —y los que se descartaron— como contexto.
     */
    private static final String AGENT_CONFIG_DIR = "agentes";

    private final KnowledgeNodeRepository repository;
    private final FrontMatterParser parser;
    private final Path bundlesDir;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public KnowledgeGraphSyncService(
            KnowledgeNodeRepository repository,
            FrontMatterParser parser,
            @Value("${okf.bundles-dir}") String bundlesDir) {
        this.repository = repository;
        this.parser = parser;
        this.bundlesDir = Path.of(bundlesDir);
    }

    @CacheEvict(cacheNames = {CacheConfig.KNOWLEDGE_NODES, CacheConfig.KNOWLEDGE_NODES_BY_TYPE, CacheConfig.WORKSPACE_CONTEXT}, allEntries = true)
    public SyncResult syncAll() {
        return Files.isDirectory(bundlesDir) ? syncArtifacts() : missingBundleDir();
    }

    private SyncResult missingBundleDir() {
        return new SyncResult(0, 0, List.of("Bundle directory not found: " + bundlesDir.toAbsolutePath()));
    }

    private SyncResult syncArtifacts() {
        List<String> errors = new ArrayList<>();
        // Lo que se indexó antes de excluir esa carpeta no se queda ahí.
        repository.deleteAgentConfigurationNodes();
        List<SweptSubdir> swept = sweep(errors);
        List<Path> artifacts = swept.stream().flatMap(subdir -> subdir.artifacts().stream()).toList();
        List<SweptIdentity> identities = upsertAll(artifacts, errors);
        int upserted = identities.size();
        int pruned = pruneAll(swept, declaredIdentities(identities)) + pruneRetiredSubdirs();

        log.info("Knowledge graph sync complete: {} upserted, {} pruned, {} errors", upserted, pruned, errors.size());
        return new SyncResult(upserted, artifacts.size() - upserted - errors.size(), errors);
    }

    /** Un subdirectorio del barrido y lo que tenía: solo entra si se recorrió entero y sin error. */
    private record SweptSubdir(String name, List<Path> artifacts) {
    }

    /** Un fichero que el barrido sincronizó y la identidad que declara, si declara alguna. */
    private record SweptIdentity(String sourceKey, Optional<String> declaredConceptId) {
    }

    /**
     * {@code sourceKey} → la identidad que el fichero declara. Solo los ficheros que se
     * sincronizaron bien y que la declaran: de los demás no se sabe cuál de sus filas es la
     * buena, y adivinar borra la viva.
     */
    private static Map<String, String> declaredIdentities(List<SweptIdentity> identities) {
        return identities.stream()
                .flatMap(identity -> identity.declaredConceptId().stream()
                        .map(conceptId -> Map.entry(identity.sourceKey(), conceptId)))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (first, ignored) -> first));
    }

    private List<SweptSubdir> sweep(List<String> errors) {
        return SCANNED_SUBDIRS.stream()
                .filter(name -> Files.isDirectory(bundlesDir.resolve(name)))
                .map(name -> artifactsIn(name, errors))
                .flatMap(Optional::stream)
                .toList();
    }

    private Optional<SweptSubdir> artifactsIn(String name, List<String> errors) {
        Path dir = bundlesDir.resolve(name);
        try (Stream<Path> walk = Files.walk(dir)) {
            return Optional.of(new SweptSubdir(name, walk.filter(Files::isRegularFile)
                    .filter(p -> !esConfiguracionDeAgente(p))
                    .filter(p -> SUPPORTED_EXTENSIONS.stream().anyMatch(ext -> p.toString().endsWith(ext)))
                    .toList()));
        } catch (IOException e) {
            errors.add("Failed to walk " + dir + ": " + e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Sin poda, un nodo retirado del bundle sigue vivo en la tabla y se recupera como contexto,
     * ya sin fichero que un abogado pueda corregir. Solo se poda un subdirectorio recorrido
     * entero y con contenido: un montaje a medias no se interpreta como «no hay ficheros».
     */
    private int pruneAll(List<SweptSubdir> swept, Map<String, String> declaredIdentities) {
        return swept.stream()
                .filter(subdir -> !subdir.artifacts().isEmpty())
                .mapToInt(subdir -> prune(subdir, declaredIdentities))
                .sum();
    }

    /** Lo que quedo bajo un prefijo retirado: sin fichero en el bundle, nadie puede corregirlo. */
    private int pruneRetiredSubdirs() {
        return RETIRED_SUBDIRS.stream()
                .peek(prefix -> log.info("Pruning retired subdir {}/", prefix))
                .mapToInt(repository::deleteBySourceKeyPrefix)
                .sum();
    }

    private int prune(SweptSubdir subdir, Map<String, String> declaredIdentities) {
        Set<String> alive = subdir.artifacts().stream().map(this::sourceKeyOf).collect(Collectors.toSet());
        List<KnowledgeNodeEntity> stale = repository.findBySourceKeyStartingWith(subdir.name() + "/").stream()
                .filter(node -> !InspectorTemplateService.isPersonalOverride(node.getSourceKey()))
                .filter(node -> fileLeftTheBundle(node, alive) || identityNoLongerDeclared(node, declaredIdentities))
                .toList();

        stale.forEach(node -> log.info("Pruning knowledge node {}: {}", node.getConceptId(), node.getSourceKey()));
        repository.deleteAll(stale);
        return stale.size();
    }

    private static boolean fileLeftTheBundle(KnowledgeNodeEntity node, Set<String> alive) {
        return !alive.contains(node.getSourceKey());
    }

    /**
     * El fichero sigue ahí, pero esa identidad ya no es la suya. El nodo bueno es el que el
     * fichero <b>declara</b>, nunca el más reciente: decidirlo por {@code syncedAt} dejaría que
     * una resincronización vieja le ganara a la identidad declarada.
     */
    private static boolean identityNoLongerDeclared(KnowledgeNodeEntity node, Map<String, String> declaredIdentities) {
        return Optional.ofNullable(declaredIdentities.get(node.getSourceKey()))
                .filter(declared -> !declared.equals(node.getConceptId()))
                .isPresent();
    }

    private String sourceKeyOf(Path artifact) {
        return bundlesDir.relativize(artifact).toString().replace('\\', '/');
    }

    private static boolean esConfiguracionDeAgente(Path artifact) {
        return StreamSupport.stream(artifact.spliterator(), false)
                .anyMatch(parte -> AGENT_CONFIG_DIR.equals(parte.toString()));
    }

    private List<SweptIdentity> upsertAll(List<Path> artifacts, List<String> errors) {
        return artifacts.stream()
                .map(artifact -> tryUpsert(artifact, errors))
                .flatMap(Optional::stream)
                .toList();
    }

    /** Vacío si falló —el error queda registrado—; si no, lo que el fichero resultó declarar. */
    private Optional<SweptIdentity> tryUpsert(Path artifact, List<String> errors) {
        try {
            return Optional.of(upsertArtifact(artifact));
        } catch (Exception e) {
            log.warn("Failed to sync artifact {}: {}", artifact, e.getMessage());
            errors.add(artifact + ": " + e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Por el {@code @Id} y no por el {@code sourceKey}: dos filas con el mismo fichero —una
     * de ellas huérfana de una identidad vieja— hacían estallar la sincronización entera con
     * «Query did not return a unique result», y así el barrido no llegaba nunca a leer la
     * identidad que el fichero declara, que es justo lo que deja irse a la huérfana.
     */
    private SweptIdentity upsertArtifact(Path artifact) throws IOException {
        String content = Files.readString(artifact);
        ParsedArtifact parsed = parser.parse(content, bundlesDir.relativize(artifact));
        String sourceKey = sourceKeyOf(artifact);

        KnowledgeNodeEntity entity = repository.findById(parsed.conceptId())
                .orElseGet(KnowledgeNodeEntity::new);

        entity.setConceptId(parsed.conceptId());
        entity.setTitle(parsed.title());
        entity.setConceptType(parsed.conceptType());
        entity.setBrainId(parsed.brainId());
        entity.setWorkspaceType(parsed.workspaceType());
        entity.setIaEnabled(parsed.iaEnabled());
        entity.setLastVerified(parsed.lastVerified());
        entity.setVersion(parsed.version());
        entity.setDocumentBody(parsed.documentBody());
        entity.setSourceKey(sourceKey);
        entity.setSyncedAt(java.time.LocalDateTime.now());
        try {
            entity.setMetadataConfig(objectMapper.writeValueAsString(parsed.metadataConfig()));
            entity.setLinksTo(objectMapper.writeValueAsString(parsed.linksTo()));
        } catch (Exception e) {
            throw new IOException("Failed to serialize metadata for " + artifact, e);
        }

        repository.save(entity);
        return new SweptIdentity(sourceKey, declaredConceptId(parsed));
    }

    /**
     * Solo la identidad que el fichero <b>declara</b>: cuando no la declara, el parser cae al
     * slug de la ruta, y ese slug no sirve para decidir qué fila es la buena.
     */
    private static Optional<String> declaredConceptId(ParsedArtifact parsed) {
        return Optional.ofNullable(parsed.metadataConfig().get("concept_id"))
                .map(String::valueOf)
                .filter(declared -> !declared.isBlank());
    }
}
