package com.tys.legalbases.knowledge;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface KnowledgeNodeRepository extends JpaRepository<KnowledgeNodeEntity, String> {

    List<KnowledgeNodeEntity> findByBrainIdAndConceptType(String brainId, String conceptType);

    List<KnowledgeNodeEntity> findByBrainId(String brainId);

    @Query("select distinct n.brainId from KnowledgeNodeEntity n")
    List<String> findDistinctBrainIds();

    Optional<KnowledgeNodeEntity> findBySourceKey(String sourceKey);

    List<KnowledgeNodeEntity> findByConceptType(String conceptType);

    List<KnowledgeNodeEntity> findBySourceKeyStartingWith(String prefix);

    // Count of rows removed; 0 when the sourceKey doesn't exist, keeping deletes naturally idempotent.
    long deleteBySourceKey(String sourceKey);

    /**
     * Borra los nodos que salieron de `.../agentes/...`: configuración de agentes que
     * se indexó como conocimiento jurídico. Se llama en cada sincronización para que
     * lo ya guardado —incluidos ficheros que luego se borraron del bundle— no siga
     * volviendo al agente como si fuera contexto OKF.
     */
    @Modifying
    @Transactional
    @Query("delete from KnowledgeNodeEntity n where n.sourceKey like '%agentes%'")
    void deleteAgentConfigurationNodes();

    /**
     * Borra los nodos de un prefijo retirado. La poda del barrido solo visita los
     * subdirectorios que escanea, así que renombrar el eje deja los del nombre viejo vivos
     * y sin fichero que nadie pueda corregir: el 15 dic 2026, tras pasar {@code rol/} a
     * {@code professional-role/}, quedaron 15 nodos y 62 fragmentos suyos en el índice de
     * conceptos, más que los 57 del eje nuevo.
     */
    @Modifying
    @Transactional
    @Query("delete from KnowledgeNodeEntity n where n.sourceKey like concat(:prefix, '/%')")
    int deleteBySourceKeyPrefix(String prefix);
}
