package br.com.crescer.backend.guardian.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Endereço do responsável. Todos os campos são opcionais (minimização LGPD). */
public record AddressRequest(
    @Pattern(regexp = "\\d{8}", message = "O CEP deve ter 8 dígitos") String postalCode,
    @Size(max = 160) String street,
    @Size(max = 20) String number,
    @Size(max = 100) String complement,
    @Size(max = 100) String neighborhood,
    @Size(max = 100) String city,
    @Pattern(regexp = "[A-Za-z]{2}", message = "A UF deve ter 2 letras") String state) {}
