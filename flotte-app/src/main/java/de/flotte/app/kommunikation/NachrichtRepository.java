package de.flotte.app.kommunikation;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface NachrichtRepository extends JpaRepository<Nachricht, Long> {
    List<Nachricht> findByAnfrageIdOrderByIdDesc(Long anfrageId);
}
