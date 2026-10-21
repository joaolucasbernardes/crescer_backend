# syntax=docker/dockerfile:1

# ---------- Stage 1: build (Maven + JDK 21) ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Certificados extras de CA (inspeção TLS na rede de dev, ex.: Avast). Importados no
# truststore do JDK antes do build para o Maven baixar do Central. Em rede sem inspeção
# (CI), o diretório só tem .gitkeep e o passo é inócuo. Ver docker/certs/README.md.
COPY docker/certs/ /tmp/certs/
RUN set -eux; \
    for f in /tmp/certs/*.crt; do \
        [ -e "$f" ] || continue; \
        keytool -importcert -noprompt -trustcacerts \
            -alias "extra-$(basename "$f")" \
            -file "$f" \
            -keystore "$JAVA_HOME/lib/security/cacerts" \
            -storepass changeit; \
    done

# Camada de dependências separada para aproveitar cache quando só o código muda.
COPY pom.xml ./
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline

COPY src ./src
COPY config ./config
RUN --mount=type=cache,target=/root/.m2 mvn -B -q clean package -DskipTests; \
    cp target/*.jar /build/app.jar

# ---------- Stage 2: runtime (JRE 21 slim) ----------
FROM eclipse-temurin:21-jre AS runtime
WORKDIR /app

# Rodar como usuário sem privilégio (nunca root). O pebble (gerenciador de serviços que a base
# Ubuntu embute fora do dpkg, sem atualização via apt) não é usado aqui: sai da imagem para não
# carregar as CVEs da stdlib Go dele.
RUN groupadd --system --gid 10001 crescer \
    && useradd --system --uid 10001 --gid crescer --no-create-home crescer \
    && rm -f /usr/bin/pebble

COPY --from=build /build/app.jar /app/app.jar
RUN chown -R crescer:crescer /app
USER crescer

EXPOSE 8080
# egd=/dev/urandom evita o bloqueio de entropia do SecureRandom no primeiro handshake TLS
# (cold start em container), que fazia a busca externa de medicamento estourar o timeout.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -Djava.security.egd=file:/dev/urandom"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
