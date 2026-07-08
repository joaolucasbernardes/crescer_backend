package br.com.crescer.backend.clinic;

import br.com.crescer.backend.clinic.dto.ClinicBillingProfileResponse;
import br.com.crescer.backend.clinic.dto.UpdateClinicBillingProfileRequest;
import br.com.crescer.backend.tenant.TenantContext;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Dados da clínica atual (perfil fiscal do recibo). Sempre a clínica do token (P-06). */
@Service
public class ClinicService {

  private final ClinicRepository clinics;

  public ClinicService(ClinicRepository clinics) {
    this.clinics = clinics;
  }

  @Transactional(readOnly = true)
  public ClinicBillingProfileResponse getBillingProfile() {
    return toResponse(current());
  }

  @Transactional
  public ClinicBillingProfileResponse updateBillingProfile(
      UpdateClinicBillingProfileRequest request) {
    Clinic clinic = current();
    clinic.updateBillingProfile(
        request.cnpj(),
        request.address(),
        request.phone(),
        request.issuerName(),
        request.issuerRegistration());
    return toResponse(clinic);
  }

  private Clinic current() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clínica não identificada.");
    }
    return clinics
        .findById(clinicId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Clínica não encontrada."));
  }

  private static ClinicBillingProfileResponse toResponse(Clinic clinic) {
    return new ClinicBillingProfileResponse(
        clinic.getName(),
        clinic.getCnpj(),
        clinic.getAddress(),
        clinic.getPhone(),
        clinic.getReceiptIssuerName(),
        clinic.getReceiptIssuerRegistration());
  }
}
