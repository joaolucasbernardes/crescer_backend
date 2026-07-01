package br.com.crescer.backend.vaccine.catalog;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.vaccine.ScheduledDose;
import br.com.crescer.backend.vaccine.VaccineSchedule;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Em desenvolvimento, popula o catálogo de cada clínica que ainda não tem nenhuma vacina, a partir
 * do calendário PNI (mesma fonte do CSV). Idempotente: só semeia catálogos vazios. Roda depois do
 * {@code DevDataSeeder} (a clínica precisa existir).
 */
@Component
@Profile("dev")
@Order(2)
public class VaccineCatalogSeeder implements ApplicationRunner {

  private static final Logger LOG = LoggerFactory.getLogger(VaccineCatalogSeeder.class);

  private final ClinicRepository clinics;
  private final VaccineCatalogRepository catalog;
  private final VaccineSchedule schedule;

  public VaccineCatalogSeeder(
      ClinicRepository clinics, VaccineCatalogRepository catalog, VaccineSchedule schedule) {
    this.clinics = clinics;
    this.catalog = catalog;
    this.schedule = schedule;
  }

  @Override
  @Transactional
  public void run(ApplicationArguments args) {
    // Vacinas distintas do calendário (código -> nome), preservando a ordem de leitura.
    Map<String, String> vaccines = new LinkedHashMap<>();
    for (ScheduledDose dose : schedule.doses()) {
      vaccines.putIfAbsent(dose.vaccineCode(), dose.vaccineName());
    }
    if (vaccines.isEmpty()) {
      return;
    }

    int seeded = 0;
    for (Clinic clinic : clinics.findAll()) {
      if (catalog.countForClinic(clinic.getId()) > 0) {
        continue; // a clínica já mantém o próprio catálogo
      }
      for (Map.Entry<String, String> v : vaccines.entrySet()) {
        catalog.save(new VaccineCatalogEntry(clinic, v.getKey(), v.getValue(), null));
        seeded++;
      }
    }
    if (seeded > 0) {
      LOG.info("Seed dev: catálogo de vacinas populado com {} itens", seeded);
    }
  }
}
