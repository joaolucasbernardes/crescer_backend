package br.com.crescer.backend.growth.dto;

import br.com.crescer.backend.growth.MeasurementType;
import br.com.crescer.backend.patient.BiologicalSex;
import java.util.List;

/**
 * Curva de referência da OMS para um indicador e sexo: as linhas de percentil usadas como fundo do
 * gráfico de crescimento (RN-05). Vazia quando não há tabela carregada para o indicador/sexo.
 */
public record GrowthCurveResponse(
    MeasurementType type, BiologicalSex sex, List<PercentileLine> lines) {

  /** Uma linha de percentil (ex.: P50) e seus pontos ao longo da idade. */
  public record PercentileLine(int percentile, List<CurvePoint> points) {}

  /** Ponto da curva: idade em dias e o valor de referência correspondente. */
  public record CurvePoint(int ageDays, double value) {}
}
