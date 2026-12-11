package de.flotte.app.sanierung;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface HostauftragRepository extends JpaRepository<Hostauftrag, Long> {
    Optional<Hostauftrag> findByVorgangGuid(String guid);

    List<Hostauftrag> findByMassnahmeIdOrderByIdAsc(Long massnahmeId);

    List<Hostauftrag> findByStatusOrderByIdDesc(Hostauftrag.Status status);

    List<Hostauftrag> findTop200ByOrderByIdDesc();
}
