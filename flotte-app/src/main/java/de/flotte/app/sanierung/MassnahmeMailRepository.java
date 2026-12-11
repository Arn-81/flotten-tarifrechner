package de.flotte.app.sanierung;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MassnahmeMailRepository extends JpaRepository<MassnahmeMail, Long> {
    List<MassnahmeMail> findByMassnahmeIdOrderByIdAsc(Long massnahmeId);

    List<MassnahmeMail> findByMassnahmeIdIn(Collection<Long> ids);
}
