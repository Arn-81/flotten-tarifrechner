package de.flotte.app.angebot;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StatusEintragRepository extends JpaRepository<StatusEintrag, Long> {
    List<StatusEintrag> findByAnfrageIdOrderByIdAsc(Long anfrageId);
}
