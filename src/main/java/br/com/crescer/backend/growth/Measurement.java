package br.com.crescer.backend.growth;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.growth.lms.GrowthClassification;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.tenant.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Medida antropométrica de uma criança, com o resultado do cálculo na curva da OMS (RN-05/06/07).
 * z-score/percentil/classificação podem ser nulos quando não há referência para a idade. Isolada
 * por clínica (P-06).
 */
@Entity
@Table(name = "measurement")
public class Measurement extends TenantScopedEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "patient_id", nullable = false, updatable = false)
  private Patient patient;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 24)
  private MeasurementType type;

  @Column(nullable = false, precision = 7, scale = 3)
  private BigDecimal value;

  @Column(name = "measured_on", nullable = false)
  private LocalDate measuredOn;

  @Column(name = "age_days", nullable = false)
  private int ageDays;

  @Column(name = "z_score")
  private Double zScore;

  private Double percentile;

  @Enumerated(EnumType.STRING)
  @Column(length = 20)
  private GrowthClassification classification;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 24)
  private MeasurementOrigin origin;

  protected Measurement() {
    // exigido pelo JPA
  }

  public Measurement(
      Clinic clinic,
      Patient patient,
      MeasurementType type,
      BigDecimal value,
      LocalDate measuredOn,
      int ageDays,
      MeasurementOrigin origin) {
    super(clinic);
    this.patient = patient;
    this.type = type;
    this.value = value;
    this.measuredOn = measuredOn;
    this.ageDays = ageDays;
    this.origin = origin;
  }

  /** Registra o resultado do cálculo na curva. */
  public void applyGrowth(Double zScore, Double percentile, GrowthClassification classification) {
    this.zScore = zScore;
    this.percentile = percentile;
    this.classification = classification;
  }

  /**
   * Corrige uma medida lançada com erro (ex.: 2500 no lugar de 25). O recálculo na curva é refeito
   * pelo serviço. A origem não muda — quem informou continua sendo quem informou.
   */
  public void correct(MeasurementType type, BigDecimal value, LocalDate measuredOn, int ageDays) {
    this.type = type;
    this.value = value;
    this.measuredOn = measuredOn;
    this.ageDays = ageDays;
  }

  public Patient getPatient() {
    return patient;
  }

  public MeasurementType getType() {
    return type;
  }

  public BigDecimal getValue() {
    return value;
  }

  public LocalDate getMeasuredOn() {
    return measuredOn;
  }

  public int getAgeDays() {
    return ageDays;
  }

  public Double getZScore() {
    return zScore;
  }

  public Double getPercentile() {
    return percentile;
  }

  public GrowthClassification getClassification() {
    return classification;
  }

  public MeasurementOrigin getOrigin() {
    return origin;
  }
}
