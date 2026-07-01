package br.com.crescer.backend.vaccine.catalog;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.tenant.TenantContext;
import br.com.crescer.backend.vaccine.catalog.dto.CreateVaccineCatalogRequest;
import br.com.crescer.backend.vaccine.catalog.dto.UpdateVaccineCatalogRequest;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Cadastro de vacinas: o código é único por clínica, no cadastro e na edição. */
@ExtendWith(MockitoExtension.class)
class VaccineCatalogServiceTest {

  @Mock private VaccineCatalogRepository catalog;
  @Mock private ClinicRepository clinics;
  @Mock private VaccineCatalogMapper mapper;
  @InjectMocks private VaccineCatalogService service;

  private static final UUID ID = UUID.randomUUID();

  @Test
  void createRejectsDuplicateCode() {
    when(catalog.existsByCodeScoped("BCG")).thenReturn(true);

    assertConflict(() -> service.create(new CreateVaccineCatalogRequest("BCG", "BCG", null)));
  }

  @Test
  void createPersistsNewEntry() {
    TenantContext.setClinicId(UUID.randomUUID());
    try {
      when(catalog.existsByCodeScoped("FA")).thenReturn(false);
      when(clinics.getReferenceById(any())).thenReturn(new Clinic("Clínica"));
      when(catalog.save(any())).thenAnswer(inv -> inv.getArgument(0));

      service.create(new CreateVaccineCatalogRequest("FA", "Febre amarela", "Bio-Manguinhos"));

      verify(catalog).save(any(VaccineCatalogEntry.class));
    } finally {
      TenantContext.clear();
    }
  }

  @Test
  void updateRejectsDuplicateCode() {
    VaccineCatalogEntry entry =
        new VaccineCatalogEntry(new Clinic("Clínica"), "OLD", "Antiga", null);
    when(catalog.findScopedById(ID)).thenReturn(Optional.of(entry));
    when(catalog.existsByCodeExcluding("BCG", ID)).thenReturn(true);

    assertConflict(() -> service.update(ID, new UpdateVaccineCatalogRequest("BCG", "BCG", null)));
  }

  private static void assertConflict(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
    assertThatThrownBy(call)
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex ->
                org.assertj.core.api.Assertions.assertThat(ex.getStatusCode())
                    .isEqualTo(HttpStatus.CONFLICT));
  }
}
