package com.tys.legalbases.application.mappers;

import com.tys.legalbases.application.dtos.LegalBaseDTO;
import com.tys.legalbases.domain.model.NoteKind;
import com.tys.legalbases.domain.model.SourceNote;
import com.tys.legalbases.domain.model.entity.ArticleEntity;
import com.tys.legalbases.domain.model.entity.NationalNormEntity;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.assertj.core.api.Assertions.assertThat;

class NationalNormMapperTest {

    private final NationalNormMapper mapper = Mappers.getMapper(NationalNormMapper.class);

    @Test
    void mapsAllColombianNormFields() {
        NationalNormEntity entity = new NationalNormEntity();
        entity.setTitle("Ley 1801 de 2016");
        entity.setDescription("Codigo Nacional de Seguridad y Convivencia Ciudadana");
        entity.setType("LEY");
        entity.setSourceUrl("https://www.suin-juriscol.gov.co/");
        entity.setTipo("Ley");
        entity.setNumero("1801");
        entity.setAnio(2016);
        entity.setSector("Interior");
        entity.setSubtipo("Ordinaria");
        entity.setVigencia("vigente");
        entity.setEntidad("Congreso de la Republica");
        entity.setMateria("Convivencia ciudadana");
        entity.setArticulos("243");

        LegalBaseDTO dto = mapper.toDto(entity);

        assertThat(dto.tipo()).isEqualTo("Ley");
        assertThat(dto.numero()).isEqualTo("1801");
        assertThat(dto.anio()).isEqualTo(2016);
        assertThat(dto.sector()).isEqualTo("Interior");
        assertThat(dto.subtipo()).isEqualTo("Ordinaria");
        assertThat(dto.vigencia()).isEqualTo("vigente");
        assertThat(dto.entidad()).isEqualTo("Congreso de la Republica");
        assertThat(dto.materia()).isEqualTo("Convivencia ciudadana");
        assertThat(dto.articulos()).isEqualTo("243");
    }

    /**
     * Las notas de la fuente viajan con el artículo porque quien las necesita está al otro
     * lado de la red: el servicio que compone el texto que lee el modelo. No hay columna
     * detrás, es derivación del content, así que no puede desincronizarse del texto.
     */
    @Test
    void anArticleCarriesTheNotesItsTextDeclares() {
        ArticleEntity entity = new ArticleEntity();
        entity.setArticleLabel("220");
        entity.setContent("La carga de la prueba corresponde al infractor. (Declarado "
                + "EXEQUIBLE, con excepción de la expresión subrayada, mediante Sentencia "
                + "de la Corte Constitucional C-225 de 2017)");

        assertThat(mapper.toArticleDto(entity).sourceNotes())
                .singleElement()
                .extracting(SourceNote::kind)
                .isEqualTo(NoteKind.UPHELD_EXCEPT);
    }

    /** 240 de los 332 artículos no traen nota: lista vacía, nunca nula. */
    @Test
    void anArticleWithoutNotesGetsAnEmptyListAndNeverNull() {
        ArticleEntity entity = new ArticleEntity();
        entity.setArticleLabel("27");
        entity.setContent("Texto del articulo.");

        assertThat(mapper.toArticleDto(entity).sourceNotes()).isEmpty();
    }

    /** Un artículo a medias no puede tumbar el mapeo de la norma entera. */
    @Test
    void anArticleWithNoContentStillMaps() {
        ArticleEntity entity = new ArticleEntity();
        entity.setArticleLabel("27");

        assertThat(mapper.toArticleDto(entity).sourceNotes()).isEmpty();
    }
}
