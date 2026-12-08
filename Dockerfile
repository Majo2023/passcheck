# syntax=docker/dockerfile:1

# =========================================================
# Étape 1 : compilation (image lourde, jetée après le build)
# =========================================================
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /workspace

# Le wrapper Maven et le pom d'abord, le code ensuite :
# Docker réutilise ainsi ses couches tant que le pom ne change pas.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY src/ src/

# Le cache /root/.m2 est conservé d'un build à l'autre (BuildKit).
# Les tests sont lancés par la CI avant le build Docker, d'où -DskipTests.
RUN --mount=type=cache,target=/root/.m2 \
    chmod +x mvnw && ./mvnw -B -q package -DskipTests

# =========================================================
# Étape 2 : exécution (image légère, la seule publiée)
# =========================================================
FROM eclipse-temurin:21-jre-alpine

LABEL org.opencontainers.image.source="https://github.com/Majo2023/passcheck" \
      org.opencontainers.image.description="PassCheck - API d'evaluation de mots de passe"

# Correctifs de sécurité du système + utilisateur sans privilèges.
# UID/GID fixes (10001) : ils ne changent pas d'un build à l'autre.
RUN apk upgrade --no-cache \
 && addgroup -S -g 10001 app \
 && adduser -S -u 10001 -G app -H -s /sbin/nologin app

WORKDIR /app

# Le JAR appartient à root : l'utilisateur app peut le lire, pas le modifier.
COPY --from=build /workspace/target/*.jar app.jar

# UID numérique (et non le nom "app") : Kubernetes peut alors vérifier
# que le conteneur ne tourne pas en root (runAsNonRoot).
USER 10001:10001

EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=3s --start-period=20s --retries=3 \
    CMD wget -qO- http://localhost:8080/health || exit 1

# La JVM prend au plus 75 % de la mémoire allouée au conteneur.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
