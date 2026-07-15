# Plano de resposta a incidentes de segurança e privacidade

Runbook operacional para incidentes que envolvam (ou possam envolver) dados pessoais tratados pelo
Crescer — em especial dados de saúde de crianças, que a LGPD classifica como **dados pessoais
sensíveis** com agravante de titular menor (art. 5º, II; art. 11; art. 14).

> Este documento é orientação técnica e operacional, não parecer jurídico. Antes de operação com
> pacientes reais, revisar com profissional de direito digital/saúde e nomear formalmente o
> Encarregado (DPO).

---

## 1. Escopo e definições

**Incidente de segurança**: qualquer evento, confirmado ou suspeito, que comprometa a
confidencialidade, integridade ou disponibilidade de dados do sistema. Exemplos no nosso contexto:

- acesso não autorizado a prontuário (IDOR, credencial vazada, abuso de perfil interno);
- vazamento de dados (dump de banco, backup exposto, log com dado sensível);
- ransomware/perda de disponibilidade do banco ou dos backups;
- adulteração de registro clínico ou da trilha de auditoria;
- comprometimento de dependência (supply chain) ou da infraestrutura;
- perda/roubo de dispositivo com sessão ativa.

**Incidente com dado pessoal** é o subconjunto que atinge dados de titulares (responsáveis e
crianças). É esse subconjunto que dispara as obrigações de comunicação da LGPD (art. 48).

## 2. Papéis e contatos

| Papel | Responsabilidade | Quem |
|---|---|---|
| Coordenador do incidente | Conduz o runbook, decide contenção, aprova comunicação | (definir — hoje: o desenvolvedor/operador) |
| Encarregado (DPO) | Interlocução com ANPD e titulares (art. 41) | (nomear antes de operação real) |
| Contato técnico de infraestrutura | Acesso a servidores, banco, backups | (definir) |
| Apoio jurídico | Revisão das comunicações e do enquadramento legal | (contratar sob demanda) |

Manter esta tabela preenchida e atualizada é pré-requisito para operação com paciente real.

## 3. Severidade

| Nível | Critério | Exemplos | Primeira resposta |
|---|---|---|---|
| **SEV-1** | Dado sensível exposto ou suspeita forte de exposição; perda de integridade clínica | dump de banco exfiltrado; acesso IDOR confirmado a prontuário alheio; adulteração de evolução | Imediata, 24/7 |
| **SEV-2** | Comprometimento sem evidência de exposição de dado sensível | credencial interna vazada e revogada antes de uso; vulnerabilidade crítica explorável descoberta em produção | Em horas |
| **SEV-3** | Evento de segurança contido pelos controles | brute force bloqueado pelo rate limit; scan externo; dependência com CVE sem exploração | Próximo dia útil |

Na dúvida entre dois níveis, tratar pelo mais grave (fail-closed também na classificação).

## 4. Detecção — de onde um incidente aparece

- **Trilha de auditoria** (`log_auditoria`, append-only encadeada por hash): acessos fora de padrão,
  sequência de 403/404 em ids variados (tentativa de IDOR), acessos em horário atípico.
- **Métricas e logs** (`/actuator/prometheus`, logs estruturados com `requestId`): picos de falha de
  login, erros 5xx em série, tráfego anômalo.
- **Job de backup** (`db-backup`): falha de backup ou do teste de restauração semanal.
- **Pipeline de segurança do CI**: gitleaks (segredo commitado), Dependency-Check/Trivy (CVE),
  ZAP (falha nova de DAST).
- **Aviso externo**: usuário, responsável, pesquisador de segurança, provedor de hospedagem.

## 5. Resposta — passo a passo

Registrar **cada passo com data/hora (UTC) e autor** em um documento do incidente (`docs/incidents/`
no formato `AAAA-MM-DD-resumo.md`, repositório privado ou cofre — nunca com dado pessoal em claro).

### 5.1 Triagem (primeira hora)

1. Registrar o que se sabe: fonte da detecção, sistemas afetados, janela de tempo estimada.
2. Classificar severidade (Seção 3) e o enquadramento: envolve dado pessoal? Qual volume? Há
   dado sensível (saúde) exposto?
3. Preservar evidências **antes** de qualquer limpeza: cópia dos logs relevantes, export da trilha
   de auditoria do período, snapshot do estado (contêineres, banco, disco) quando viável.

### 5.2 Contenção

Ordem de preferência: conter sem destruir evidência.

