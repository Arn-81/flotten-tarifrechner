package de.flotte.app.sanierung;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MassnahmeRepository extends JpaRepository<Massnahme, Long> {
    List<Massnahme> findByJahrOrderByIdAsc(int jahr);

    List<Massnahme> findByJahrAndRahmenvertragIdAndZusaetzlichFalse(int jahr, Long rahmenvertragId);

    List<Massnahme> findByJahrAndRahmenvertragIdOrderByIdAsc(int jahr, Long rahmenvertragId);

    List<Massnahme> findByStatus(MassnahmeStatus status);

    Optional<Massnahme> findByRueckmeldeToken(String token);
}
