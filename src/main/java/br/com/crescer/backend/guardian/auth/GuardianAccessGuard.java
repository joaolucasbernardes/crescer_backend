package br.com.crescer.backend.guardian.auth;

import br.com.crescer.backend.guardian.GuardianPatientLink;
import br.com.crescer.backend.guardian.GuardianPatientLinkRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Autorização por vínculo do responsável (P-06/RN-16): o responsável só enxerga a(s) criança(s) a
 * que está vinculado — não a clínica inteira. É a superfície mais sensível a IDOR do sistema, então
 * a checagem é explícita e centralizada aqui. O token do responsável não carrega {@code clinic_id},
 * então o filtro de tenant do Hibernate fica inativo: o escopo <b>é</b> o vínculo, não a clínica.
 */
@Component
public class GuardianAccessGuard {

  private final GuardianAccountRepository accounts;
  private final GuardianPatientLinkRepository links;

  public GuardianAccessGuard(
      GuardianAccountRepository accounts, GuardianPatientLinkRepository links) {
    this.accounts = accounts;
    this.links = links;
  }

  /**
   * Responsável (guardian) por trás da conta autenticada; 403 se a conta sumiu ou foi desativada.
   */
  @Transactional(readOnly = true)
  public UUID guardianIdFor(UUID accountId) {
    return accounts
        .findGuardianIdByEnabledAccount(accountId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Conta sem acesso."));
  }

  /**
   * Exige o vínculo e devolve o id do responsável — a chave para atribuir a autoria de uma escrita
   * (ex.: mensagem). Sem vínculo, devolve <b>404</b> (não 403): não revelar sequer que a criança
   * existe em outro escopo é o que fecha o IDOR (P-06/RN-16).
   */
  @Transactional(readOnly = true)
  public UUID requireLinkedGuardian(UUID accountId, UUID patientId) {
    UUID guardianId = guardianIdFor(accountId);
    if (!links.existsByPatientIdAndGuardianId(patientId, guardianId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Criança não encontrada.");
    }
    return guardianId;
  }

  /** Igual a {@link #requireLinkedGuardian}, quando só a checagem de acesso importa (leitura). */
  @Transactional(readOnly = true)
  public void requireLinkedPatient(UUID accountId, UUID patientId) {
    requireLinkedGuardian(accountId, patientId);
  }

  /** Vínculos (com a criança carregada) do responsável — base da tela inicial do app. */
  @Transactional(readOnly = true)
  public List<GuardianPatientLink> linkedChildren(UUID accountId) {
    return links.findByGuardian(guardianIdFor(accountId));
  }
}
