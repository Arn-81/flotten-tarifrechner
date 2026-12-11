package de.flotte.app.sanierung;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface HistorieRepository extends JpaRepository<Historie, Long> {
    List<Historie> findByMassnahmeIdOrderByIdAsc(Long massnahmeId);
}
