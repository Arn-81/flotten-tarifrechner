package de.flotte.app.sanierung;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AktionsrundeRepository extends JpaRepository<Aktionsrunde, Long> {
    Optional<Aktionsrunde> findByJahr(int jahr);
}
