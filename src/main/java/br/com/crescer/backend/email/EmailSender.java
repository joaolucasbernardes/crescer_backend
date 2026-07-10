package br.com.crescer.backend.email;

/**
 * Envio de e-mail transacional (redefinição de senha, avisos). Abstrai o provedor: em dev os
 * e-mails são registrados no log (sem SMTP); em prod saem por SMTP real. O envio é sempre disparado
 * fora do ciclo da requisição (Seção 11) — ver quem chama.
 */
public interface EmailSender {

  void send(String to, String subject, String body);
}