- **Credencial/sessão comprometida**: desativar o usuário (`/admin/users` → inativar), trocar a
  senha e revogar todos os refresh tokens (a troca de senha já revoga as sessões); reiniciar o MFA.
- **Conta de responsável comprometida**: desabilitar a `guardian_account`; comunicar o responsável
  por canal alternativo (telefone do cadastro).
- **Vulnerabilidade explorável em produção**: retirar a rota/feature do ar (feature flag, regra no
  proxy) ou, em SEV-1 sem alternativa, tirar o sistema do ar — indisponibilidade programada é
  preferível a vazamento contínuo.
- **Segredo vazado** (chave JWT, chave do backup, credencial de banco): rotacionar imediatamente;
  a rotação da chave JWT derruba todas as sessões (aceitável e desejado em SEV-1).
- **Banco/infra comprometidos**: isolar a rede do host, congelar os backups existentes (proteger de
  sobrescrita/criptografia por ransomware) antes de qualquer restauração.

### 5.3 Erradicação e recuperação

1. Identificar e fechar a causa raiz (patch, correção de código com teste de regressão, hardening).
2. Restaurar a partir de backup íntegro quando houver perda/adulteração (runbook em
   [BACKUP-RESTORE.md](BACKUP-RESTORE.md)); validar com o teste de restauração antes de religar.
3. Rotacionar todo segredo que passou perto do incidente, mesmo sem prova de exposição.
4. Religar monitorando: os indicadores da Seção 4 no período pós-retorno.

### 5.4 Avaliação de risco ao titular

Para decidir a comunicação (Seção 6), responder por escrito no documento do incidente:

- Quais dados foram (ou podem ter sido) acessados? De quantos titulares? Há criança entre eles?
- O dado estava cifrado ou tokenizado de forma que o acesso não o revele?
- Há evidência de exfiltração ou apenas de acesso potencial?
- Que dano o titular pode sofrer (discriminação, exposição de condição de saúde, fraude)?

## 6. Notificação (LGPD, art. 48)

O controlador deve comunicar à **ANPD** e ao **titular** os incidentes que possam acarretar
**risco ou dano relevante** aos titulares. Dado de saúde de criança exposto deve ser tratado, por
padrão, como risco relevante — na dúvida, **notificar**.

- **Prazo**: o regulamento de comunicação de incidentes da ANPD (Resolução CD/ANPD nº 15/2024) fixa
  **3 dias úteis** a partir do conhecimento de que o incidente afetou dados pessoais. Confirmar a
  norma vigente no momento do incidente.
- **Canal**: formulário de comunicação de incidente no site da ANPD (gov.br/anpd), assinado pelo
  Encarregado.
- **Conteúdo mínimo** (art. 48, §1º): descrição da natureza dos dados afetados; titulares
  envolvidos (quantidade, se há crianças); medidas técnicas de proteção que existiam (citar
  criptografia em repouso, controle de acesso, auditoria); riscos ao titular; medidas adotadas e em
  curso; se a comunicação foi feita em etapas, o porquê.
- **Titulares**: comunicar os responsáveis legais das crianças afetadas em linguagem clara e
  direta — o que aconteceu, o que foi exposto, o que já foi feito, o que o responsável deve fazer
  (ex.: trocar senha), canal de contato. Sem eufemismo e sem jargão.
- **Registro**: mesmo quando se avaliar que **não** há risco relevante (sem obrigação de
  notificar), registrar o incidente e a justificativa da decisão — a ANPD pode requisitar depois.

## 7. Pós-incidente

Em até 5 dias úteis após o encerramento, escrever o pós-mortem no documento do incidente:

1. Linha do tempo consolidada (detecção → contenção → recuperação → notificações).
2. Causa raiz e por que os controles existentes não bloquearam.
3. Ações corretivas com dono e prazo (código, infra, processo) — cada uma vira issue.
4. O que a detecção precisava ter visto antes (nova métrica/alerta?).
5. Revisão deste runbook: o que faltou aqui durante a resposta.

## 8. Prontidão — o que manter sempre válido

- [ ] Tabela de papéis/contatos (Seção 2) preenchida.
- [ ] Encarregado (DPO) nomeado e divulgado (site/termo de uso) antes de operação real.
- [ ] Backup cifrado rodando e teste de restauração semanal verde (ver BACKUP-RESTORE.md).
- [ ] Segredo de produção rotacionável sem deploy (variáveis de ambiente/cofre).
- [ ] Export da trilha de auditoria testado (consulta por período e por ator).
- [ ] Simulação anual de incidente (tabletop): sortear um cenário da Seção 1 e percorrer o runbook.
