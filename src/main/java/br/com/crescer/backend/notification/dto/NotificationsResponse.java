package br.com.crescer.backend.notification.dto;

import java.util.List;

/**
 * Notificações do painel do médico numa leitura só: mensagens do responsável ainda não lidas e
 * teleconsultas na janela de entrada. Tudo escopado pela clínica do usuário (P-06).
 */
public record NotificationsResponse(
    List<UnreadMessageNotification> unreadMessages,
    List<TelemedicineNotification> telemedicineToday) {}
