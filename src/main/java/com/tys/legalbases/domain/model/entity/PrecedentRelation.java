package com.tys.legalbases.domain.model.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "precedent_relations")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrecedentRelation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "jurisprudencia_origen_id", nullable = false)
    private JurisprudenciaEntity jurisprudenciaOrigen;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "jurisprudencia_destino_id", nullable = false)
    private JurisprudenciaEntity jurisprudenciaDestino;

    @Column(nullable = false)
    private String tipoRelacion;

    private String contexto;
}
