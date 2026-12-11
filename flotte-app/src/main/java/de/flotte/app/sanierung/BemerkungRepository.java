package de.flotte.app.sanierung;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BemerkungRepository extends JpaRepository<Bemerkung, Long> {
    List<Bemerkung> findByMassnahmeIdOrderByIdDesc(Long massnahmeId);
}
