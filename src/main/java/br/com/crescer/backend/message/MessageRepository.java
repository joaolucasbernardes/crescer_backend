package br.com.crescer.backend.message;

import br.com.crescer.backend.notification.dto.UnreadMessageNotification;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MessageRepository extends JpaRepository<Message, UUID> {

  // Nome do parâmetro do paciente, reutilizado nas várias consultas escopadas.
  String PATIENT_ID = "patientId";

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
  List<Message> findThreadByPatient(@Param(PATIENT_ID) UUID patientId);

  /**
   * Mensagem específica de um paciente, para servir a imagem anexa. Escopado por clínica no fluxo
   * do médico; no do responsável o escopo é o vínculo, já validado antes desta consulta.
   */
  @Query("select m from Message m where m.id = :id and m.patient.id = :patientId")
  Optional<Message> findScopedByPatient(@Param("id") UUID id, @Param(PATIENT_ID) UUID patientId);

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
      @Param(PATIENT_ID) UUID patientId, @Param("now") Instant now);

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
      @Param(PATIENT_ID) UUID patientId, @Param("now") Instant now);

  /**
   * Não lidas pela equipe: mensagens do responsável ainda sem recibo — badge do painel do médico.
   */
  @Query(
      "select count(m) from Message m where m.patient.id = :patientId"
          + " and m.senderKind = br.com.crescer.backend.message.SenderKind.GUARDIAN"
          + " and m.readByClinicAt is null")
  long countUnreadByClinic(@Param(PATIENT_ID) UUID patientId);

  /** Não lidas pelo responsável: mensagens da equipe ainda sem recibo — badge do app da família. */
  @Query(
      "select count(m) from Message m where m.patient.id = :patientId"
          + " and m.senderKind = br.com.crescer.backend.message.SenderKind.CLINIC"
          + " and m.readByGuardianAt is null")
  long countUnreadByGuardian(@Param(PATIENT_ID) UUID patientId);

  /**
   * Mensagens do responsável ainda não lidas pela equipe, das mais recentes para as mais antigas —
   * alimenta o dock de notificações do painel. O filtro de tenant limita à clínica atual (P-06); a
   * projeção já traz o trecho truncado, evitando carregar as entidades (sem N+1).
   */
  @Query(
      "select new br.com.crescer.backend.notification.dto.UnreadMessageNotification("
          + "m.id, m.patient.id, m.patient.fullName, m.guardianAuthor.fullName,"
          + " substring(m.content, 1, 80), m.createdAt)"
          + " from Message m"
          + " where m.senderKind = br.com.crescer.backend.message.SenderKind.GUARDIAN"
          + " and m.readByClinicAt is null"
          + " order by m.createdAt desc")
  List<UnreadMessageNotification> findUnreadForClinic(Pageable pageable);
}
