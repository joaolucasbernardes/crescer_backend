package br.com.crescer.backend.tenant;

import java.util.UUID;

/**
 * Clínica (tenant) da requisição atual, derivada do JWT. É a chave de isolamento de dados (P-06): o
 * filtro Hibernate de mesmo nome usa este valor para escopar toda consulta a entidades clínicas.
 * Sem tenant definido (ex.: login, tarefas de sistema), o filtro não é habilitado.
 */
public final class TenantContext {

  /** Nome do filtro Hibernate ({@code @FilterDef}/{@code @Filter}). */
  public static final String FILTER_NAME = "tenantFilter";

  /** Parâmetro do filtro com o id da clínica. */
  public static final String PARAM_CLINIC_ID = "clinicId";

  private static final ThreadLocal<UUID> CURRENT_CLINIC = new ThreadLocal<>();

  private TenantContext() {}

  public static void setClinicId(UUID clinicId) {
    CURRENT_CLINIC.set(clinicId);
  }

  public static UUID getClinicId() {
    return CURRENT_CLINIC.get();
  }

  public static void clear() {
    CURRENT_CLINIC.remove();
  }
}
