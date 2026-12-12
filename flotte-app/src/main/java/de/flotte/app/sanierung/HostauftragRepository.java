package de.flotte.app.sanierung;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface HostauftragRepository extends JpaRepository<Hostauftrag, Long> {
    Optional<Hostauftrag> findByVorgangGuid(String guid);

    List<Hostauftrag> findByMassnahmeIdOrderByIdAsc(Long massnahmeId);

    /** Alle Hostauftraege zu Massnahmen eines Status in einer Abfrage (statt einzeln je Massnahme). */
    @Query("select h from Hostauftrag h where h.massnahmeId in "
            + "(select m.id from Massnahme m where m.status = :status) order by h.id")
    List<Hostauftrag> findFuerMassnahmenMitStatus(MassnahmeStatus status);

    List<Hostauftrag> findByStatusOrderByIdDesc(Hostauftrag.Status status);

    List<Hostauftrag> findTop200ByOrderByIdDesc();
}
