package br.com.crescer.backend.message.dto;

/** Total de mensagens não lidas de uma conversa, para o indicador (badge) de cada app. */
public record UnreadCountResponse(long count) {}
