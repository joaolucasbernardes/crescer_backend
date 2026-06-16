package br.com.crescer.backend.audit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Grava entradas no log de auditoria, encadeando o hash da anterior (A08). O encadeamento é
 * serializado por um lock + transação própria, de modo que o {@code prev_hash} lido já esteja
 * persistido antes da próxima entrada. Em cenário multi-instância, este lock precisaria virar
 * coordenação distribuída (ou o cálculo migrar para o banco) — anotado como evolução futura.
 */
@Service
public class AuditService {

  private final AuditLogRepository repository;
  private final TransactionTemplate transactionTemplate;
  private final Object chainLock = new Object();

  public AuditService(
      AuditLogRepository repository, PlatformTransactionManager transactionManager) {
    this.repository = repository;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
  }

  public void record(AuditEntry entry) {
    synchronized (chainLock) {
      transactionTemplate.executeWithoutResult(
          status -> {
            String prevHash =
                repository
                    .findTopByOrderBySeqDesc()
                    .map(AuditLog::getEntryHash)
                    .orElse(AuditHash.GENESIS);
            String entryHash = AuditHash.compute(prevHash, entry);
            repository.save(AuditLog.of(entry, prevHash, entryHash));
          });
    }
  }
}
