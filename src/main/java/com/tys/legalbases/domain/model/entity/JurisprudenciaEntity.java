package com.tys.legalbases.domain.model.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "jurisprudencia")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JurisprudenciaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String corte;

    private String sala;

    @Column(nullable = false)
    private String radicado;

    @Column(nullable = false)
    private LocalDateTime fecha;

    private String ponente;

    @Column(nullable = false)
    private String temaPrincipal;

    @Column(nullable = false)
    private String tipoDecision;

    @Column(columnDefinition = "TEXT")
    private String textoCompleto;

    @Column(columnDefinition = "TEXT")
    private String resumen;

    private String urlFuente;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "jurisprudenciaOrigen", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<PrecedentRelation> precedentesSalientes = new ArrayList<>();

    @OneToMany(mappedBy = "jurisprudenciaDestino", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<PrecedentRelation> precedentesEntrantes = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
