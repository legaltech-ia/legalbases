package com.tys.legalbases.application.mappers;

import com.tys.legalbases.application.dtos.LegalBaseDTO;
import com.tys.legalbases.application.dtos.NationalNormArticleDTO;
import com.tys.legalbases.domain.model.entity.ArticleEntity;
import com.tys.legalbases.domain.model.entity.NationalNormEntity;
import org.mapstruct.IterableMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.mapstruct.ReportingPolicy;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface NationalNormMapper {

    @Named("toDto")
    @Mapping(target = "articles", ignore = true)
    LegalBaseDTO toDto(NationalNormEntity entity);

    @Named("toDetailDto")
    LegalBaseDTO toDetailDto(NationalNormEntity entity);

    // Las notas se derivan del content: no hay columna, asi que no pueden desincronizarse.
    @Mapping(target = "sourceNotes",
            expression = "java(com.tys.legalbases.domain.model.ArticleSourceNotes.in(entity.getContent()))")
    NationalNormArticleDTO toArticleDto(ArticleEntity entity);

    @Mapping(target = "articles", ignore = true)
    NationalNormEntity toEntity(LegalBaseDTO dto);

    @Mapping(target = "nationalNorm", ignore = true)
    ArticleEntity toArticleEntity(NationalNormArticleDTO dto);

    @IterableMapping(qualifiedByName = "toDto")
    List<LegalBaseDTO> toDtoList(List<NationalNormEntity> entities);

    @IterableMapping(qualifiedByName = "toDetailDto")
    List<LegalBaseDTO> toDetailDtoList(List<NationalNormEntity> entities);

    List<NationalNormEntity> toEntityList(List<LegalBaseDTO> dtos);
}
