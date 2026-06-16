package br.com.crescer.backend.growth.lms;

/** Resultado de um cálculo de crescimento: escore-z, percentil e a sinalização correspondente. */
public record GrowthResult(double zScore, double percentile, GrowthClassification classification) {}
