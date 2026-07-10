package br.com.crescer.backend.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Remetente de desenvolvimento: não há SMTP, então o e-mail (inclusive o link de redefinição) é
 * registrado no log para que o fluxo seja testável localmente. Nunca em produção (perfil {@code
 * !prod}) — lá vale o {@link SmtpEmailSender}, para não expor conteúdo sensível em log.
 */
@Component
@Profile("!prod")
public class LoggingEmailSender implements EmailSender {

  private static final Logger LOG = LoggerFactory.getLogger(LoggingEmailSender.class);

  @Override
  public void send(String to, String subject, String body) {
    LOG.info("E-mail (dev) para {} — assunto \"{}\":\n{}", to, subject, body);
  }
}
