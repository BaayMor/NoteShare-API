# --- Etape 1 : compilation dans une image Maven ------------------------------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Cache des dependances Maven
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

# Code source puis packaging
COPY src ./src
RUN mvn -B -q clean package -DskipTests

# --- Etape 2 : image d'execution minimale ------------------------------------
FROM eclipse-temurin:21-jre-alpine

# Utilisateur non privilegie (bonne pratique securite)
# apk upgrade : applique les correctifs de securite des paquets Alpine (openssl, etc.)
RUN apk upgrade --no-cache \
 && addgroup -S app && adduser -S app -G app

WORKDIR /app
COPY --from=build /build/target/noteshare-api-*.jar app.jar

USER app
EXPOSE 8080

# Healthcheck applicatif (utilise par docker compose et par l'orchestrateur)
HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
