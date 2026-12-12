package de.flotte.app.reporting;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MassnahmeBudgetRepository extends JpaRepository<MassnahmeBudget, Long> {
    List<MassnahmeBudget> findByMassnahmeIdOrderByIdAsc(Long massnahmeId);

    List<MassnahmeBudget> findByMassnahmeIdIn(Collection<Long> ids);
}
