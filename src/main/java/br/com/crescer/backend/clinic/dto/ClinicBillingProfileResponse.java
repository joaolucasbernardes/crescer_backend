package br.com.crescer.backend.clinic.dto;

/** Dados da clínica usados no recibo (nome é obrigatório; o resto é opcional). */
public record ClinicBillingProfileResponse(
    String name,
    String cnpj,
    String address,
    String phone,
    String issuerName,
    String issuerRegistration) {}
