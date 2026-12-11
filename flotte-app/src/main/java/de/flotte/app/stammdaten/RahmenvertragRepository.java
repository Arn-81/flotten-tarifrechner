package de.flotte.app.stammdaten;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RahmenvertragRepository extends JpaRepository<Rahmenvertrag, Long> {
    Optional<Rahmenvertrag> findByRahmenpolice(String rahmenpolice);
}
