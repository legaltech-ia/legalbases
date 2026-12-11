package com.tys.legalbases.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * El texto es el del corpus, medido el 11 dic 2026 sobre las 8 normas y 737 articulos
 * de legal_bases.articles. Las cinco ultimas pruebas son las cinco clausulas que la
 * primera version de la expresion leyo mal: una relacion inventada se lee como hecho
 * juridico y nadie la puede desmentir.
 */
class ModificationClauseReaderTest {

    @Test
    void leeLaClausulaQueModificaElArticulo205DeLaLey1801() {
        ModificationClause clause = ModificationClauseReader.read(
                "(Modificado por el Art. 21 del Decreto 207 de 2022). Modifíquese el numeral 4, "
                        + "y adiciónense los numerales 19, 20 y 21 al Artículo 205 de la Ley 1801 de 2016, "
                        + "el cual quedará así: ARTÍCULO 205. Atribuciones...").orElseThrow();

        assertThat(clause).isEqualTo(new ModificationClause("modifica", "Ley 1801 de 2016", "205"));
    }

    @Test
    void laAdicionTambienEsUnaModificacion() {
        assertThat(ModificationClauseReader.read(
                "Adiciónese los numerales 8, 9, 10 y 11 al Artículo 27 de la Ley 1801 de 2016, "
                        + "el cual quedará así: ARTÍCULO 27.").orElseThrow())
                .isEqualTo(new ModificationClause("modifica", "Ley 1801 de 2016", "27"));
    }

    @Test
    void laDesignacionConLetraNoSePierde() {
        assertThat(ModificationClauseReader.read(
                "Adiciónese un Artículo 264A a la Ley 599 de 2000, del siguiente tenor: "
                        + "ARTÍCULO 264A. Avasallamiento...").orElseThrow().targetArticleLabel())
                .isEqualTo("264A");
    }

    @Test
    void elCorteEvitaLaNormaCitadaDentroDelArticuloTranscrito() {
        assertThat(ModificationClauseReader.read(
                "Modifíquese el Artículo 17 de la Ley 2126 de 2021, el cual quedara así: "
                        + "ARTICULO 17. Modifíquese el Artículo 5 de la Ley 294 de 1996, modificado por "
                        + "el Artículo 2 de la Ley 575 de 2000").orElseThrow())
                .isEqualTo(new ModificationClause("modifica", "Ley 2126 de 2021", "17"));
    }

    @Test
    void leeLaNormaQueVieneDetrasDeLaDesignacion() {
        assertThat(ModificationClauseReader.read(
                "Modifíquese el Artículo 218 de la Ley 1708 de 2014 quedara así: ARTÍCULO 218. "
                        + "Vigencia.").orElseThrow())
                .isEqualTo(new ModificationClause("modifica", "Ley 1708 de 2014", "218"));
    }

    /** Ley 1437 art. 309: nombra varias normas, asi que la primera no es «la» derogada. */
    @Test
    void laDerogatoriaEnBloqueNoProduceRelacion() {
        assertThat(ModificationClauseReader.read(
                "Deróganse a partir de la vigencia dispuesta en el artículo anterior todas las "
                        + "disposiciones que sean contrarias a este Código, en especial, el Decreto 01 de "
                        + "1984, el Decreto 2304 de 1989. Derógase también el inciso 5 del artículo 35 de "
                        + "la Ley 640 del 2001, modificado por el artículo 52 de la Ley 1395 de 2010, en "
                        + "la siguiente frase:")).isEmpty();
    }

    /** Ley 1774 arts. 2 y 6: un codigo sin numero ni ano no se resuelve a un nodo. */
    @Test
    void elCodigoSinNumeroNiAnoNoSePuedeResolver() {
        assertThat(ModificationClauseReader.read(
                "Modifíquese el artículo 655 del Código Civil, así: ARTÍCULO 655. Muebles.")).isEmpty();
        assertThat(ModificationClauseReader.read(
                "Adiciónese el artículo 37 del Código de Procedimiento Penal con un numeral")).isEmpty();
    }

    /** Ley 1774 art. 5: anade un titulo entero, no un articulo. */
    @Test
    void sinDesignacionDeArticuloNoHayRelacion() {
        assertThat(ModificationClauseReader.read(
                "Adiciónese al Código Penal el siguiente título: TÍTULO XI-A: DE LOS DELITOS "
                        + "CONTRA LOS ANIMALES. ARTÍCULO 339A. El que maltrate a un animal doméstico. "
                        + "PARÁGRAFO 3°. Quienes adelanten las conductas descritas en el artículo 7° de "
                        + "la Ley 84 de 1989 no serán objeto de las penas previstas en esta ley.")).isEmpty();
    }

    /**
     * Ley 1437 art. 309 con la errata del corpus corregida: «derogado» seria falso, porque el
     * articulo sigue vigente menos un inciso, y el aviso diria que no se cite.
     */
    @Test
    void laDerogatoriaDeUnIncisoNoDerogaElArticuloEntero() {
        assertThat(ModificationClauseReader.read(
                "Derógase también el inciso 5 del artículo 35 de la Ley 640 de 2001.")).isEmpty();
    }

    /** Una designacion punteada truncada a su primer numero senala un articulo que nadie toco. */
    @Test
    void laDesignacionPunteadaNoSeTruncaAUnNumero() {
        assertThat(ModificationClauseReader.read(
                "Adiciónese el artículo 2.2.8.18.1.1 al Decreto 1066 de 2015, así:")).isEmpty();
    }

    /** Ley 2197 art. 64: el Decreto 898 modifico a la modificadora, no es el destino. */
    @Test
    void laNormaQueModificoALaModificadoraNoEsElDestino() {
        assertThat(ModificationClauseReader.read(
                "Modifíquese el Decreto Ley 016 de 2014, especialmente los Artículos 2, 29 y 36, "
                        + "modificado por el Decreto Ley 898 de 2017 en el sentido que")).isEmpty();
    }

    @Test
    void unArticuloSinVerboDeModificacionNoProduceNada() {
        assertThat(ModificationClauseReader.read(
                "ARTÍCULO 220. Competencia. Corresponde a los inspectores de policía")).isEmpty();
    }
}
