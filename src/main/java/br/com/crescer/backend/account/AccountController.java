package br.com.crescer.backend.account;

import br.com.crescer.backend.auth.password.PasswordService;
import br.com.crescer.backend.auth.password.dto.ChangePasswordRequest;
import br.com.crescer.backend.security.CurrentActor;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Ações da própria conta do usuário autenticado. Trocar a senha exige a senha atual e derruba as
 * demais sessões (o id vem do JWT, então só se altera a própria conta — sem IDOR).
 */
@RestController
@RequestMapping("/api/v1/account")
public class AccountController {

  private final PasswordService passwordService;

  public AccountController(PasswordService passwordService) {
    this.passwordService = passwordService;
  }

  @PutMapping("/password")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void changePassword(@Valid @RequestBody ChangePasswordRequest request) {
    var userId =
        CurrentActor.id().orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    passwordService.change(userId, request.currentPassword(), request.newPassword());
  }
}
