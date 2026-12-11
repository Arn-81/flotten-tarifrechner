package de.flotte.app.plattform;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditRepository extends JpaRepository<AuditEintrag, Long> {
    List<AuditEintrag> findByObjektTypAndObjektIdOrderByIdAsc(String objektTyp, Long objektId);
}
