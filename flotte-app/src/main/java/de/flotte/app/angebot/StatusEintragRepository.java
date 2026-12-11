package de.flotte.app.angebot;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface StatusEintragRepository extends JpaRepository<StatusEintrag, Long> {
    List<StatusEintrag> findByAnfrageIdOrderByIdAsc(Long anfrageId);

    /** Je Anfrage der Zeitpunkt des letzten Statuswechsels: Paare (anfrageId, zeitpunkt). */
    @Query("select h.anfrageId, max(h.zeitpunkt) from StatusEintrag h group by h.anfrageId")
    List<Object[]> letzteWechsel();
}
