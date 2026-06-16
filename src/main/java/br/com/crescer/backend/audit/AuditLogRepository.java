package br.com.crescer.backend.audit;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {

  /** Última entrada da cadeia, para encadear o hash da próxima. */
  Optional<AuditLog> findTopByOrderBySeqDesc();
}
