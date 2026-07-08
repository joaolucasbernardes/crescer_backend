package br.com.crescer.backend.appointment;

/**
 * Evento disparado quando uma consulta é concluída. O Financeiro escuta para gerar a cobrança
 * pendente — desacopla os pacotes (o agendamento não depende do faturamento) e mantém tudo na mesma
 * transação da conclusão.
 */
public record AppointmentCompletedEvent(Appointment appointment) {}
