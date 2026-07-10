package br.com.crescer.backend.admin;

import br.com.crescer.backend.admin.dto.AdminUserResponse;
import br.com.crescer.backend.admin.dto.CreateUserRequest;
import br.com.crescer.backend.admin.dto.SetUserActiveRequest;
import br.com.crescer.backend.admin.dto.UpdateUserRolesRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Painel administrativo de usuários. Restrito ao ADMIN (poder de gestão da clínica): criar,
 * ativar/desativar, ajustar papéis e reiniciar o MFA. Tudo escopado pela clínica do tenant.
 */
@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

  private final AdminUserService service;

  public AdminUserController(AdminUserService service) {
    this.service = service;
  }

  @GetMapping
  public List<AdminUserResponse> list() {
    return service.list();
  }

  @PostMapping
  public ResponseEntity<AdminUserResponse> create(@Valid @RequestBody CreateUserRequest request) {
    AdminUserResponse created = service.create(request);
    return ResponseEntity.created(URI.create("/api/v1/admin/users/" + created.id())).body(created);
  }

  @PutMapping("/{id}/active")
  public AdminUserResponse setActive(
      @PathVariable UUID id, @Valid @RequestBody SetUserActiveRequest request) {
    return service.setActive(id, request.active());
  }

  @PutMapping("/{id}/roles")
  public AdminUserResponse setRoles(
      @PathVariable UUID id, @Valid @RequestBody UpdateUserRolesRequest request) {
    return service.setRoles(id, request.roles());
  }

  @PostMapping("/{id}/mfa-reset")
  public AdminUserResponse resetMfa(@PathVariable UUID id) {
    return service.resetMfa(id);
  }

  /** Envia ao usuário o link de redefinição de senha por e-mail (o admin não define a senha). */
  @PostMapping("/{id}/password-reset")
  @ResponseStatus(HttpStatus.ACCEPTED)
  public void requestPasswordReset(@PathVariable UUID id) {
    service.requestPasswordReset(id);
  }
}
