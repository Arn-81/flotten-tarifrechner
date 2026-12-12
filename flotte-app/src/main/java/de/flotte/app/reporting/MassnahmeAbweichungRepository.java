package de.flotte.app.reporting;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MassnahmeAbweichungRepository extends JpaRepository<MassnahmeAbweichung, Long> {
    List<MassnahmeAbweichung> findByMassnahmeIdOrderByIdAsc(Long massnahmeId);

    List<MassnahmeAbweichung> findByMassnahmeIdIn(Collection<Long> ids);
}
