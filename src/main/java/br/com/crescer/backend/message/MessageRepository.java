package br.com.crescer.backend.message;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MessageRepository extends JpaRepository<Message, UUID> {

  /**
   * Conversa de um paciente em ordem cronológica, com os dois autores possíveis já carregados
   * (evita N+1 ao resolver o nome de quem escreveu). Escopado por clínica no fluxo do médico; no do
   * responsável o filtro fica inativo e o escopo é o vínculo, já garantido antes da consulta.
   */
  @Query(
      "select m from Message m"
          + " left join fetch m.author"
          + " left join fetch m.guardianAuthor"
          + " where m.patient.id = :patientId order by m.createdAt")
  List<Message> findThreadByPatient(@Param("patientId") UUID patientId);

  /**
   * Marca como lidas pela equipe as mensagens do responsável ainda não lidas (recibo de leitura).
   */
  @Modifying
  @Query(
      "update Message m set m.readByClinicAt = :now"
          + " where m.patient.id = :patientId"
          + " and m.senderKind = br.com.crescer.backend.message.SenderKind.GUARDIAN"
          + " and m.readByClinicAt is null")
  int markGuardianMessagesReadByClinic(
      @Param("patientId") UUID patientId, @Param("now") Instant now);

  /**
   * Marca como lidas pelo responsável as mensagens da equipe ainda não lidas (recibo de leitura).
   */
  @Modifying
  @Query(
      "update Message m set m.readByGuardianAt = :now"
          + " where m.patient.id = :patientId"
          + " and m.senderKind = br.com.crescer.backend.message.SenderKind.CLINIC"
          + " and m.readByGuardianAt is null")
  int markClinicMessagesReadByGuardian(
      @Param("patientId") UUID patientId, @Param("now") Instant now);

  /**
   * Não lidas pela equipe: mensagens do responsável ainda sem recibo — badge do painel do médico.
   */
  @Query(
      "select count(m) from Message m where m.patient.id = :patientId"
          + " and m.senderKind = br.com.crescer.backend.message.SenderKind.GUARDIAN"
          + " and m.readByClinicAt is null")
  long countUnreadByClinic(@Param("patientId") UUID patientId);

  /** Não lidas pelo responsável: mensagens da equipe ainda sem recibo — badge do app da família. */
  @Query(
      "select count(m) from Message m where m.patient.id = :patientId"
          + " and m.senderKind = br.com.crescer.backend.message.SenderKind.CLINIC"
          + " and m.readByGuardianAt is null")
  long countUnreadByGuardian(@Param("patientId") UUID patientId);
}
