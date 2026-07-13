# Sidecar de backup do banco. Reusa a imagem oficial do PostgreSQL (Debian), que já traz
# pg_dump/pg_restore compatíveis com o servidor e o openssl para cifrar em repouso — sem instalar
# nada (build reprodutível, sem dependência de rede). Agenda por laço próprio (sem cron).
FROM postgres:16

COPY backup.sh restore.sh verify-restore.sh entrypoint.sh /usr/local/bin/
RUN chmod +x /usr/local/bin/backup.sh /usr/local/bin/restore.sh \
  /usr/local/bin/verify-restore.sh /usr/local/bin/entrypoint.sh

# Não roda o Postgres — apenas o agendador de backup.
ENTRYPOINT ["/usr/local/bin/entrypoint.sh"]
