package br.com.crescer.backend.growth.lms;

/**
 * Parâmetros LMS de uma curva de referência num ponto (idade + sexo): {@code l} (Box-Cox power),
 * {@code m} (mediana) e {@code s} (coeficiente de variação). Base do método LMS da OMS.
 */
public record LmsParameters(double l, double m, double s) {}
