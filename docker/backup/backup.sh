#!/bin/sh
# Backup cifrado do banco do Crescer.
# Faz pg_dump (formato custom, comprimido), cifra em AES-256 (PBKDF2) e grava em $BACKUP_DIR com
# checksum SHA-256 e retenção por dias. Falha fechado se não houver chave: backup de prontuário de
# criança nunca é gravado em claro (P-02/P-07).
set -eu

: "${POSTGRES_HOST:=postgres}"
: "${POSTGRES_PORT:=5432}"
: "${POSTGRES_DB:=crescer}"
: "${POSTGRES_USER:=crescer}"
: "${BACKUP_DIR:=/backups}"
: "${BACKUP_RETENTION_DAYS:=14}"

log() { echo "[backup] $(date -u +%FT%TZ) $*"; }

if [ -z "${BACKUP_ENCRYPTION_KEY:-}" ]; then
  log "ERRO: BACKUP_ENCRYPTION_KEY ausente — abortando sem gravar (fail-closed)."
  exit 1
fi

mkdir -p "$BACKUP_DIR"
ts=$(date -u +%Y%m%dT%H%M%SZ)
base="crescer-${POSTGRES_DB}-${ts}"
plain="$(mktemp)"
enc="${BACKUP_DIR}/${base}.dump.enc"

cleanup() { rm -f "$plain"; }
trap cleanup EXIT INT TERM

log "iniciando pg_dump de ${POSTGRES_DB}@${POSTGRES_HOST}:${POSTGRES_PORT}"
pg_dump -h "$POSTGRES_HOST" -p "$POSTGRES_PORT" -U "$POSTGRES_USER" -d "$POSTGRES_DB" \
  --format=custom --compress=6 --file="$plain"

log "cifrando (AES-256-CBC, PBKDF2)"
openssl enc -aes-256-cbc -pbkdf2 -iter 200000 -salt \
  -in "$plain" -out "$enc" -pass env:BACKUP_ENCRYPTION_KEY

( cd "$BACKUP_DIR" && sha256sum "${base}.dump.enc" > "${base}.dump.enc.sha256" )
log "gravado ${enc} ($(du -h "$enc" | cut -f1))"

# Retenção: remove backups (e checksums) mais antigos que N dias.
find "$BACKUP_DIR" -maxdepth 1 -name 'crescer-*.dump.enc*' -type f \
  -mtime +"$BACKUP_RETENTION_DAYS" -exec rm -f {} + 2>/dev/null || true
log "retenção aplicada (> ${BACKUP_RETENTION_DAYS} dias); backups atuais: $(ls -1 "$BACKUP_DIR"/crescer-*.dump.enc 2>/dev/null | wc -l | tr -d ' ')"

# Cópia offsite (opcional, tipicamente só em produção): se um comando de envio estiver configurado,
# empurra o arquivo cifrado + checksum. Gancho documentado — ver docs/BACKUP-RESTORE.md.
if [ -n "${BACKUP_OFFSITE_CMD:-}" ]; then
  log "enviando cópia offsite"
  sh -c "$BACKUP_OFFSITE_CMD \"$enc\" \"$enc.sha256\"" || log "AVISO: cópia offsite falhou"
fi

log "concluído."
