package de.flotte.app.dokumente;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DokumentRepository extends JpaRepository<Dokument, Long> {
    List<Dokument> findByAnfrageIdOrderByIdDesc(Long anfrageId);
}
