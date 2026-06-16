package br.com.crescer.backend.guardian.dto;

import br.com.crescer.backend.guardian.Relationship;
import java.time.Instant;
import java.util.UUID;

/** Vínculo responsável↔criança, com os dados do consentimento registrado. */
public record GuardianLinkResponse(
    UUID id,
    UUID guardianId,
    String guardianName,
    Relationship relationship,
    String consentTermVersion,
    Instant consentGrantedAt) {}
