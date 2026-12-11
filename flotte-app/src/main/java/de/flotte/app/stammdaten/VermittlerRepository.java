package de.flotte.app.stammdaten;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface VermittlerRepository extends JpaRepository<Vermittler, Long> {
    Optional<Vermittler> findByVermittlerNr(String vermittlerNr);
}
