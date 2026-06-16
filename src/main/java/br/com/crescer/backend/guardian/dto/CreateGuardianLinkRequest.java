package br.com.crescer.backend.guardian.dto;

import br.com.crescer.backend.guardian.Relationship;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Cria o vínculo de um responsável com a criança, registrando o consentimento LGPD (RN-14). A
 * versão do termo aceito é obrigatória; a data é registrada no servidor.
 */
public record CreateGuardianLinkRequest(
    @NotNull UUID guardianId,
    @NotNull Relationship relationship,
    @NotBlank @Size(max = 40) String consentTermVersion) {}
