package br.com.crescer.backend.milestone;

/** Situação de um marco para a criança. */
public enum MilestoneStatus {
  ACHIEVED, // já atingido
  ON_TRACK, // ainda dentro da idade esperada
  ATTENTION // passou da idade-limite sem atingir — sinaliza atenção (sem diagnosticar)
}
