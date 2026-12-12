package de.flotte.app.stammdaten;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VermittlerRepository extends JpaRepository<Vermittler, Long> {
    Optional<Vermittler> findByVermittlerNr(String vermittlerNr);

    /**
     * Suche in der Datenbank statt im Speicher (seit der Datenmigration rund 130.000 Vermittler).
     *
     * @param suche klein geschrieben; leer = alle
     */
    @Query("""
            select v from Vermittler v
            where :suche = '' or v.vermittlerNr like concat('%', :suche, '%')
               or lower(v.name) like concat('%', :suche, '%')""")
    Page<Vermittler> suchen(@Param("suche") String suche, Pageable seite);

    @Query("""
            select distinct v.organisationseinheit from Vermittler v
            where v.organisationseinheit is not null and v.organisationseinheit <> ''
            order by v.organisationseinheit""")
    List<String> organisationseinheiten();
}
