package br.com.crescer.backend.billing;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Recibos da clínica. O filtro de tenant limita toda consulta à clínica atual (P-06). */
public interface ReceiptRepository extends JpaRepository<Receipt, UUID> {

  /** Busca por id via JPQL (respeita o filtro de tenant; recibo de outra clínica vira 404). */
  @Query("select r from Receipt r where r.id = :id")
  Optional<Receipt> findScopedById(@Param("id") UUID id);

  /** Recibo de uma cobrança, se emitido. */
  @Query("select r from Receipt r where r.charge.id = :chargeId")
  Optional<Receipt> findByChargeId(@Param("chargeId") UUID chargeId);

  /** Recibos de um conjunto de cobranças — anexa o nº do recibo às listagens sem N+1. */
  @Query("select r from Receipt r where r.charge.id in :chargeIds")
  List<Receipt> findByChargeIds(@Param("chargeIds") Collection<UUID> chargeIds);
}
