package br.com.crescer.backend.clinic.dto;

import jakarta.validation.constraints.Size;

/** Edição dos dados fiscais da clínica que aparecem no cabeçalho do recibo. */
public record UpdateClinicBillingProfileRequest(
    @Size(max = 18) String cnpj,
    @Size(max = 300) String address,
    @Size(max = 20) String phone,
    @Size(max = 160) String issuerName,
    @Size(max = 60) String issuerRegistration) {}
