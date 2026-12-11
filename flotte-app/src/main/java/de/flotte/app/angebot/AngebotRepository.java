package de.flotte.app.angebot;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AngebotRepository extends JpaRepository<Angebot, Long> {
    List<Angebot> findByAnfrageIdOrderByNummerAsc(Long anfrageId);
}
