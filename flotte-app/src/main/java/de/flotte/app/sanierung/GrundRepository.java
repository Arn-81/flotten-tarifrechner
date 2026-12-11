package de.flotte.app.sanierung;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GrundRepository extends JpaRepository<Grund, Long> {
    List<Grund> findByJahrOrderByAktionstypAscBereichAscNeinAscSortierungAscTextAsc(int jahr);

    List<Grund> findByJahrAndAktionstyp(int jahr, Aktionstyp aktionstyp);

    boolean existsByJahr(int jahr);
}
