package de.flotte.app.stammdaten;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface WertRepository extends JpaRepository<Wert, Long> {
    List<Wert> findByTypOrderBySortierungAscWertAsc(String typ);

    Optional<Wert> findByTypAndWert(String typ, String wert);
}
