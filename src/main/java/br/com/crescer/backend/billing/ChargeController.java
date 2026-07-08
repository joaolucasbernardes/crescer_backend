package br.com.crescer.backend.billing;

import br.com.crescer.backend.billing.dto.BillingSummaryResponse;
import br.com.crescer.backend.billing.dto.ChargeResponse;
import br.com.crescer.backend.billing.dto.CreateChargeRequest;
import br.com.crescer.backend.billing.dto.RegisterPaymentRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Contas a receber e painel do Financeiro. A equipe registra pagamentos; estornar uma cobrança paga
 * é ação exclusiva do ADMIN (RN-18). Isolado por clínica (P-06).
 */
@RestController
@RequestMapping("/api/v1/billing")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO', 'SECRETARIA')")
public class ChargeController {

  private final ChargeService service;

  public ChargeController(ChargeService service) {
    this.service = service;
  }

  @GetMapping("/charges")
  public List<ChargeResponse> list(
      @RequestParam(required = false) ChargeStatus status,
      @RequestParam(required = false) UUID patientId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          Instant from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          Instant to) {
    return service.list(status, patientId, from, to);
  }

  @PostMapping("/charges")
  public ResponseEntity<ChargeResponse> create(
      @Valid @RequestBody CreateChargeRequest request, @AuthenticationPrincipal Jwt jwt) {
    ChargeResponse created = service.create(request, UUID.fromString(jwt.getSubject()));
    return ResponseEntity.created(URI.create("/api/v1/billing/charges/" + created.id()))
        .body(created);
  }

  @PostMapping("/charges/{id}/pay")
  public ChargeResponse pay(
      @PathVariable UUID id,
      @Valid @RequestBody RegisterPaymentRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    return service.pay(id, request, UUID.fromString(jwt.getSubject()));
  }

  @PostMapping("/charges/{id}/cancel")
  public ChargeResponse cancel(@PathVariable UUID id) {
    return service.cancel(id);
  }

  @PostMapping("/charges/{id}/reverse")
  @PreAuthorize("hasRole('ADMIN')")
  public ChargeResponse reverse(@PathVariable UUID id) {
    return service.reverse(id);
  }

  @GetMapping("/summary")
  public BillingSummaryResponse summary(
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
    return service.summary(from, to);
  }
}
