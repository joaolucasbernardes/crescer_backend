package br.com.crescer.backend.billing;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReceiptCounterRepository extends JpaRepository<ReceiptCounter, UUID> {

  /** Busca o contador da clínica com trava de escrita, para incrementar sem corrida. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select rc from ReceiptCounter rc where rc.clinicId = :clinicId")
  Optional<ReceiptCounter> findByClinicIdForUpdate(@Param("clinicId") UUID clinicId);
}
