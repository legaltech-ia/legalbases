package com.tys.legalbases.application.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.Yaml;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * El vocabulario de ramas del derecho, leido del MISMO {@code ramas.yaml} que lee
 * {@code legal}. Dos lectores de una lista, nunca dos listas: una copia aqui se separaria
 * de la del catalogador, y esa divergencia es justo lo que deja entrar una rama invalida.
 *
 * <p>Un catalogo ilegible declara que <b>todo</b> es valido, no que nada lo sea: sin
 * vocabulario, esta clase no puede distinguir una rama buena de una mala, y bloquear el
 * relleno entero por un YAML a medio escribir seria peor que dejarlo pasar.
 */
@Slf4j
@Component
public class DeclaredBranches {

    private static final Path CATALOG =
            Path.of("brains", "plataforma-legaltech", "ramas.yaml");

    private static final String BRANCHES = "ramas";

    private final Path bundlesDir;
    private final AtomicReference<Set<String>> cached = new AtomicReference<>();

    public DeclaredBranches(@Value("${okf.bundles-dir}") String bundlesDir) {
        this.bundlesDir = Path.of(bundlesDir);
    }

    public boolean declares(String branch) {
        Set<String> declared = declared();
        return declared.isEmpty() || Optional.ofNullable(branch)
                .map(name -> name.trim().toLowerCase(Locale.ROOT))
                .filter(name -> !name.isBlank())
                .filter(declared::contains)
                .isPresent();
    }

    private Set<String> declared() {
        return cached.updateAndGet(loaded -> loaded != null && !loaded.isEmpty() ? loaded : read());
    }

    @SuppressWarnings("unchecked")
    private Set<String> read() {
        Path catalog = bundlesDir.resolve(CATALOG);
        try {
            Map<String, Object> front = (Map<String, Object>) new Yaml()
                    .loadAll(Files.readString(catalog)).iterator().next();
            return Set.copyOf(((Map<String, Object>) front.get(BRANCHES)).keySet());
        } catch (Exception unreadable) {
            log.warn("catalogo=ramas-ilegible ruta={} motivo={}. Toda rama pasa por valida.",
                    catalog.toAbsolutePath(), unreadable.getMessage());
            return Set.of();
        }
    }
}
