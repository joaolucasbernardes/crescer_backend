package br.com.crescer.backend.auth.password;

import br.com.crescer.backend.email.EmailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Compõe e envia o e-mail de redefinição de senha, fora do ciclo da requisição ({@code @Async},
 * Seção 11): o endpoint responde na hora e não trava se o SMTP estiver lento. Recebe o token já
 * gerado — nunca toca no banco — então roda bem sem tenant na thread do pool.
 */
@Component
public class PasswordResetMailer {

  private final EmailSender email;
  private final PasswordResetProperties props;

  public PasswordResetMailer(EmailSender email, PasswordResetProperties props) {
    this.email = email;
    this.props = props;
  }

  @Async
  public void sendResetLink(String recipientEmail, String token) {
    String link = props.getLinkBase() + "?token=" + token;
    long minutes = props.getTokenTtl().toMinutes();
    String body =
        "Recebemos um pedido para redefinir a sua senha no Crescer.\n\n"
            + "Abra o link abaixo para escolher uma nova senha:\n"
            + link
            + "\n\n"
            + "O link vale por "
            + minutes
            + " minutos e só pode ser usado uma vez. Se não foi você quem pediu, "
            + "ignore este e-mail — a sua senha atual continua valendo.\n";
    email.send(recipientEmail, "Redefinição de senha — Crescer", body);
  }
}
