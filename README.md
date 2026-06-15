# Crescer — Backend

API REST do **Crescer**, sistema de gestão clínica para pediatras. Construída em
**Java 21 + Spring Boot 3**, com PostgreSQL, Redis e storage S3-compatível (MinIO).

> Prontuário de criança é dado sensível. Segurança, privacidade (LGPD) e auditabilidade
> são requisitos de primeira classe, não funcionalidades opcionais.

## Stack

- **Java 21 (LTS)** + **Spring Boot 3** (Spring Web, Spring Data JPA, Validation, Actuator)
- **PostgreSQL 16** + **Flyway** (migrations versionadas)
- **Redis** (cache/sessões/filas)
- **MinIO** (armazenamento S3-compatível de anexos clínicos)
- **Maven** (com wrapper), testes com **JUnit 5** + **Testcontainers**

## Rodando em desenvolvimento

Pré-requisitos: **Docker** e **Docker Compose**.

```bash
cp .env.example .env   # ajuste os segredos locais
docker compose up -d --build
```

A API sobe em `http://localhost:8080`:

- `GET /actuator/health` → estado da aplicação
- `GET /api/v1/ping` → smoke test da API

Serviços auxiliares: PostgreSQL em `5432`, Redis em `6379`, MinIO em `9000`
(console em `9001`).

## Build e testes (sem Docker)

Requer JDK 21.

```bash
./mvnw clean verify     # compila, roda testes (Testcontainers sobe o PostgreSQL)
./mvnw spring-boot:run  # exige PostgreSQL/Redis acessíveis (ver .env)
```

## Estrutura

```
src/main/java/br/com/crescer/backend
  ├── CrescerBackendApplication.java   # entrypoint
  └── common/web                       # endpoints transversais (ex.: ping)
src/main/resources
  ├── application.yml                  # configuração (datasource, redis, flyway, actuator)
  └── db/migration                     # migrations Flyway (V{n}__descricao.sql)
```

## Notas de ambiente

Em redes com **inspeção TLS** (alguns antivírus/proxies), o build em container pode falhar
ao baixar dependências. Veja [`docker/certs/README.md`](docker/certs/README.md).

O arquivo `.env` (segredos reais) **nunca** é versionado — apenas `.env.example`.
