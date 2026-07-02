package br.com.crescer.backend.guardian.telemedicine.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Entrada do responsável na teleconsulta. Exige a versão do TCLE aceito — o consentimento é
 * registrado antes do primeiro acesso (LGPD/§8).
 */
public record GuardianJoinRequest(@NotBlank @Size(max = 40) String consentTermVersion) {}
