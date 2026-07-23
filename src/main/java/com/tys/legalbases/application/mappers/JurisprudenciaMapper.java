package com.tys.legalbases.application.mappers;

import com.tys.legalbases.application.dtos.JurisprudenciaDTO;
import com.tys.legalbases.application.dtos.PrecedenteDTO;
import com.tys.legalbases.domain.model.entity.JurisprudenciaEntity;
import com.tys.legalbases.domain.model.entity.PrecedentRelation;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface JurisprudenciaMapper {

    JurisprudenciaMapper INSTANCE = Mappers.getMapper(JurisprudenciaMapper.class);

    @Mapping(target = "precedentes", source = "precedentesSalientes")
    JurisprudenciaDTO toDto(JurisprudenciaEntity entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "precedentesSalientes", ignore = true)
    @Mapping(target = "precedentesEntrantes", ignore = true)
    JurisprudenciaEntity toEntity(JurisprudenciaDTO dto);

    PrecedenteDTO toPrecedenteDto(PrecedentRelation relation);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "jurisprudenciaOrigen", ignore = true)
    @Mapping(target = "jurisprudenciaDestino", ignore = true)
    PrecedentRelation toPrecedentRelation(PrecedenteDTO dto);

    List<JurisprudenciaDTO> toDtoList(List<JurisprudenciaEntity> entities);
    List<JurisprudenciaEntity> toEntityList(List<JurisprudenciaDTO> dtos);
}
