package de.flotte.app.reporting;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface VertriebsbudgetRepository extends JpaRepository<Vertriebsbudget, Long> {
    List<Vertriebsbudget> findByJahrOrderByArtAscOrganisationseinheitAscVertriebswegAsc(int jahr);
}
