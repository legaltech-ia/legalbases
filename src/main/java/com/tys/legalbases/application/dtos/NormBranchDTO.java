package com.tys.legalbases.application.dtos;

/** La rama del derecho de una norma. Nula cuando nadie la ha catalogado todavia. */
public record NormBranchDTO(Long normId, String branchOfLaw) {
}
