package com.tys.legalbases.application.service;

import com.tys.legalbases.application.dtos.LegalBaseDTO;
import com.tys.legalbases.application.dtos.NormBranchDTO;
import com.tys.legalbases.application.mappers.NationalNormMapper;
import com.tys.legalbases.domain.model.entity.NationalNormEntity;
import com.tys.legalbases.domain.model.repository.NationalNormRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * La rama del derecho de una norma, que hasta el 13 dic 2026 se calculaba en el
 * catalogador y se tiraba.
 *
 * <p>Es nullable a proposito: una norma que nadie ha catalogado no tiene rama, y eso no
 * es un error. Lo que si seria un defecto es que una norma <b>ya ingerida</b> no pudiera
 * recibir la suya: el camino de «la norma ya existe» no aplica el enriquecimiento, asi
 * que el relleno de las 13 normas del corpus no habria escrito ninguna.
 */
@ExtendWith(MockitoExtension.class)
class NationalNormBranchOfLawTest {

    private static final String TITULO = "Ley 57 de 1887";

    @Mock private NationalNormRepository nationalNormRepository;
    @Mock private NationalNormMapper nationalNormMapper;
    @Mock private S3Service s3Service;
    @Mock private DeclaredBranches declaredBranches;

    @InjectMocks private LegalBaseService legalBaseService;

    /** El mapper es un doble: sin una entidad que devolver, buildEntity no llega a la guarda. */
    @org.junit.jupiter.api.BeforeEach
    void mapperDevuelveEntidad() {
        org.mockito.Mockito.lenient()
                .when(nationalNormMapper.toEntity(any()))
                .thenReturn(new NationalNormEntity());
        org.mockito.Mockito.lenient()
                .when(declaredBranches.declares(any()))
                .thenAnswer(call -> List.of("civil", "penal", "laboral", "familia", "administrativo",
                        "comercial", "constitucional", "policivo", "tributario")
                        .contains(call.<String>getArgument(0)));
    }

    private static LegalBaseDTO conRama(String branchOfLaw) {
        return new LegalBaseDTO(null, TITULO, "Codigo Civil", "LEY", null,
                "https://ejemplo/codigo-civil", List.of(), "ley", "57", 1887,
                null, null, null, null, null, null, null, branchOfLaw);
    }

    private NationalNormEntity captured() {
        ArgumentCaptor<NationalNormEntity> saved = ArgumentCaptor.forClass(NationalNormEntity.class);
        org.mockito.Mockito.verify(nationalNormRepository).save(saved.capture());
        return saved.getValue();
    }

    @Test
    void elIngresoConRamaLaPersiste() {
        when(nationalNormRepository.findByTitle(TITULO)).thenReturn(Optional.empty());

        legalBaseService.ingestFromDto(conRama("civil"));

        assertThat(captured().getBranchOfLaw()).isEqualTo("civil");
    }

    @Test
    void elIngresoSinRamaDejaLaColumnaNula() {
        when(nationalNormRepository.findByTitle(TITULO)).thenReturn(Optional.empty());

        legalBaseService.ingestFromDto(conRama(null));

        assertThat(captured().getBranchOfLaw())
                .withFailMessage("una norma sin catalogar no tiene rama, y eso no es un error")
                .isNull();
    }

    /** Rellenar un nulo no es reescribir texto: es lo unico que deja catalogar lo ya ingerido. */
    @Test
    void unaNormaQueYaExisteRecibeLaRamaQueLeFaltaba() {
        NationalNormEntity existente = new NationalNormEntity();
        existente.setTitle(TITULO);
        existente.setArticles(new ArrayList<>());
        when(nationalNormRepository.findByTitle(TITULO)).thenReturn(Optional.of(existente));

        legalBaseService.ingestFromDto(conRama("civil"));

        assertThat(existente.getBranchOfLaw()).isEqualTo("civil");
    }

    /**
     * El rojo que la primera version de esta prueba no podia dar: afirmaba sobre el objeto en
     * memoria, no sobre el guardado. Medido en vivo el 13 dic 2026 con el stack levantado: la
     * Ley 1098 y la Ley 906 salieron con `guardados=1` y `branch_of_law` siguio en nulo.
     */
    @Test
    void laRamaRellenadaSePersiste() {
        NationalNormEntity existente = new NationalNormEntity();
        existente.setTitle(TITULO);
        existente.setArticles(new ArrayList<>());
        when(nationalNormRepository.findByTitle(TITULO)).thenReturn(Optional.of(existente));

        legalBaseService.ingestFromDto(conRama("civil"));

        org.mockito.Mockito.verify(nationalNormRepository).save(existente);
    }

    @Test
    void unaNormaQueYaTieneRamaNoLaPierde() {
        NationalNormEntity existente = new NationalNormEntity();
        existente.setTitle(TITULO);
        existente.setArticles(new ArrayList<>());
        existente.setBranchOfLaw("civil");
        when(nationalNormRepository.findByTitle(TITULO)).thenReturn(Optional.of(existente));

        legalBaseService.ingestFromDto(conRama("penal"));

        assertThat(existente.getBranchOfLaw())
                .withFailMessage("la rama ya escrita no se pisa por esta puerta")
                .isEqualTo("civil");
    }

    /**
     * Una rama que el vocabulario de OKF no declara no es dato: es ruido, y la guarda de «no se
     * pisa» existe para proteger dato. Medido en vivo el 16 dic 2026: la Ley 2452 de 2025 estaba
     * guardada como {@code procesal}, el catalogador razono {@code laboral} leyendo su art. 1
     * —«especialidad laboral y de seguridad social»— y el relleno salio con el log diciendo
     * {@code rama=laboral} mientras la columna seguia en {@code procesal}. Un rechazo legible
     * como exito, otra vez por esta misma puerta.
     */
    @Test
    void unaRamaQueNadieDeclaraSiSeReemplaza() {
        NationalNormEntity existente = new NationalNormEntity();
        existente.setTitle(TITULO);
        existente.setArticles(new ArrayList<>());
        existente.setBranchOfLaw("procesal");
        when(nationalNormRepository.findByTitle(TITULO)).thenReturn(Optional.of(existente));

        legalBaseService.ingestFromDto(conRama("laboral"));

        assertThat(existente.getBranchOfLaw())
                .withFailMessage("una rama que ningun cerebro atiende se queda para siempre")
                .isEqualTo("laboral");
    }

    @Test
    void unaRamaMasLargaQueLaColumnaSeRechazaNombrandola() {
        assertThatThrownBy(() -> legalBaseService.ingestFromDto(conRama("x".repeat(41))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("rama");
    }

    @Test
    void lasRamasSeConsultanPorIdsYSinIdsVienenTodas() {
        NationalNormEntity civil = norm(1L, "civil");
        NationalNormEntity sinRama = norm(2L, null);
        when(nationalNormRepository.findAllById(List.of(1L))).thenReturn(List.of(civil));
        when(nationalNormRepository.findAll()).thenReturn(List.of(civil, sinRama));

        assertThat(legalBaseService.branchesOf(List.of(1L)))
                .containsExactly(new NormBranchDTO(1L, "civil"));
        assertThat(legalBaseService.branchesOf(List.of()))
                .withFailMessage("sin ids el relleno necesita todas, incluidas las que no tienen rama")
                .containsExactly(new NormBranchDTO(1L, "civil"), new NormBranchDTO(2L, null));
    }

    private static NationalNormEntity norm(Long id, String branch) {
        NationalNormEntity entity = new NationalNormEntity();
        entity.setId(id);
        entity.setBranchOfLaw(branch);
        return entity;
    }
}
