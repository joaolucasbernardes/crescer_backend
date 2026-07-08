package br.com.crescer.backend.clinic;

import br.com.crescer.backend.clinic.dto.ClinicBillingProfileResponse;
import br.com.crescer.backend.clinic.dto.UpdateClinicBillingProfileRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Dados da clínica atual. A equipe lê (o recibo usa esses dados); só o ADMIN edita o perfil fiscal
 * (RN-18). Sempre escopado à clínica do token (P-06).
 */
@RestController
@RequestMapping("/api/v1/clinic")
public class ClinicController {

  private final ClinicService service;

  public ClinicController(ClinicService service) {
    this.service = service;
  }

  @GetMapping("/billing-profile")
  @PreAuthorize("hasAnyRole('ADMIN', 'MEDICO', 'SECRETARIA')")
  public ClinicBillingProfileResponse getBillingProfile() {
    return service.getBillingProfile();
  }

  @PutMapping("/billing-profile")
  @PreAuthorize("hasRole('ADMIN')")
  public ClinicBillingProfileResponse updateBillingProfile(
      @Valid @RequestBody UpdateClinicBillingProfileRequest request) {
    return service.updateBillingProfile(request);
  }
}
