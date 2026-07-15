package br.com.crescer.backend.guardian.push.dto;

/** Chave pública VAPID que o navegador usa ao se inscrever ({@code applicationServerKey}). */
public record PushPublicKeyResponse(String publicKey) {}
