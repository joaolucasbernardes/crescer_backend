package br.com.crescer.backend.vaccine.catalog;

import br.com.crescer.backend.vaccine.catalog.dto.CreateVaccineCatalogRequest;
import br.com.crescer.backend.vaccine.catalog.dto.UpdateVaccineCatalogRequest;
import br.com.crescer.backend.vaccine.catalog.dto.VaccineCatalogResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Cadastro de vacinas da clínica. Reference data da equipe (RN-18), isolado por clínica (P-06);
 * alimenta o autocomplete do registro de dose.
 */
@RestController
@RequestMapping("/api/v1/vaccines/catalog")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO', 'SECRETARIA')")
public class VaccineCatalogController {

  private final VaccineCatalogService service;

  public VaccineCatalogController(VaccineCatalogService service) {
    this.service = service;
  }

  @GetMapping
  public List<VaccineCatalogResponse> list() {
    return service.list();
  }

  @PostMapping
  public ResponseEntity<VaccineCatalogResponse> create(
      @Valid @RequestBody CreateVaccineCatalogRequest request) {
    VaccineCatalogResponse created = service.create(request);
    return ResponseEntity.created(URI.create("/api/v1/vaccines/catalog/" + created.id()))
        .body(created);
  }

  @PutMapping("/{id}")
  public VaccineCatalogResponse update(
      @PathVariable UUID id, @Valid @RequestBody UpdateVaccineCatalogRequest request) {
    return service.update(id, request);
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable UUID id) {
    service.delete(id);
  }
}
