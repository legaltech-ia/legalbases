package com.tys.legalbases.application.mappers;

import com.tys.legalbases.application.dtos.CaseLawDTO;
import com.tys.legalbases.application.dtos.PrecedentDTO;
import com.tys.legalbases.domain.model.entity.CaseLawEntity;
import com.tys.legalbases.domain.model.entity.PrecedentRelation;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface CaseLawMapper {

    CaseLawMapper INSTANCE = Mappers.getMapper(CaseLawMapper.class);

    @Mapping(target = "precedents", source = "outgoingPrecedents")
    CaseLawDTO toDto(CaseLawEntity entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "outgoingPrecedents", ignore = true)
    @Mapping(target = "incomingPrecedents", ignore = true)
    CaseLawEntity toEntity(CaseLawDTO dto);

    PrecedentDTO toPrecedentDto(PrecedentRelation relation);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "sourceCaseLaw", ignore = true)
    @Mapping(target = "targetCaseLaw", ignore = true)
    PrecedentRelation toPrecedentRelation(PrecedentDTO dto);

    List<CaseLawDTO> toDtoList(List<CaseLawEntity> entities);
    List<CaseLawEntity> toEntityList(List<CaseLawDTO> dtos);
}
