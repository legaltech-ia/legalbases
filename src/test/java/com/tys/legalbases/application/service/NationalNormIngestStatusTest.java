package com.tys.legalbases.application.service;

import com.tys.legalbases.application.dtos.LegalBaseDTO;
import com.tys.legalbases.application.mappers.NationalNormMapper;
import com.tys.legalbases.domain.model.entity.NationalNormEntity;
import com.tys.legalbases.domain.model.repository.NationalNormRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Lo que entra por la puerta de ingesta <b>no lo ha firmado nadie</b>.
 *
 * <p>El conector MCP trae el texto publicado de un portal del Estado: el pasaje
 * existe y su texto es el que publica la fuente, pero ningun abogado lo ha
 * validado. Asi que entra como {@code PENDIENTE_VALIDACION} y por esta puerta
 * <b>no se puede entrar como validado</b>, ni pidiendolo.
 *
 * <p>El estado se guarda como texto y la autoridad del enumerado vive en
 * {@code co.legaltech.conocimiento.ValidationStatus}: este modulo no depende de
 * plataforma, y traerse un modulo entero por tres valores costaba mas que
 * guardarlos como cadena con su guarda.
 */
@ExtendWith(MockitoExtension.class)
class NationalNormIngestStatusTest {

    private static final String TITULO = "CONSTITUCION POLITICA DE 1991";

    @Mock private NationalNormRepository nationalNormRepository;
    @Mock private NationalNormMapper nationalNormMapper;
    @Mock private S3Service s3Service;

    @InjectMocks private LegalBaseService legalBaseService;

    private static LegalBaseDTO delConector(String validationStatus) {
        return new LegalBaseDTO(null, TITULO, "Traida por el conector", "CONSTITUCION", null,
                // Sin articulado: lo que esta prueba fija es el estado, y el mapeo de
                // articulos lo cubre LegalBaseServiceIngestTest.
                "https://www.suin-juriscol.gov.co/ejemplo", List.of(),
                "constitucion", "1991", 1991, null, null, null, null, null, null, validationStatus, null);
    }

    /** El mapper es un doble: sin una entidad que devolver, buildEntity no llega a la guarda. */
    @BeforeEach
    void mapperDevuelveEntidad() {
        lenient().when(nationalNormMapper.toEntity(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new NationalNormEntity());
    }

    private NationalNormEntity guardada() {
        ArgumentCaptor<NationalNormEntity> captor = ArgumentCaptor.forClass(NationalNormEntity.class);
        verify(nationalNormRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void loIngeridoSinEstadoQuedaPendienteDeValidacion() {
        when(nationalNormRepository.findByTitle(TITULO)).thenReturn(Optional.empty());

        legalBaseService.ingestFromDto(delConector(null));

        assertThat(guardada().getValidationStatus()).isEqualTo("PENDIENTE_VALIDACION");
    }

    /** Lo firma un abogado, no una llamada HTTP. Pedirlo por esta puerta se rechaza. */
    @Test
    void porEstaPuertaNoSePuedeEntrarComoValidado() {
        assertThatThrownBy(() -> legalBaseService.ingestFromDto(delConector("VALIDADO")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("VALIDADO");

        verify(nationalNormRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    /** Un valor que no es del enumerado se rechaza nombrandolo: guardarlo seria un estado inventado. */
    @Test
    void unEstadoDesconocidoSeRechazaNombrandolo() {
        assertThatThrownBy(() -> legalBaseService.ingestFromDto(delConector("CASI_VALIDADO")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("CASI_VALIDADO");
    }

    /** INFERIDO si lo pide: es un estado legitimo del enumerado, y no afirma vigencia. */
    @Test
    void elEstadoInferidoSeAcepta() {
        when(nationalNormRepository.findByTitle(TITULO)).thenReturn(Optional.empty());

        legalBaseService.ingestFromDto(delConector("INFERIDO"));

        assertThat(guardada().getValidationStatus()).isEqualTo("INFERIDO");
    }
}
