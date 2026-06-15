package br.com.crescer.backend.security;

import br.com.crescer.backend.user.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Carrega o usuário pelo e-mail para o Spring Security autenticar. */
@Service
public class DomainUserDetailsService implements UserDetailsService {

  private final UserRepository users;

  public DomainUserDetailsService(UserRepository users) {
    this.users = users;
  }

  @Override
  @Transactional(readOnly = true)
  public UserDetails loadUserByUsername(String email) {
    return users
        .findByEmail(email)
        .map(SecurityUser::new)
        // Mensagem genérica: não revelar se o e-mail existe (P-07).
        .orElseThrow(() -> new UsernameNotFoundException("Credenciais inválidas"));
  }
}
