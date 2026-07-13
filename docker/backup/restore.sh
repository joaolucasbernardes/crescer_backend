#!/bin/sh
# Restaura um backup cifrado do Crescer para um banco alvo.
# Uso: restore.sh <arquivo.dump.enc> [banco_alvo]
# Confere o checksum, decifra e aplica com pg_restore (--clean --if-exists).
set -eu

file="${1:?uso: restore.sh <arquivo.dump.enc> [banco_alvo]}"
target_db="${2:-${POSTGRES_DB:-crescer}}"
: "${POSTGRES_HOST:=postgres}"
: "${POSTGRES_PORT:=5432}"
: "${POSTGRES_USER:=crescer}"

log() { echo "[restore] $(date -u +%FT%TZ) $*"; }

[ -f "$file" ] || { log "ERRO: arquivo não encontrado: $file"; exit 1; }
if [ -z "${BACKUP_ENCRYPTION_KEY:-}" ]; then
  log "ERRO: BACKUP_ENCRYPTION_KEY ausente — não há como decifrar."
  exit 1
fi

if [ -f "${file}.sha256" ]; then
  log "conferindo checksum"
  ( cd "$(dirname "$file")" && sha256sum -c "$(basename "$file").sha256" ) \
    || { log "ERRO: checksum não confere (arquivo corrompido/adulterado)"; exit 1; }
fi

plain="$(mktemp)"
trap 'rm -f "$plain"' EXIT INT TERM

log "decifrando"
openssl enc -d -aes-256-cbc -pbkdf2 -iter 200000 \
  -in "$file" -out "$plain" -pass env:BACKUP_ENCRYPTION_KEY

log "restaurando em '${target_db}'"
pg_restore -h "$POSTGRES_HOST" -p "$POSTGRES_PORT" -U "$POSTGRES_USER" \
  -d "$target_db" --clean --if-exists --no-owner --no-privileges "$plain"

log "restauração concluída em '${target_db}'."
