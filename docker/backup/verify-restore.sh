#!/bin/sh
# Teste de restauração: restaura o backup mais recente num banco descartável e confere que o schema
# voltou (migrations do Flyway aplicadas). Prova que o backup é restaurável, sem tocar no banco de
# produção. Deixa o ambiente limpo ao final (Seções 7.2 e 13: "restauração testada").
set -eu

: "${POSTGRES_HOST:=postgres}"
: "${POSTGRES_PORT:=5432}"
: "${POSTGRES_USER:=crescer}"
: "${BACKUP_DIR:=/backups}"

log() { echo "[verify] $(date -u +%FT%TZ) $*"; }

latest=$(ls -1t "$BACKUP_DIR"/crescer-*.dump.enc 2>/dev/null | head -n1 || true)
[ -n "$latest" ] || { log "ERRO: nenhum backup encontrado em $BACKUP_DIR"; exit 1; }
log "backup mais recente: $latest"

verify_db="crescer_restore_check_$(date -u +%Y%m%d%H%M%S)"

createdb -h "$POSTGRES_HOST" -p "$POSTGRES_PORT" -U "$POSTGRES_USER" "$verify_db"
cleanup() {
  dropdb -h "$POSTGRES_HOST" -p "$POSTGRES_PORT" -U "$POSTGRES_USER" --if-exists "$verify_db" \
    >/dev/null 2>&1 || true
}
trap cleanup EXIT INT TERM

restore.sh "$latest" "$verify_db"

migrations=$(psql -h "$POSTGRES_HOST" -p "$POSTGRES_PORT" -U "$POSTGRES_USER" -d "$verify_db" \
  -tAc "select count(*) from flyway_schema_history where success" 2>/dev/null || echo 0)
migrations=$(echo "$migrations" | tr -d '[:space:]')
log "migrations aplicadas no restore: ${migrations:-0}"

if [ -z "$migrations" ] || [ "$migrations" -lt 1 ]; then
  log "FALHOU: schema restaurado está vazio."
  exit 1
fi
log "OK — backup restaurável ($migrations migrations; banco descartável '${verify_db}' removido)."
