package com.tys.legalbases.domain.model.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

/**
 * Arista del grafo: "origen [relacion] destino".
 * Ej: sentencia C-282/2017 [condiciona] Ley 1801 art. 27.
 */
@Entity
@Table(name = "aristas_juridicas", uniqueConstraints = {
        @UniqueConstraint(name = "uk_arista", columnNames = {"origen_id", "destino_id", "relacion"})
})
@Getter
@Setter
public class AristaJuridicaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "origen_id", nullable = false)
    private NodoJuridicoEntity origen;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "destino_id", nullable = false)
    private NodoJuridicoEntity destino;

    /** deroga | modifica | interpreta | condiciona | cita */
    @Column(nullable = false, length = 30)
    private String relacion;

    /** Fecha desde la que la relación surte efectos. */
    @Column(name = "vigente_desde")
    private LocalDate vigenteDesde;
}
