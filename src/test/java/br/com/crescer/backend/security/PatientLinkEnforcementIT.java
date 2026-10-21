package br.com.crescer.backend.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.DynamicContainer.dynamicContainer;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.crescer.backend.TestcontainersConfiguration;
import br.com.crescer.backend.allergy.Allergy;
import br.com.crescer.backend.allergy.AllergyRepository;
import br.com.crescer.backend.allergy.AllergySeverity;
import br.com.crescer.backend.appointment.Appointment;
import br.com.crescer.backend.appointment.AppointmentModality;
import br.com.crescer.backend.appointment.AppointmentRepository;
import br.com.crescer.backend.billing.Charge;
import br.com.crescer.backend.billing.ChargeRepository;
import br.com.crescer.backend.billing.PaymentMethod;
import br.com.crescer.backend.billing.Receipt;
import br.com.crescer.backend.billing.ReceiptRepository;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.consultation.Consultation;
import br.com.crescer.backend.consultation.ConsultationRepository;
import br.com.crescer.backend.consultation.ConsultationType;
import br.com.crescer.backend.doctor.PatientDoctorLink;
import br.com.crescer.backend.doctor.PatientDoctorLinkRepository;
import br.com.crescer.backend.evolution.Evolution;
import br.com.crescer.backend.evolution.EvolutionRepository;
import br.com.crescer.backend.growth.Measurement;
import br.com.crescer.backend.growth.MeasurementOrigin;
import br.com.crescer.backend.growth.MeasurementRepository;
import br.com.crescer.backend.growth.MeasurementType;
import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.guardian.GuardianPatientLink;
import br.com.crescer.backend.guardian.GuardianPatientLinkRepository;
import br.com.crescer.backend.guardian.GuardianRepository;
import br.com.crescer.backend.guardian.Relationship;
import br.com.crescer.backend.guardian.auth.GuardianAccount;
import br.com.crescer.backend.guardian.auth.GuardianAccountRepository;
import br.com.crescer.backend.message.Message;
import br.com.crescer.backend.message.MessageRepository;
import br.com.crescer.backend.milestone.AchievedMilestone;
import br.com.crescer.backend.milestone.AchievedMilestoneRepository;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import br.com.crescer.backend.prescription.MedicationRoute;
import br.com.crescer.backend.prescription.Prescription;
import br.com.crescer.backend.prescription.PrescriptionItem;
import br.com.crescer.backend.prescription.PrescriptionRepository;
import br.com.crescer.backend.storage.InMemoryObjectStorage;
import br.com.crescer.backend.telemedicine.TelemedicineSession;
import br.com.crescer.backend.telemedicine.TelemedicineSessionRepository;
import br.com.crescer.backend.user.Role;
import br.com.crescer.backend.user.User;
import br.com.crescer.backend.user.UserRepository;
import br.com.crescer.backend.vaccine.AppliedVaccine;
import br.com.crescer.backend.vaccine.AppliedVaccineRepository;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicContainer;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Vínculo médico↔paciente em todas as rotas clínicas (P-06/A01), ponta a ponta na camada HTTP
 * (Spring completo + PostgreSQL real via Testcontainers). Um médico da mesma clínica, com o id da
 * criança em mãos, não pode ler nem escrever nada dela se não estiver vinculado. Organizado por
 * técnica:
 *
 * <ul>
 *   <li>tabela de decisão por rota de leitura (vinculado 200, sem vínculo 404, outra clínica 404);
 *   <li>teste negativo de cada escrita sem vínculo — 404 e o banco intacto, linha a linha;
 *   <li>caminho feliz das mesmas escritas pelo médico vinculado (a correção não o bloqueia);
 *   <li>regressão do app da família, que reaproveita os serviços do médico;
 *   <li>listagens que cruzam pacientes (notificações e financeiro) filtradas pelo vínculo;
 *   <li>varredura automática de toda rota GET sob {@code /patients/{id}}, inclusive as futuras.
 * </ul>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, InMemoryObjectStorage.Config.class})
@DisplayName("Vínculo médico↔paciente em todas as rotas clínicas (P-06)")
class PatientLinkEnforcementIT {

