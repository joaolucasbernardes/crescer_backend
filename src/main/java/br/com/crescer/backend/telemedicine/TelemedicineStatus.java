package br.com.crescer.backend.telemedicine;

/**
 * Estado da sala de teleconsulta. A sala nasce {@code WAITING} no agendamento e só passa a {@code
 * LIVE} quando o médico entra — é o que segura o responsável na tela de espera (claude.md §8).
 */
public enum TelemedicineStatus {
  WAITING,
  LIVE,
  ENDED,
  CANCELLED
}
