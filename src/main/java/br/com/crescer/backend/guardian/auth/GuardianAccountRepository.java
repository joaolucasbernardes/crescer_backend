package br.com.crescer.backend.guardian.auth;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GuardianAccountRepository extends JpaRepository<GuardianAccount, UUID> {

  /** Busca a conta pela identidade global de login (e-mail). Não é escopada por clínica. */
  Optional<GuardianAccount> findByEmail(String email);

  boolean existsByEmail(String email);
}
