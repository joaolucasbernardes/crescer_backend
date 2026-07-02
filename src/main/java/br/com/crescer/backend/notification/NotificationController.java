package br.com.crescer.backend.notification;

import br.com.crescer.backend.notification.dto.NotificationsResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Feed de notificações do painel do médico (mensagens não lidas + teleconsultas na janela). Só a
 * equipe da clínica acessa (RN-18); o isolamento por clínica é garantido no service (P-06).
 */
@RestController
@RequestMapping("/api/v1/notifications")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO', 'SECRETARIA')")
public class NotificationController {

  private final NotificationService service;

  public NotificationController(NotificationService service) {
    this.service = service;
  }

  @GetMapping
  public NotificationsResponse current() {
    return service.current();
  }
}
