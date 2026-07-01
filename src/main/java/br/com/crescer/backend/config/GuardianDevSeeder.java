package br.com.crescer.backend.config;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.guardian.GuardianPatientLink;
import br.com.crescer.backend.guardian.GuardianPatientLinkRepository;
import br.com.crescer.backend.guardian.GuardianRepository;
import br.com.crescer.backend.guardian.Relationship;
import br.com.crescer.backend.guardian.auth.GuardianAccount;
import br.com.crescer.backend.guardian.auth.GuardianAccountRepository;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.Optional;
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
 * Em desenvolvimento, cria uma criança demo, um responsável e a conta de acesso do app da família
 * (com vínculo e consentimento) quando ainda não há nenhuma conta de responsável — para exercitar o
 * login e a caderneta localmente. Nunca roda em produção. Depende da clínica do {@link
 * DevDataSeeder} (por isso a ordem posterior).
 */
@Component
@Profile("dev")
@Order(3)
public class GuardianDevSeeder implements ApplicationRunner {

  private static final Logger LOG = LoggerFactory.getLogger(GuardianDevSeeder.class);
  private static final SecureRandom RANDOM = new SecureRandom();

  private final ClinicRepository clinics;
  private final PatientRepository patients;
  private final GuardianRepository guardians;
  private final GuardianPatientLinkRepository links;
  private final GuardianAccountRepository accounts;
  private final PasswordEncoder passwordEncoder;
  private final String guardianEmail;
  private final String guardianPassword;
  private final String childName;

  public GuardianDevSeeder(
      ClinicRepository clinics,
      PatientRepository patients,
      GuardianRepository guardians,
      GuardianPatientLinkRepository links,
      GuardianAccountRepository accounts,
      PasswordEncoder passwordEncoder,
      @Value("${crescer.seed.guardian-email}") String guardianEmail,
      @Value("${crescer.seed.guardian-password:}") String guardianPassword,
      @Value("${crescer.seed.child-name}") String childName) {
    this.clinics = clinics;
    this.patients = patients;
    this.guardians = guardians;
    this.links = links;
    this.accounts = accounts;
    this.passwordEncoder = passwordEncoder;
    this.guardianEmail = guardianEmail;
    this.guardianPassword = guardianPassword;
    this.childName = childName;
  }

  @Override
  @Transactional
  public void run(ApplicationArguments args) {
    if (accounts.count() > 0) {
      return;
    }
    Optional<Clinic> clinic = clinics.findAll().stream().findFirst();
    if (clinic.isEmpty()) {
      return;
    }

    String password = guardianPassword.isBlank() ? randomPassword() : guardianPassword;

    Patient child =
        patients.save(
            new Patient(
                clinic.get(), childName, LocalDate.now().minusYears(1), BiologicalSex.FEMALE));
    Guardian guardian =
        guardians.save(
            new Guardian(clinic.get(), "Responsável Demonstração", null, guardianEmail, null));
    links.save(
        new GuardianPatientLink(
            clinic.get(), guardian, child, Relationship.MOTHER, "termo-v1", Instant.now()));
    accounts.save(new GuardianAccount(guardian, guardianEmail, passwordEncoder.encode(password)));

    if (guardianPassword.isBlank()) {
      LOG.warn(
          "Seed dev: responsável {} criado com senha gerada: {} (defina CRESCER_SEED_GUARDIAN_PASSWORD)",
          guardianEmail,
          password);
    } else {
      LOG.info("Seed dev: responsável {} criado.", guardianEmail);
    }
  }

  private static String randomPassword() {
    byte[] bytes = new byte[12];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }
}
