package de.flotte.app.stammdaten;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RahmenvertragRepository extends JpaRepository<Rahmenvertrag, Long> {
    Optional<Rahmenvertrag> findByRahmenpolice(String rahmenpolice);

    /**
     * Suche in der Datenbank, der Vermittler kommt in derselben Abfrage mit (sonst eine Abfrage je Vertrag).
     *
     * @param suche klein geschrieben; leer = alle
     */
    @Query(value = """
            select r from Rahmenvertrag r left join fetch r.vermittler
            where :suche = '' or r.rahmenpolice like concat('%', :suche, '%')
               or lower(r.kundeName) like concat('%', :suche, '%')""",
            countQuery = """
            select count(r) from Rahmenvertrag r
            where :suche = '' or r.rahmenpolice like concat('%', :suche, '%')
               or lower(r.kundeName) like concat('%', :suche, '%')""")
    Page<Rahmenvertrag> suchen(@Param("suche") String suche, Pageable seite);
}
