package br.com.crescer.backend.tenant;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.UUID;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.hibernate.Session;
import org.springframework.stereotype.Component;

/**
 * Habilita o filtro de tenant na sessão Hibernate antes de cada chamada a repositório, usando a
 * clínica do {@link TenantContext}. Como a sessão/transação já está ativa durante a execução do
 * método de repositório, o filtro passa a valer para as consultas seguintes — isolamento por padrão
 * (P-06). Sem tenant (login, sistema), nada é habilitado.
 */
@Aspect
@Component
public class TenantFilterAspect {

  @PersistenceContext private EntityManager entityManager;

  @Before("execution(* org.springframework.data.repository.Repository+.*(..))")
  public void enableTenantFilter() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      return;
    }
    entityManager
        .unwrap(Session.class)
        .enableFilter(TenantContext.FILTER_NAME)
        .setParameter(TenantContext.PARAM_CLINIC_ID, clinicId);
  }
}
