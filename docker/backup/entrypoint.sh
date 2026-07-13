#!/bin/sh
# Agendador do serviço de backup. Laço próprio (sem cron/apt) — zero dependência de rede no build,
# portanto reprodutível. Faz um backup inicial (opcional) e depois roda diariamente no horário
# configurado, com um teste de restauração semanal.
set -eu

: "${BACKUP_DIR:=/backups}"
: "${BACKUP_TIME_UTC:=03:00}"
: "${BACKUP_ON_START:=true}"
: "${VERIFY_WEEKDAY:=7}" # 1=segunda … 7=domingo (date -u +%u)

log() { echo "[db-backup] $(date -u +%FT%TZ) $*"; }

if [ -z "${BACKUP_ENCRYPTION_KEY:-}" ]; then
  log "FATAL: defina CRESCER_BACKUP_ENCRYPTION_KEY (>= 16 caracteres)."
  log "Backup de prontuário de criança nunca é gravado em claro (P-02/P-07)."
  exit 1
fi
mkdir -p "$BACKUP_DIR"

seconds_until() { # $1 = HH:MM UTC
  now=$(date -u +%s)
  t=$(date -u -d "today $1" +%s 2>/dev/null || date -u -d "$1" +%s)
  [ "$t" -le "$now" ] && t=$(date -u -d "tomorrow $1" +%s)
  echo $((t - now))
}

if [ "$BACKUP_ON_START" = "true" ]; then
  log "backup inicial…"
  backup.sh || log "AVISO: backup inicial falhou (o banco pode ainda estar subindo)."
fi

if [ -n "${BACKUP_INTERVAL_SECONDS:-}" ]; then
  log "modo intervalo: a cada ${BACKUP_INTERVAL_SECONDS}s (para teste/dev)."
  while true; do
    sleep "$BACKUP_INTERVAL_SECONDS"
    backup.sh || log "AVISO: backup falhou."
  done
else
  log "modo diário: ${BACKUP_TIME_UTC} UTC; teste de restauração no dia ${VERIFY_WEEKDAY}."
  while true; do
    s=$(seconds_until "$BACKUP_TIME_UTC")
    log "próximo backup em ${s}s."
    sleep "$s"
    backup.sh || log "AVISO: backup falhou."
    if [ "$(date -u +%u)" = "$VERIFY_WEEKDAY" ]; then
      verify-restore.sh || log "AVISO: teste de restauração falhou."
    fi
  done
fi
