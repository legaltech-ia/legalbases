package com.tys.legalbases.knowledge;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * El único lector de YAML de los bundles OKF.
 *
 * <p>Un bundle es contenido jurídico: mapas, listas y texto. Con el constructor
 * por defecto, una etiqueta global del fichero instancia clases arbitrarias de
 * la JVM, así que editar un YAML sería ejecutar código. Pasa por aquí para que
 * esa decisión viva en un solo sitio y no en cada parser.
 */
public final class BundleYaml {

    private BundleYaml() {
        throw new AssertionError("Cannot instantiate utility class");
    }

    /** Un lector nuevo por uso: {@link Yaml} no es seguro entre hilos. */
    public static Yaml reader() {
        return new Yaml(new SafeConstructor(new LoaderOptions()));
    }
}
