# =====================================================================
#  Image Docker du backend Courvoiturage (Spring Boot 4 / Java 21)
#  Utilisée par Render ou Koyeb : ils construisent l'image depuis GitHub.
# =====================================================================

# ---------- Étape 1 : compilation avec Maven ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# Dépendances d'abord (mises en cache tant que pom.xml ne change pas)
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

# Code source puis création du .jar (tests ignorés pour accélérer le build)
COPY src ./src
RUN mvn -B -q -DskipTests package

# ---------- Étape 2 : image d'exécution légère ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Utilisateur non-root (sécurité)
RUN useradd --system --create-home spring
USER spring

COPY --from=build /app/target/*.jar app.jar

# Profil production + réglages mémoire pour une petite instance (512 Mo de RAM)
ENV SPRING_PROFILES_ACTIVE=prod
ENV JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -Xss512k -XX:TieredStopAtLevel=1 -Djava.security.egd=file:/dev/./urandom"

# Render/Koyeb injectent PORT ; 8082 par défaut
EXPOSE 8082

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
