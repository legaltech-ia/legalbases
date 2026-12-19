# ── Stage 1: build ──────────────────────────────────────────────────────────
FROM eclipse-temurin:21-jdk-alpine AS builder

RUN apk add --no-cache maven

WORKDIR /app

COPY pom.xml ./
RUN mvn dependency:go-offline

# lombok.config lleva copyableAnnotations para @Qualifier; sin el, Lombok tira el
# qualifier del constructor generado y Spring inyecta por tipo. Va despues de
# dependency:go-offline para no invalidar la capa de dependencias.
COPY lombok.config ./

COPY src ./src
RUN mvn package -DskipTests

# ── Stage 2: runtime ────────────────────────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup
USER appuser

COPY --from=builder /app/target/*.jar app.jar

EXPOSE 8082

ENTRYPOINT ["java", "-jar", "app.jar"]
