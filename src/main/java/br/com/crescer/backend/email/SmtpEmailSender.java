package br.com.crescer.backend.email;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Remetente de produção via SMTP. Exige {@code spring.mail.*} configurado no ambiente (host,
 * credenciais) — sem isso o contexto nem sobe, o que é proposital: em produção o e-mail não pode
 * cair silenciosamente. O remetente ({@code crescer.mail.from}) vem do ambiente (P-04).
 */
@Component
@Profile("prod")
public class SmtpEmailSender implements EmailSender {

  private final JavaMailSender mailSender;
  private final String from;

  public SmtpEmailSender(
      JavaMailSender mailSender,
      @Value("${crescer.mail.from:nao-responda@crescer.app}") String from) {
    this.mailSender = mailSender;
    this.from = from;
  }

  @Override
  public void send(String to, String subject, String body) {
    SimpleMailMessage message = new SimpleMailMessage();
    message.setFrom(from);
    message.setTo(to);
    message.setSubject(subject);
    message.setText(body);
    mailSender.send(message);
  }
}
