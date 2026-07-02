package br.com.crescer.backend.telemedicine.dto;

/**
 * Credenciais para o cliente entrar na sala de vídeo: URL do servidor de mídia, token de acesso
 * (curto, restrito a esta sala) e a identidade do participante.
 */
public record TelemedicineJoinResponse(
    String serverUrl, String token, String roomName, String identity) {}
