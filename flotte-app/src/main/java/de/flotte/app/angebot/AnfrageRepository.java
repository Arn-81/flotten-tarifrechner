package de.flotte.app.angebot;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AnfrageRepository extends JpaRepository<Anfrage, Long> {
    List<Anfrage> findByRahmenpolice(String rahmenpolice);

    List<Anfrage> findAllByOrderByEingangsdatumDescIdDesc();
}
