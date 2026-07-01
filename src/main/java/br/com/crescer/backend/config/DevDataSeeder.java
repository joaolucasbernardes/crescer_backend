package br.com.crescer.backend.config;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.user.Role;
import br.com.crescer.backend.user.User;
import br.com.crescer.backend.user.UserRepository;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.EnumSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cria, em ambiente de desenvolvimento, uma clínica e um admin inicial quando o banco está vazio —
 * para conseguir autenticar localmente. Nunca roda em produção (perfil dev apenas). Roda antes do
 * seeder do catálogo de vacinas (a clínica precisa existir primeiro).
 */
@Component
@Profile("dev")
@Order(1)
public class DevDataSeeder implements ApplicationRunner {

  private static final Logger LOG = LoggerFactory.getLogger(DevDataSeeder.class);
  private static final SecureRandom RANDOM = new SecureRandom();

  private final ClinicRepository clinics;
  private final UserRepository users;
  private final PasswordEncoder passwordEncoder;
  private final String adminEmail;
  private final String adminPassword;
  private final String clinicName;

  public DevDataSeeder(
      ClinicRepository clinics,
      UserRepository users,
      PasswordEncoder passwordEncoder,
      @Value("${crescer.seed.admin-email}") String adminEmail,
      @Value("${crescer.seed.admin-password:}") String adminPassword,
      @Value("${crescer.seed.clinic-name}") String clinicName) {
    this.clinics = clinics;
    this.users = users;
    this.passwordEncoder = passwordEncoder;
    this.adminEmail = adminEmail;
    this.adminPassword = adminPassword;
    this.clinicName = clinicName;
  }

  @Override
  @Transactional
  public void run(ApplicationArguments args) {
    if (users.count() > 0) {
      return;
    }

    String password = adminPassword.isBlank() ? randomPassword() : adminPassword;

    Clinic clinic = clinics.save(new Clinic(clinicName));
    // O dono do consultório é o próprio pediatra: administra a clínica (ADMIN) e atende
    // (MEDICO). Sem o papel clínico ele não conseguiria calcular dose, prescrever ou evoluir.
    users.save(
        new User(
            clinic,
            "Administrador",
            adminEmail,
            passwordEncoder.encode(password),
            EnumSet.of(Role.ADMIN, Role.MEDICO)));

    if (adminPassword.isBlank()) {
      LOG.warn(
          "Seed dev: admin {} criado com senha gerada: {} (defina CRESCER_SEED_ADMIN_PASSWORD)",
          adminEmail,
          password);
    } else {
      LOG.info("Seed dev: admin {} criado.", adminEmail);
    }
  }

  private static String randomPassword() {
    byte[] bytes = new byte[12];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }
}
