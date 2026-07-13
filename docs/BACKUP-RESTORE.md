# Backup e restauração — Crescer (backend)

Prontuário de criança é o dado mais sensível do sistema: perdê-lo é inaceitável e reter cópia em
claro é proibido. Este documento descreve o backup automatizado e cifrado do banco, a **restauração
testada** e o que precisa ser ligado em produção (cópia offsite). Atende às Seções 7.2 (A04/A08) e
13 do `claude.md`.

## Visão geral

Um serviço isolado (`db-backup`, sidecar no `docker-compose.yml`) cuida do banco de forma
desacoplada da API — se a aplicação cair, os backups continuam. Ele:

- roda `pg_dump` (formato custom, comprimido) no horário configurado;
- **cifra em repouso** com AES-256-CBC (PBKDF2, 200k iterações, salt aleatório) via OpenSSL;
- grava um checksum **SHA-256** ao lado de cada arquivo (detecta corrupção/adulteração);
- aplica **retenção** por dias (remove os mais antigos);
- executa um **teste de restauração semanal** num banco descartável, provando que o backup volta;
- opcionalmente envia uma **cópia offsite** (gancho a configurar em produção).

A imagem reusa a oficial do PostgreSQL (Debian): traz `pg_dump`/`pg_restore` compatíveis com o
servidor e o `openssl`, **sem instalar nada** (build reprodutível, sem dependência de rede).

## Segredo (obrigatório)

A chave de criptografia (`CRESCER_BACKUP_ENCRYPTION_KEY`) **nunca** é versionada (P-04) e mora só no
`.env`/cofre. Sem ela o serviço **falha fechado**: não grava backup em claro.

```bash
# gerar uma chave forte
openssl rand -base64 32
# colar em .env
CRESCER_BACKUP_ENCRYPTION_KEY=<valor gerado>
```

> Guarde a chave **fora** do servidor de banco. Um backup cifrado sem a chave é irreversível — se
> perder a chave, perde o backup.

## Operação

```bash
# subir o serviço (junto do restante do stack)
docker compose up -d db-backup

# acompanhar (backup inicial + agenda)
docker compose logs -f db-backup

# forçar um backup agora
docker compose exec db-backup backup.sh

# rodar o teste de restauração agora (restaura num banco descartável e o remove)
docker compose exec db-backup verify-restore.sh

# listar os backups existentes
docker compose exec db-backup ls -lh /backups
```

Agendamento: por padrão um backup diário às `CRESCER_BACKUP_TIME_UTC` (UTC) e o teste de restauração
no dia `CRESCER_BACKUP_VERIFY_WEEKDAY` (1=seg … 7=dom). Para demonstrar ao vivo, defina
`CRESCER_BACKUP_INTERVAL_SECONDS` (ex.: `60`) e o serviço passa a rodar em intervalo fixo.

## Restauração (recuperação real)

```bash
# 1. identifique o arquivo desejado
docker compose exec db-backup ls -lh /backups

# 2. restaure num banco (o padrão é o próprio 'crescer' — cuidado, sobrescreve)
#    prefira restaurar antes num banco novo e validar
docker compose exec db-backup \
  restore.sh /backups/crescer-crescer-<timestamp>.dump.enc crescer_recuperado
```

`restore.sh` confere o checksum, decifra e aplica com `pg_restore --clean --if-exists`. Restaurar por
cima do banco em uso derruba as conexões da aplicação — pare a API antes, ou restaure num banco novo
e faça a virada com a API parada.

## Restauração testada (compliance)

O `verify-restore.sh` é a evidência de que o backup **volta**: restaura o mais recente num banco
`crescer_restore_check_*` temporário, confere que as migrations do Flyway estão presentes e **descarta
o banco** ao final. Roda semanalmente sozinho e pode ser chamado a qualquer momento. Registre o
resultado no relatório de operação — é o item "restauração testada periodicamente" das Seções 7.2/13.

## Cópia offsite (⚠️ ligar em produção)

Backup só no mesmo servidor não protege contra perda do servidor. Em produção, aponte
`CRESCER_BACKUP_OFFSITE_CMD` para um comando que recebe `"<arquivo.enc>"` e `"<arquivo.enc.sha256>"`
e os envia para **fora** da máquina — o arquivo já vai cifrado, então o destino não vê dado em claro.
Exemplos (as credenciais do destino entram por env/cofre, nunca no repo):

```bash
# S3 (aws-cli): CRESCER_BACKUP_OFFSITE_CMD=
sh -c 'aws s3 cp "$1" s3://meu-bucket-backups/ && aws s3 cp "$2" s3://meu-bucket-backups/' _

# rclone (qualquer provedor): CRESCER_BACKUP_OFFSITE_CMD=
sh -c 'rclone copy "$1" remoto:backups && rclone copy "$2" remoto:backups' _
```

Requer a CLI do provedor na imagem do sidecar e as credenciais do destino — por isso fica **desligado
por padrão** e é um passo explícito de produção.

## Pendências de produção

- **Cópia offsite**: desligada até `CRESCER_BACKUP_OFFSITE_CMD` + credenciais serem configurados.
- **Hospedagem no Brasil** (LGPD): o destino offsite deve respeitar a política de dados de saúde.
- **Alertas**: encadear a falha de backup/verify à observabilidade (Prometheus/alertas) para avisar
  quando um backup ou o teste de restauração falhar.
- **Restauração em instância isolada**: o teste usa um banco descartável no mesmo servidor; em
  produção, valide periodicamente também a restauração num host separado (recuperação de desastre).
