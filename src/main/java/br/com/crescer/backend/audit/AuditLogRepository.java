package br.com.crescer.backend.audit;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {

  /** Última entrada da cadeia, para encadear o hash da próxima. */
  Optional<AuditLog> findTopByOrderBySeqDesc();

  /** Trilha de auditoria da clínica, da mais recente para a mais antiga (visão administrativa). */
  Page<AuditLog> findByClinicIdOrderBySeqDesc(UUID clinicId, Pageable pageable);
}
