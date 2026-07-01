package br.com.crescer.backend.guardian.auth;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GuardianAccountRepository extends JpaRepository<GuardianAccount, UUID> {

  /** Busca a conta pela identidade global de login (e-mail). Não é escopada por clínica. */
  Optional<GuardianAccount> findByEmail(String email);

  boolean existsByEmail(String email);

  /**
   * Id do responsável (guardian) por trás de uma conta habilitada — base da autorização por
   * vínculo. Lê só a FK {@code guardian_id} (sem join), e exige a conta ativa (falha fechada).
   */
  @Query("select a.guardian.id from GuardianAccount a where a.id = :accountId and a.enabled = true")
  Optional<UUID> findGuardianIdByEnabledAccount(@Param("accountId") UUID accountId);
}