  private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0};

  @Autowired private MockMvc mvc;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private InMemoryObjectStorage storage;

  @Autowired
  @Qualifier("requestMappingHandlerMapping")
  private RequestMappingHandlerMapping mappings;

  @Autowired private ClinicRepository clinics;
  @Autowired private UserRepository users;
  @Autowired private PatientRepository patients;
  @Autowired private PatientDoctorLinkRepository doctorLinks;
  @Autowired private GuardianRepository guardians;
  @Autowired private GuardianPatientLinkRepository guardianLinks;
  @Autowired private GuardianAccountRepository guardianAccounts;
  @Autowired private AllergyRepository allergies;
  @Autowired private MeasurementRepository measurements;
  @Autowired private AppliedVaccineRepository vaccines;
  @Autowired private AchievedMilestoneRepository milestones;
  @Autowired private ConsultationRepository consultations;
  @Autowired private EvolutionRepository evolutions;
  @Autowired private PrescriptionRepository prescriptions;
  @Autowired private MessageRepository messages;
  @Autowired private AppointmentRepository appointments;
  @Autowired private TelemedicineSessionRepository sessions;
  @Autowired private ChargeRepository charges;
  @Autowired private ReceiptRepository receipts;

  // Cenário montado a cada teste (dados novos, sem depender da ordem de execução):
  // clínica A com a paciente Sofia e um prontuário completo (um registro de cada tipo), o médico
  // vinculado a ela, outro médico sem vínculo, admin e secretária; a família da Sofia com conta no
  // app; outra família (de outra criança) com conta; e a clínica B com o próprio admin.
  private Clinic clinicA;
  private Clinic clinicB;
  private Patient patient;
  private User linkedDoctor;
  private User otherDoctor;
  private User adminA;
  private User secretary;
  private User adminB;
  private UUID familyAccount;
  private UUID otherFamilyAccount;

  private UUID guardianId;
  private UUID freeGuardianId;
  private UUID allergyId;
  private UUID heightId;
  private UUID doseId;
  private UUID consultationId;
  private UUID evolutionId;
  private UUID prescriptionId;
  private UUID unreadMessageId;
  private UUID imageMessageId;
  private UUID teleAppointmentId;
  private UUID inPersonAppointmentId;
  private UUID pendingChargeId;
  private UUID chargeToCancelId;
  private UUID paidChargeId;
  private UUID receiptId;

  @BeforeEach
  void seed() {
    storage.clear();
    String tag = UUID.randomUUID().toString().substring(0, 8);
    clinicA = clinics.save(new Clinic("Clínica A " + tag));
    clinicB = clinics.save(new Clinic("Clínica B " + tag));
    linkedDoctor = user(clinicA, "medico-vinculado", tag, Role.MEDICO);
    otherDoctor = user(clinicA, "medico-sem-vinculo", tag, Role.MEDICO);
    adminA = user(clinicA, "admin-a", tag, Role.ADMIN);
    secretary = user(clinicA, "secretaria", tag, Role.SECRETARIA);
    adminB = user(clinicB, "admin-b", tag, Role.ADMIN);

    patient =
        patients.save(
            new Patient(clinicA, "Sofia Teste", LocalDate.of(2025, 5, 10), BiologicalSex.FEMALE));
    doctorLinks.save(new PatientDoctorLink(clinicA, patient, linkedDoctor, Instant.now(), null));

    // Família da Sofia (com conta no app) e um responsável ainda não vinculado a ela.
    Guardian mother = guardians.save(guardian(clinicA, "Mãe", tag));
    guardianId = mother.getId();
    guardianLinks.save(
        new GuardianPatientLink(
            clinicA, mother, patient, Relationship.MOTHER, "v1", Instant.now()));
    familyAccount = guardianAccounts.save(account(mother, tag)).getId();
    freeGuardianId = guardians.save(guardian(clinicA, "Pai", tag)).getId();

    // Outra família, de outra criança da mesma clínica, também com conta no app.
    Patient sibling =
        patients.save(new Patient(clinicA, "Outro", LocalDate.of(2024, 1, 1), BiologicalSex.MALE));
    Guardian otherParent = guardians.save(guardian(clinicA, "Outra", tag));
    guardianLinks.save(
        new GuardianPatientLink(
            clinicA, otherParent, sibling, Relationship.FATHER, "v1", Instant.now()));
    otherFamilyAccount = guardianAccounts.save(account(otherParent, tag)).getId();

    // Prontuário completo da Sofia: um registro de cada recurso clínico.
    LocalDate recent = LocalDate.now().minusDays(10);
    int ageDays = (int) ChronoUnit.DAYS.between(patient.getBirthDate(), recent);
    allergyId =
        allergies
            .save(
                new Allergy(
                    clinicA, patient, "Dipirona", "Urticária", AllergySeverity.MODERATE, recent))
            .getId();
    measurements.save(
        new Measurement(
            clinicA,
            patient,
            MeasurementType.WEIGHT,
            new BigDecimal("9.5"),
            recent,
            ageDays,
            MeasurementOrigin.CLINIC));
    heightId =
        measurements
            .save(
                new Measurement(
                    clinicA,
                    patient,
                    MeasurementType.HEIGHT,
                    new BigDecimal("75"),
                    recent,
                    ageDays,
                    MeasurementOrigin.CLINIC))
            .getId();
    doseId =
        vaccines
            .save(new AppliedVaccine(clinicA, patient, "HEPB", 1, recent, "L1", "Fab", "Enf."))
            .getId();
    milestones.save(new AchievedMilestone(clinicA, patient, "HEAD_CONTROL", recent));
    Consultation consultation =
        consultations.save(
            new Consultation(
                clinicA, patient, ConsultationType.PUERICULTURA, Instant.now(), "Rotina"));
    consultationId = consultation.getId();
    evolutionId = evolutions.save(new Evolution(clinicA, consultation, "Rascunho")).getId();
    Prescription prescription =
        new Prescription(clinicA, patient, "Após as refeições", linkedDoctor.getId());
    prescription.addItem(
        new PrescriptionItem(
            clinicA, "Paracetamol", "5 ml", MedicationRoute.ORAL, "8/8h", 3, null));
    prescriptionId = prescriptions.save(prescription).getId();

    // Conversa: mensagem da mãe ainda não lida (vai ao dock) e uma imagem enviada pela equipe.
    unreadMessageId = messages.save(new Message(patient, mother, "Febre desde ontem")).getId();
    String imageKey = clinicA.getId() + "/" + patient.getId() + "/messages/foto.png";
    storage.put(imageKey, PNG, "image/png");
    imageMessageId =
        messages
            .save(
                new Message(
                    clinicA, patient, linkedDoctor, "Foto", imageKey, "image/png", PNG.length))
            .getId();

    // Agenda: teleconsulta agora (aparece no dock) e uma consulta presencial daqui a 2 dias.
    Appointment tele =
        appointments.save(
            new Appointment(
                clinicA,
                patient,
                Instant.now(),
                "Retorno",
                AppointmentModality.TELEMEDICINE,
                linkedDoctor));
    teleAppointmentId = tele.getId();
    sessions.save(new TelemedicineSession(clinicA, tele, "sala-" + tag));
    inPersonAppointmentId =
        appointments
            .save(
                new Appointment(
                    clinicA,
                    patient,
                    Instant.now().plus(Duration.ofDays(2)),
                    "Consulta",
                    AppointmentModality.IN_PERSON,
                    linkedDoctor))
            .getId();

    // Financeiro: duas cobranças pendentes e uma paga, com o recibo emitido (número alto para não
    // colidir com a numeração sequencial que o pagamento pelo caminho feliz vai gerar).
    pendingChargeId = charges.save(charge("Consulta", "150.00")).getId();
    chargeToCancelId = charges.save(charge("Retorno", "80.00")).getId();
    Charge paid = charge("Vacina", "200.00");
    paid.registerPayment(
        PaymentMethod.PIX, Instant.now().minus(Duration.ofHours(1)), "Maria", null, null);
    paidChargeId = charges.save(paid).getId();
    receiptId =
        receipts
            .save(new Receipt(clinicA, paid, 999, Instant.now(), "Sofia Teste", adminA.getId()))
            .getId();
  }

  // =============================================================================================
  // Atores da matriz. Cada um vira um JWT como o do login real: id no subject, papel nas
  // authorities e, para a equipe, a clínica no claim que ativa o filtro de tenant.
  // =============================================================================================
  enum Actor {
    ADMIN_DA_CLINICA,
    SECRETARIA_DA_CLINICA,
    MEDICO_VINCULADO,
    MEDICO_SEM_VINCULO,
    ADMIN_DE_OUTRA_CLINICA,
    FAMILIA_DA_CRIANCA,
    OUTRA_FAMILIA
  }

  // =============================================================================================
  // Leituras — tabela de decisão por rota: o médico vinculado lê (200); o médico sem vínculo e o
  // admin de outra clínica recebem 404, que não revela sequer que a criança existe.
  // =============================================================================================
  @TestFactory
  @DisplayName("leituras: vinculado 200 · sem vínculo 404 · outra clínica 404")
  Stream<DynamicContainer> reads() {
    return readCalls().stream()
        .map(
            call ->
                dynamicContainer(
                    call.name(),
                    Stream.of(
                        dynamicTest(
                            "médico vinculado → 200",
                            () -> perform(call, Actor.MEDICO_VINCULADO).andExpect(status().isOk())),
                        dynamicTest(
                            "médico sem vínculo → 404",
                            () ->
                                perform(call, Actor.MEDICO_SEM_VINCULO)
                                    .andExpect(status().isNotFound())),
                        dynamicTest(
                            "admin de outra clínica → 404",
                            () ->
                                perform(call, Actor.ADMIN_DE_OUTRA_CLINICA)
                                    .andExpect(status().isNotFound())))));
  }

  // =============================================================================================
  // Escritas do médico sem vínculo — teste negativo de cada uma: 404, e no fim a prova de que
  // nada mudou. A "impressão digital" do prontuário (todas as linhas da criança em cada tabela, e
  // os objetos do storage) é tirada antes da primeira tentativa e comparada depois da última.
  // =============================================================================================
  @TestFactory
  @DisplayName("escritas do médico sem vínculo: 404 e o prontuário intacto")
  Stream<DynamicTest> unlinkedDoctorWrites() {
    Map<String, Object> before = fingerprint();
    int objectsBefore = storage.size();

    Stream<DynamicTest> attempts =
        writeCalls().stream()
            .map(
                call ->
                    dynamicTest(
                        call.name() + " → 404",
                        () ->
                            perform(call, Actor.MEDICO_SEM_VINCULO)
                                .andExpect(status().isNotFound())));
    Stream<DynamicTest> nothingChanged =
        Stream.of(
            dynamicTest(
                "nada foi gravado, alterado ou apagado",
                () -> {
                  assertThat(fingerprint()).isEqualTo(before);
                  assertThat(storage.size()).isEqualTo(objectsBefore);
                }));
    return Stream.concat(attempts, nothingChanged);
  }

  // =============================================================================================
  // Caminho feliz — as mesmas escritas pelo médico vinculado continuam funcionando. A ordem
  // importa (são executadas em sequência sobre o mesmo cenário): cria, corrige, depois exclui.
  // =============================================================================================
  @TestFactory
  @DisplayName("as mesmas escritas pelo médico vinculado continuam funcionando")
  Stream<DynamicTest> linkedDoctorWrites() {
    return linkedWriteCalls().stream()
        .map(
            call ->
                dynamicTest(
                    call.name() + " → 2xx",
                    () ->
                        perform(call, Actor.MEDICO_VINCULADO)
                            .andExpect(status().is2xxSuccessful())));
  }

  // =============================================================================================
  // Regressão do app da família: a caderneta reaproveita os serviços de medidas, vacinas e marcos
  // do médico. A nova regra reconhece o responsável pelo vínculo da conta — a família da criança
  // continua lendo; outra família recebe 404; e o papel de responsável não abre as rotas da equipe.
  // =============================================================================================
  @Nested
  @DisplayName("app da família (regressão)")
  class Family {

    @TestFactory
    @DisplayName("caderneta: família da criança 200 · outra família 404")
    Stream<DynamicContainer> recordBook() {
      String child = "/api/v1/guardian/children/" + patient.getId();
      return Stream.of(
              child + "/measurements",
              child + "/measurements?type=WEIGHT",
              child + "/growth/reference?type=WEIGHT",
              child + "/vaccines",
              child + "/vaccines/status",
              child + "/milestones/status")
          .map(
              url ->
                  dynamicContainer(
                      url.substring(child.length()),
                      Stream.of(
                          dynamicTest(
                              "família da criança → 200",
                              () ->
                                  mvc.perform(get(url).with(as(Actor.FAMILIA_DA_CRIANCA)))
                                      .andExpect(status().isOk())),
                          dynamicTest(
                              "outra família → 404",
                              () ->
                                  mvc.perform(get(url).with(as(Actor.OUTRA_FAMILIA)))
                                      .andExpect(status().isNotFound())))));
    }

    @Test
    @DisplayName("o responsável continua barrado nas rotas da equipe (403)")
    void guardianCannotUseClinicRoutes() throws Exception {
      mvc.perform(get(patientUrl("/measurements")).with(as(Actor.FAMILIA_DA_CRIANCA)))
          .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("conta da família desativada → 403 na caderneta")
    void disabledFamilyAccountIsDenied() throws Exception {
      GuardianAccount account = guardianAccounts.findById(familyAccount).orElseThrow();
      account.setEnabled(false);
      guardianAccounts.save(account);

      mvc.perform(
              get("/api/v1/guardian/children/" + patient.getId() + "/vaccines")
                  .with(as(Actor.FAMILIA_DA_CRIANCA)))
          .andExpect(status().isForbidden());
    }
  }

  // =============================================================================================
  // Listagens que cruzam pacientes: o dock de notificações e o Financeiro mostram nomes e trechos
  // de conversa. Gestão vê a clínica; o médico, só o que é dos pacientes vinculados a ele.
  // =============================================================================================
  @Nested
  @DisplayName("listagens que cruzam pacientes")
  class CrossPatientLists {

    @ParameterizedTest(name = "{0} vê a mensagem e a teleconsulta da Sofia")
    @EnumSource(
        value = Actor.class,
        names = {"MEDICO_VINCULADO", "ADMIN_DA_CLINICA", "SECRETARIA_DA_CLINICA"})
    void notificationsShowLinkedPatients(Actor actor) throws Exception {
      String body = body(get("/api/v1/notifications"), actor);
      assertThat(ids(body, "$.unreadMessages[*].messageId")).contains(unreadMessageId.toString());
      assertThat(ids(body, "$.telemedicineToday[*].appointmentId"))
          .contains(teleAppointmentId.toString());
    }

    @Test
    @DisplayName("médico sem vínculo não vê no dock nem a mensagem nem a teleconsulta")
    void notificationsHideOtherDoctorsPatients() throws Exception {
      String body = body(get("/api/v1/notifications"), Actor.MEDICO_SEM_VINCULO);
      assertThat(ids(body, "$.unreadMessages[*].messageId")).isEmpty();
      assertThat(ids(body, "$.telemedicineToday[*].appointmentId")).isEmpty();
    }

    @ParameterizedTest(name = "{0} vê as cobranças da Sofia (a receber e recebidas)")
    @EnumSource(
        value = Actor.class,
        names = {"MEDICO_VINCULADO", "ADMIN_DA_CLINICA", "SECRETARIA_DA_CLINICA"})
    void chargesShowLinkedPatients(Actor actor) throws Exception {
      assertThat(ids(body(get("/api/v1/billing/charges"), actor), "$[*].id"))
          .contains(pendingChargeId.toString(), chargeToCancelId.toString());
      assertThat(ids(body(get("/api/v1/billing/charges?status=PAID"), actor), "$[*].id"))
          .contains(paidChargeId.toString());
    }

    @Test
    @DisplayName("médico sem vínculo não vê as cobranças da Sofia em nenhuma lista")
    void chargesHideOtherDoctorsPatients() throws Exception {
      Actor actor = Actor.MEDICO_SEM_VINCULO;
      assertThat(ids(body(get("/api/v1/billing/charges"), actor), "$[*].id")).isEmpty();
      assertThat(ids(body(get("/api/v1/billing/charges?status=PAID"), actor), "$[*].id")).isEmpty();
    }

    // Valor-limite do painel: com uma só criança na clínica, os totais do médico vinculado
    // coincidem com os da gestão, e os do médico sem vínculo são exatamente zero.
    @ParameterizedTest(name = "{0}: totais do painel")
    @EnumSource(
        value = Actor.class,
        names = {"MEDICO_VINCULADO", "ADMIN_DA_CLINICA", "MEDICO_SEM_VINCULO"})
    void summaryFollowsTheSameScope(Actor actor) throws Exception {
      Instant now = Instant.now();
      String body =
          body(
              get("/api/v1/billing/summary")
                  .param("from", now.minus(Duration.ofDays(1)).toString())
                  .param("to", now.plus(Duration.ofDays(1)).toString()),
              actor);
      boolean seesSofia = actor != Actor.MEDICO_SEM_VINCULO;

      assertThat(decimal(body, "$.pending")).isEqualByComparingTo(seesSofia ? "230.00" : "0");
      assertThat(decimal(body, "$.received")).isEqualByComparingTo(seesSofia ? "200.00" : "0");
      assertThat(((Number) JsonPath.read(body, "$.receivedCount")).longValue())
          .isEqualTo(seesSofia ? 1 : 0);
    }
  }

  // =============================================================================================
  // Cadastro: quem cadastra pode atribuir a criança só a outro médico. O vínculo com o
  // responsável, feito na mesma transação, não pode esbarrar na regra de acesso de quem cadastrou.
  // =============================================================================================
  @Test
  @DisplayName("médico cadastra criança atribuída só a outro médico → 201")
  void doctorRegistersPatientForAnotherDoctor() throws Exception {
    String json =
        """
        {"fullName": "Bebê Novo", "birthDate": "%s", "sex": "FEMALE", "doctorIds": ["%s"],
         "guardian": {"fullName": "Mãe Nova", "phone": "11988887777",
                      "relationship": "MOTHER", "consentTermVersion": "v1"}}
        """
            .formatted(LocalDate.now().minusMonths(1), otherDoctor.getId());

    mvc.perform(
            request(HttpMethod.POST, "/api/v1/patients")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .with(as(Actor.MEDICO_VINCULADO)))
        .andExpect(status().isCreated());
  }

  // =============================================================================================
  // Varredura (rede de proteção para o futuro): descobre no próprio Spring MVC toda rota GET que
  // só depende do id do paciente e prova, uma a uma, que o vinculado lê e o sem vínculo recebe
  // 404. Uma rota nova que esqueça a regra de acesso falha aqui sem ninguém lembrar de testá-la.
  // =============================================================================================
  private static final Map<String, String> REQUIRED_QUERY =
      Map.of("/api/v1/patients/{patientId}/measurements/reference", "?type=WEIGHT");

  @TestFactory
  @DisplayName("varredura: toda rota GET sob /patients/{id} nega o médico sem vínculo")
  Stream<DynamicTest> everyPatientRouteDeniesTheUnlinkedDoctor() {
    List<String> routes = patientOnlyGetRoutes();
    // Guarda contra a varredura "passar no vazio" se a descoberta de rotas deixar de funcionar.
    assertThat(routes).hasSizeGreaterThanOrEqualTo(15);
    return routes.stream()
        .map(
            route ->
                dynamicTest(
                    route,
                    () -> {
                      String url =
                          route.replaceAll("\\{[^}]+}", patient.getId().toString())
                              + REQUIRED_QUERY.getOrDefault(route, "");
                      mvc.perform(get(url).with(as(Actor.MEDICO_VINCULADO)))
                          .andExpect(status().isOk());
                      mvc.perform(get(url).with(as(Actor.MEDICO_SEM_VINCULO)))
                          .andExpect(status().isNotFound());
                    }));
  }

  /** Rotas GET mapeadas sob /api/v1/patients/{…} com uma única variável (o paciente). */
  private List<String> patientOnlyGetRoutes() {
    return mappings.getHandlerMethods().keySet().stream()
        .filter(info -> info.getMethodsCondition().getMethods().contains(RequestMethod.GET))
        .flatMap(info -> info.getPatternValues().stream())
        .filter(p -> p.startsWith("/api/v1/patients/{"))
        .filter(p -> p.chars().filter(c -> c == '{').count() == 1)
        .distinct()
        .sorted()
        .toList();
  }

  // =============================================================================================
  // Catálogo das chamadas. Os corpos são válidos de propósito: uma tentativa barrada pela
  // validação (400) não provaria nada sobre o acesso.
  // =============================================================================================

  /** Uma chamada HTTP da matriz: nome legível, método, URL e corpo JSON (ou arquivo). */
  private record Call(
      String name, HttpMethod method, String url, String json, MockMultipartFile file) {

    AbstractMockHttpServletRequestBuilder<?> build() {
      if (file != null) {
        return multipart(url).file(file);
      }
      MockHttpServletRequestBuilder builder = request(method, url);
      return json == null ? builder : builder.contentType(MediaType.APPLICATION_JSON).content(json);
    }
  }

  private List<Call> readCalls() {
    String consultation = "/consultations/" + consultationId;
    return List.of(
        read("alergias", patientUrl("/allergies")),
        read("medidas", patientUrl("/measurements")),
        read("série de peso", patientUrl("/measurements?type=WEIGHT")),
        read("curva de referência", patientUrl("/measurements/reference?type=WEIGHT")),
        read("vacinas aplicadas", patientUrl("/vaccines")),
        read("situação vacinal", patientUrl("/vaccines/status")),
        read("marcos atingidos", patientUrl("/milestones")),
        read("situação dos marcos", patientUrl("/milestones/status")),
        read("consultas", patientUrl("/consultations")),
        read("consulta pelo id", patientUrl(consultation)),
        read("evoluções da consulta", patientUrl(consultation + "/evolutions")),
        read("evolução pelo id", patientUrl(consultation + "/evolutions/" + evolutionId)),
        read("prescrições", patientUrl("/prescriptions")),
        read("prescrição pelo id", patientUrl("/prescriptions/" + prescriptionId)),
        read("mensagens não lidas", patientUrl("/messages/unread-count")),
        read("conversa", patientUrl("/messages")),
        read("imagem da mensagem", patientUrl("/messages/" + imageMessageId + "/image")),
        read("responsáveis", patientUrl("/guardians")),
        read("conteúdo educativo", patientUrl("/educational-content")),
        read(
            "situação da teleconsulta",
            patientUrl("/appointments/" + teleAppointmentId + "/telemedicine")),
        read("cobranças do paciente", "/api/v1/billing/charges?patientId=" + patient.getId()),
        read("recibo pela cobrança", "/api/v1/billing/charges/" + paidChargeId + "/receipt"),
        read("recibo pelo id", "/api/v1/billing/receipts/" + receiptId),
        read("exportação do prontuário", patientUrl("/export")));
  }

  private List<Call> writeCalls() {
    String evolution = "/consultations/" + consultationId + "/evolutions/" + evolutionId;
    String inPerson = "/appointments/" + inPersonAppointmentId;
    String tele = "/appointments/" + teleAppointmentId + "/telemedicine";
    return List.of(
        write("corrigir o cadastro", HttpMethod.PUT, patientUrl(""), patientJson()),
        write("vincular-se como médico", HttpMethod.POST, patientUrl("/doctors"), doctorJson()),
        write("agendar consulta", HttpMethod.POST, patientUrl("/appointments"), scheduleJson()),
        write("registrar alergia", HttpMethod.POST, patientUrl("/allergies"), allergyJson()),
        write("excluir alergia", HttpMethod.DELETE, patientUrl("/allergies/" + allergyId), null),
        write("lançar medida", HttpMethod.POST, patientUrl("/measurements"), weightJson()),
        write(
            "corrigir medida",
            HttpMethod.PUT,
            patientUrl("/measurements/" + heightId),
            heightJson()),
        write("excluir medida", HttpMethod.DELETE, patientUrl("/measurements/" + heightId), null),
        write("registrar dose", HttpMethod.POST, patientUrl("/vaccines"), vaccineJson()),
        write("excluir dose", HttpMethod.DELETE, patientUrl("/vaccines/" + doseId), null),
        write("registrar marco", HttpMethod.POST, patientUrl("/milestones"), milestoneJson()),
        write("desmarcar marco", HttpMethod.DELETE, patientUrl("/milestones/HEAD_CONTROL"), null),
        write(
            "registrar consulta",
            HttpMethod.POST,
            patientUrl("/consultations"),
            consultationJson()),
        write(
            "escrever evolução",
            HttpMethod.POST,
            patientUrl("/consultations/" + consultationId + "/evolutions"),
            contentJson("Evolução")),
        write("editar rascunho", HttpMethod.PUT, patientUrl(evolution), contentJson("Editado")),
        write("assinar evolução", HttpMethod.POST, patientUrl(evolution + "/sign"), null),
        write(
            "adendo à evolução",
            HttpMethod.POST,
            patientUrl(evolution + "/addenda"),
            contentJson("Adendo")),
        write(
            "emitir prescrição", HttpMethod.POST, patientUrl("/prescriptions"), prescriptionJson()),
        write(
            "calcular dose",
            HttpMethod.POST,
            patientUrl("/dose-calculations"),
            doseCalculationJson()),
        write("enviar mensagem", HttpMethod.POST, patientUrl("/messages"), contentJson("Oi")),
        new Call(
            "enviar imagem",
            HttpMethod.POST,
            patientUrl("/messages/image"),
            null,
            new MockMultipartFile("file", "foto.png", "image/png", PNG)),
        write(
            "vincular responsável", HttpMethod.POST, patientUrl("/guardians"), guardianLinkJson()),
        write(
            "desvincular responsável",
            HttpMethod.DELETE,
            patientUrl("/guardians/" + guardianId),
            null),
        write("confirmar consulta", HttpMethod.POST, patientUrl(inPerson + "/confirm"), null),
        write("cancelar consulta", HttpMethod.POST, patientUrl(inPerson + "/cancel"), null),
        write("concluir consulta", HttpMethod.POST, patientUrl(inPerson + "/complete"), null),
        write(
            "remarcar consulta",
            HttpMethod.PUT,
            patientUrl(inPerson + "/reschedule"),
            rescheduleJson()),
        write("abrir a sala de teleconsulta", HttpMethod.POST, patientUrl(tele + "/join"), null),
        write("encerrar a teleconsulta", HttpMethod.POST, patientUrl(tele + "/end"), null),
        write("lançar cobrança", HttpMethod.POST, "/api/v1/billing/charges", chargeJson()),
        write(
            "registrar pagamento",
            HttpMethod.POST,
            "/api/v1/billing/charges/" + pendingChargeId + "/pay",
            paymentJson()),
        write(
            "cancelar cobrança",
            HttpMethod.POST,
            "/api/v1/billing/charges/" + chargeToCancelId + "/cancel",
            null));
  }

  /** As escritas do caminho feliz, em ordem: cria, corrige, depois exclui o que foi semeado. */
  private List<Call> linkedWriteCalls() {
    String evolution = "/consultations/" + consultationId + "/evolutions/" + evolutionId;
    String inPerson = "/appointments/" + inPersonAppointmentId;
    return List.of(
        write("registrar alergia", HttpMethod.POST, patientUrl("/allergies"), allergyJson()),
        write("excluir alergia", HttpMethod.DELETE, patientUrl("/allergies/" + allergyId), null),
        write("lançar medida", HttpMethod.POST, patientUrl("/measurements"), weightJson()),
        write(
            "corrigir medida",
            HttpMethod.PUT,
            patientUrl("/measurements/" + heightId),
            heightJson()),
        write(
            "calcular dose (peso recente)",
            HttpMethod.POST,
            patientUrl("/dose-calculations"),
            doseCalculationJson()),
        write("excluir medida", HttpMethod.DELETE, patientUrl("/measurements/" + heightId), null),
        write("registrar dose", HttpMethod.POST, patientUrl("/vaccines"), vaccineJson()),
        write("excluir dose", HttpMethod.DELETE, patientUrl("/vaccines/" + doseId), null),
        write("registrar marco", HttpMethod.POST, patientUrl("/milestones"), milestoneJson()),
        write("desmarcar marco", HttpMethod.DELETE, patientUrl("/milestones/HEAD_CONTROL"), null),
        write(
            "registrar consulta",
            HttpMethod.POST,
            patientUrl("/consultations"),
            consultationJson()),
        write(
            "escrever evolução",
            HttpMethod.POST,
            patientUrl("/consultations/" + consultationId + "/evolutions"),
            contentJson("Evolução")),
        write("editar rascunho", HttpMethod.PUT, patientUrl(evolution), contentJson("Editado")),
        write("assinar evolução", HttpMethod.POST, patientUrl(evolution + "/sign"), null),
        write(
            "adendo à evolução",
            HttpMethod.POST,
            patientUrl(evolution + "/addenda"),
            contentJson("Adendo")),
        write(
            "emitir prescrição", HttpMethod.POST, patientUrl("/prescriptions"), prescriptionJson()),
        write("enviar mensagem", HttpMethod.POST, patientUrl("/messages"), contentJson("Oi")),
        new Call(
            "enviar imagem",
            HttpMethod.POST,
            patientUrl("/messages/image"),
            null,
            new MockMultipartFile("file", "foto.png", "image/png", PNG)),
        write(
            "vincular responsável", HttpMethod.POST, patientUrl("/guardians"), guardianLinkJson()),
        write(
            "desvincular responsável",
            HttpMethod.DELETE,
            patientUrl("/guardians/" + guardianId),
            null),
        write("confirmar consulta", HttpMethod.POST, patientUrl(inPerson + "/confirm"), null),
        write(
            "remarcar consulta",
            HttpMethod.PUT,
            patientUrl(inPerson + "/reschedule"),
            rescheduleJson()),
        write("concluir consulta", HttpMethod.POST, patientUrl(inPerson + "/complete"), null),
        write("lançar cobrança", HttpMethod.POST, "/api/v1/billing/charges", chargeJson()),
        write(
            "registrar pagamento",
            HttpMethod.POST,
            "/api/v1/billing/charges/" + pendingChargeId + "/pay",
            paymentJson()),
        write(
            "cancelar cobrança",
            HttpMethod.POST,
            "/api/v1/billing/charges/" + chargeToCancelId + "/cancel",
            null));
  }

  private static Call read(String name, String url) {
    return new Call(name, HttpMethod.GET, url, null, null);
  }

  private static Call write(String name, HttpMethod method, String url, String json) {
    return new Call(name, method, url, json, null);
  }

  // Corpos JSON válidos de cada escrita.
  private String patientJson() {
    return "{\"fullName\": \"Sofia Alterada\", \"birthDate\": \"2025-05-10\", \"sex\": \"FEMALE\"}";
  }

  private String doctorJson() {
    return "{\"doctorId\": \"%s\"}".formatted(otherDoctor.getId());
  }

  private String scheduleJson() {
    return ("{\"scheduledAt\": \"%s\", \"modality\": \"IN_PERSON\", \"professionalId\": \"%s\"}")
        .formatted(Instant.now().plus(Duration.ofDays(5)), otherDoctor.getId());
  }

  private String allergyJson() {
    return "{\"substance\": \"Amoxicilina\", \"severity\": \"MILD\", \"recordedOn\": \"%s\"}"
        .formatted(LocalDate.now());
  }

  private String weightJson() {
    return "{\"type\": \"WEIGHT\", \"value\": 9.8, \"measuredOn\": \"%s\"}"
        .formatted(LocalDate.now());
  }

  private String heightJson() {
    return "{\"type\": \"HEIGHT\", \"value\": 76, \"measuredOn\": \"%s\"}"
        .formatted(LocalDate.now().minusDays(10));
  }

  private String vaccineJson() {
    return "{\"vaccineCode\": \"BCG\", \"doseNumber\": 1, \"appliedOn\": \"%s\"}"
        .formatted(LocalDate.now());
  }

  private String milestoneJson() {
    return "{\"milestoneCode\": \"SMILE\", \"achievedOn\": \"%s\"}".formatted(LocalDate.now());
  }

  private String consultationJson() {
    return "{\"type\": \"ACUTE\", \"occurredAt\": \"%s\", \"chiefComplaint\": \"Febre\"}"
        .formatted(Instant.now());
  }

  private static String contentJson(String content) {
    return "{\"content\": \"%s\"}".formatted(content);
  }

  private String prescriptionJson() {
    return """
        {"notes": "Uso por 3 dias", "items": [{"medicationName": "Ibuprofeno",
         "dosage": "4 gotas", "route": "ORAL", "frequency": "6/6h", "durationDays": 3}]}
        """;
  }

  private String doseCalculationJson() {
    return "{\"medicationName\": \"Paracetamol\", \"mgPerKg\": 10, \"maxSingleDoseMg\": 500}";
  }

  private String guardianLinkJson() {
    return "{\"guardianId\": \"%s\", \"relationship\": \"FATHER\", \"consentTermVersion\": \"v1\"}"
        .formatted(freeGuardianId);
  }

  private String rescheduleJson() {
    return "{\"scheduledAt\": \"%s\"}".formatted(Instant.now().plus(Duration.ofDays(3)));
  }

  private String chargeJson() {
    return "{\"patientId\": \"%s\", \"description\": \"Retorno\", \"amount\": 120}"
        .formatted(patient.getId());
  }

  private String paymentJson() {
    return "{\"method\": \"PIX\", \"payerName\": \"Maria\"}";
  }

  // =============================================================================================
  // Impressão digital do prontuário: todas as linhas da criança em cada tabela clínica (e nas
  // filhas delas). Comparar duas impressões prova que nada foi gravado, alterado ou apagado.
  // =============================================================================================
  private static final List<String> PATIENT_TABLES =
      List.of(
          "allergy",
          "measurement",
          "applied_vaccine",
          "achieved_milestone",
          "consultation",
          "prescription",
          "message",
          "guardian_patient_link",
          "patient_doctor_link",
          "appointment",
          "charge",
          "attachment",
          "daily_record");

  private Map<String, Object> fingerprint() {
    UUID id = patient.getId();
    Map<String, Object> state = new LinkedHashMap<>();
    state.put("patient", jdbc.queryForList("select * from patient where id = ?", id));
    for (String table : PATIENT_TABLES) {
      state.put(
          table,
          jdbc.queryForList("select * from " + table + " where patient_id = ? order by id", id));
    }
    state.put(
        "evolution",
        jdbc.queryForList(
            "select * from evolution where consultation_id in"
                + " (select id from consultation where patient_id = ?) order by id",
            id));
    state.put(
        "evolution_addendum",
        jdbc.queryForList(
            "select * from evolution_addendum where evolution_id in (select e.id from evolution e"
                + " join consultation c on c.id = e.consultation_id where c.patient_id = ?)"
                + " order by id",
            id));
    state.put(
        "prescription_item",
        jdbc.queryForList(
            "select * from prescription_item where prescription_id in"
                + " (select id from prescription where patient_id = ?) order by id",
            id));
    state.put(
        "telemedicine_session",
        jdbc.queryForList(
            "select * from telemedicine_session where appointment_id in"
                + " (select id from appointment where patient_id = ?) order by id",
            id));
    state.put(
        "receipt",
        jdbc.queryForList(
            "select * from receipt where charge_id in"
                + " (select id from charge where patient_id = ?) order by id",
            id));
    return state;
  }

  // =============================================================================================
  // Apoio: tokens, requisições e leitura do corpo.
  // =============================================================================================
  private ResultActions perform(Call call, Actor actor) throws Exception {
    return mvc.perform(call.build().with(as(actor)));
  }

  private String body(MockHttpServletRequestBuilder request, Actor actor) throws Exception {
    MvcResult result = mvc.perform(request.with(as(actor))).andExpect(status().isOk()).andReturn();
    return result.getResponse().getContentAsString();
  }

  private static List<String> ids(String json, String path) {
    return JsonPath.read(json, path);
  }

  private static BigDecimal decimal(String json, String path) {
    return new BigDecimal(String.valueOf((Object) JsonPath.read(json, path)));
  }

  private RequestPostProcessor as(Actor actor) {
    return switch (actor) {
      case ADMIN_DA_CLINICA -> staff(adminA, clinicA, Role.ADMIN);
      case SECRETARIA_DA_CLINICA -> staff(secretary, clinicA, Role.SECRETARIA);
      case MEDICO_VINCULADO -> staff(linkedDoctor, clinicA, Role.MEDICO);
      case MEDICO_SEM_VINCULO -> staff(otherDoctor, clinicA, Role.MEDICO);
      case ADMIN_DE_OUTRA_CLINICA -> staff(adminB, clinicB, Role.ADMIN);
      case FAMILIA_DA_CRIANCA -> family(familyAccount);
      case OUTRA_FAMILIA -> family(otherFamilyAccount);
    };
  }

  /** Token da equipe: id, papel e a clínica (que ativa o filtro de tenant). */
  private static RequestPostProcessor staff(User user, Clinic clinic, Role role) {
    return jwt()
        .jwt(
            b ->
                b.subject(user.getId().toString())
                    .claim("roles", List.of(role.name()))
                    .claim("clinic_id", clinic.getId().toString()))
        .authorities(new SimpleGrantedAuthority("ROLE_" + role.name()));
  }

  /** Token do app da família: a conta no subject e, de propósito, nenhuma clínica. */
  private static RequestPostProcessor family(UUID accountId) {
    return jwt()
        .jwt(b -> b.subject(accountId.toString()).claim("roles", List.of("RESPONSAVEL")))
        .authorities(new SimpleGrantedAuthority("ROLE_RESPONSAVEL"));
  }

  private String patientUrl(String suffix) {
    return "/api/v1/patients/" + patient.getId() + suffix;
  }

  private User user(Clinic clinic, String name, String tag, Role role) {
    return users.save(
        new User(clinic, name, name + "-" + tag + "@crescer.test", "x", Set.of(role)));
  }

  private static Guardian guardian(Clinic clinic, String name, String tag) {
    return new Guardian(
        clinic, name + " " + tag, null, name.toLowerCase() + "-" + tag + "@t.test", "11999990000");
  }

  private static GuardianAccount account(Guardian guardian, String tag) {
    return new GuardianAccount(guardian, "app-" + guardian.getEmail() + "-" + tag, "x");
  }

  private Charge charge(String description, String amount) {
    return new Charge(
        clinicA, patient, null, null, description, new BigDecimal(amount), null, adminA.getId());
  }
}
