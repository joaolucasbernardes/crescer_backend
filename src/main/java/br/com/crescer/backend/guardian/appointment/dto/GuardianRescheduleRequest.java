package br.com.crescer.backend.guardian.appointment.dto;

import jakarta.validation.constraints.Size;

/** Pedido de remarcação enviado pelo responsável; o motivo é opcional. */
public record GuardianRescheduleRequest(@Size(max = 300) String note) {}
