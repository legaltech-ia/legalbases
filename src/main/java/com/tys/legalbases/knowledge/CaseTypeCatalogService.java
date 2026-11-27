package com.tys.legalbases.knowledge;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * El catálogo de tipologías de un cerebro, leído del bundle montado.
 *
 * <p>Se cachea por cerebro porque los YAML del bundle no cambian en caliente: un
 * fichero nuevo entra con el despliegue, igual que el resto del contenido OKF. Lo que
 * no se cachea es la ausencia — ver {@link #catalogFor(String)}.
 */
@Slf4j
@Service
public class CaseTypeCatalogService {

    // El brainId nombra una carpeta del bundle, asi que solo puede ser un nombre
    // simple: cualquier otra cosa se rechaza ANTES de tocar el disco.
    private static final Pattern PLAIN_FOLDER_NAME = Pattern.compile("[a-z0-9-]+");

    private final Path bundlesDir;
    private final CaseTypeCatalogParser parser;
    private final Map<String, List<CaseTypeCatalogEntry>> byBrain = new ConcurrentHashMap<>();

    public CaseTypeCatalogService(@Value("${okf.bundles-dir}") String bundlesDir, CaseTypeCatalogParser parser) {
        this.bundlesDir = Path.of(bundlesDir);
        this.parser = parser;
    }

    /**
     * Vacío cuando el cerebro no existe o no declara tipologías: el llamador responde 404.
     *
     * <p>Solo se cachea lo que se pudo leer. La ausencia NO se cachea: el servicio puede
     * arrancar antes de que el bundle esté montado, y guardar esa lista vacía dejaba al
     * despacho sin poder radicar hasta un reinicio, con el bundle ya ahí.
     */
    public Optional<List<CaseTypeCatalogEntry>> catalogFor(String brainId) {
        return Optional.ofNullable(brainId)
                .filter(id -> PLAIN_FOLDER_NAME.matcher(id).matches())
                .map(id -> Optional.ofNullable(byBrain.get(id)).orElseGet(() -> cache(id, read(id))))
                .filter(entries -> !entries.isEmpty());
    }

    private List<CaseTypeCatalogEntry> cache(String brainId, List<CaseTypeCatalogEntry> entries) {
        if (!entries.isEmpty()) byBrain.put(brainId, entries);
        return entries;
    }

    private List<CaseTypeCatalogEntry> read(String brainId) {
        Path brain = bundlesDir.resolve("brains").resolve(brainId);
        try {
            return readString(brain.resolve("tipologias.yaml"))
                    .map(typologies -> parser.parse(typologies, readString(brain.resolve("maquinas-estado.yaml")).orElse("")))
                    .orElseGet(List::of);
        } catch (RuntimeException malformed) {
            // Un YAML a medio escribir se contesta como «no hay catálogo»: el agente
            // pide los datos a mano. Reventar aquí tumba el turno entero.
            log.warn("El catálogo del cerebro '{}' no se pudo leer: {}", brainId, malformed.getMessage());
            return List.of();
        }
    }

    private static Optional<String> readString(Path file) {
        try {
            return Files.isRegularFile(file) ? Optional.of(Files.readString(file)) : Optional.empty();
        } catch (IOException unreadable) {
            return Optional.empty();
        }
    }
}
