package br.com.crescer.backend.push;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

/** Inscrições de Web Push, sempre consultadas pelo responsável dono (P-06). */
public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, UUID> {

  Optional<PushSubscription> findByEndpoint(String endpoint);

  Optional<PushSubscription> findByEndpointAndGuardianId(String endpoint, UUID guardianId);

  List<PushSubscription> findByGuardianId(UUID guardianId);

  boolean existsByGuardianId(UUID guardianId);

  /** Remove a inscrição que o serviço de push declarou morta (404/410 no envio). */
  @Transactional
  void deleteByEndpoint(String endpoint);
}
