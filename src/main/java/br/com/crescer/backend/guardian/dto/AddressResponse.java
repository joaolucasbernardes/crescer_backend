package br.com.crescer.backend.guardian.dto;

/** Endereço do responsável na resposta da API. */
public record AddressResponse(
    String postalCode,
    String street,
    String number,
    String complement,
    String neighborhood,
    String city,
    String state) {}
