# Testes de segurança — Crescer (backend)

Este documento descreve como o sistema é testado quanto à segurança, em duas frentes: a
verificação **automatizada** (no CI) e o **pentest manual** (executado em staging, antes de tratar
dado real). Padrões de referência: OWASP Top 10:2025, OWASP ASVS, e os requisitos de LGPD e
CFM/SBIS.

> Regra de ouro: o pentest manual só é executado **no próprio ambiente**, autorizado, em **staging**
> — nunca contra produção com dado de paciente real.

## 1. Verificação automatizada (CI)

Pipeline em `.github/workflows/` — bloqueia o merge quando aplicável.

| Camada | Ferramenta | Quando roda | Bloqueia? |
|---|---|---|---|
| SAST (bugs + segurança) | SpotBugs + FindSecBugs, PMD, Checkstyle | todo PR (`mvn verify`) | sim |
| Estilo/format | Spotless (google-java-format) | todo PR | sim |
| Cobertura de testes | JaCoCo (gate nos caminhos críticos) | todo PR | sim |
| Scan de segredos | gitleaks | todo push/PR | sim |
| SCA (dependências) | OWASP Dependency-Check | agendado / dispatch / push main | sim (CVSS alto) |
| Scan de imagem | Trivy | todo push/PR | sim (HIGH/CRITICAL com correção) |
| DAST (passivo) | OWASP ZAP baseline | agendado / dispatch | não (informativo) |

## 2. Pentest manual — checklist (OWASP Top 10:2025 + 7.4 do projeto)

Executar em staging e registrar o resultado na tabela da seção 3.

### A01 — Controle de acesso / IDOR (o mais crítico aqui)
- [ ] Acessar paciente de **outra clínica** trocando o ID na URL/payload → deve retornar 403/404.
- [ ] Acessar evolução/medida/anexo/prescrição de outro paciente → deve negar.
- [ ] Autorização vertical: secretária tentando ação de médico (assinar evolução, emitir
      prescrição, calcular dose) → deve negar.
- [ ] Baixar/excluir anexo de outra clínica trocando o ID → deve negar.

### A02 — Configuração de segurança
- [ ] Cabeçalhos presentes nas respostas: CSP, HSTS, X-Frame-Options, X-Content-Type-Options,
      Referrer-Policy, Permissions-Policy.
- [ ] CORS recusa origem desconhecida (preflight de origem não-allowlist → bloqueado).
- [ ] Perfil `prod` não vaza stacktrace/mensagem interna em erro.
- [ ] Actuator expõe apenas `health`/`info`.

### A03 — Cadeia de suprimentos
- [ ] Dependency-Check e Trivy sem HIGH/CRITICAL com correção pendente.
- [ ] `package-lock.json` e versões do `pom.xml` fixadas.

### A04 — Falhas criptográficas
- [ ] Senhas armazenadas com hash forte (BCrypt) — nunca em claro.
- [ ] TLS 1.2+/HSTS na borda; tokens só por header `Authorization`.

### A05 — Injeção / upload
- [ ] Entradas maliciosas em campos de texto (SQL/JPQL) → ORM com binding segura.
- [ ] XSS: payload em campos livres (evolução, mensagens, observações) → escapado na renderização.
- [ ] Upload: arquivo com extensão/tipo divergente do conteúdo real → rejeitado (magic bytes).
- [ ] Upload acima do teto (10 MB) → rejeitado.

### A07 — Falhas de autenticação
- [ ] Brute force de login → throttle/lockout dispara.
- [ ] Reuso de token após logout / troca de senha → inválido.
- [ ] MFA obrigatório para perfis clínicos.

### A08 / A09 / A10
- [ ] Log de auditoria é append-only e encadeado por hash (adulteração detectável).
- [ ] Eventos de segurança registrados sem dado sensível em claro.
- [ ] Erros falham fechado, com mensagem genérica ao cliente.

Ferramentas sugeridas: OWASP ZAP, Burp Suite Community, sqlmap (apenas contra os próprios
endpoints), Nikto.

## 3. Registro de execução

| Data | Versão/commit | Item | Resultado | Observação / correção |
|---|---|---|---|---|
| | | | | |

Anexar relatórios do ZAP/Burp em `docs/security-reports/` (não versionar dado sensível).
