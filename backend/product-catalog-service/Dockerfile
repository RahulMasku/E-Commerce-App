FROM eclipse-temurin:25-jdk-alpine AS builder
WORKDIR /workspace

COPY mvnw pom.xml ./
COPY .mvn .mvn
COPY api-gateway/pom.xml api-gateway/pom.xml
COPY auth-service/pom.xml auth-service/pom.xml
COPY customer-service/pom.xml customer-service/pom.xml
COPY product-catalog-service/pom.xml product-catalog-service/pom.xml
COPY inventory-service/pom.xml inventory-service/pom.xml
COPY cart-service/pom.xml cart-service/pom.xml
COPY order-service/pom.xml order-service/pom.xml
COPY notification-service/pom.xml notification-service/pom.xml
COPY delivery-service/pom.xml delivery-service/pom.xml

COPY product-catalog-service/src product-catalog-service/src
RUN --mount=type=cache,target=/root/.m2 chmod +x mvnw && ./mvnw -B -pl product-catalog-service -am package -DskipTests

FROM eclipse-temurin:25-jre-alpine
WORKDIR /app
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
COPY --from=builder /workspace/product-catalog-service/target/*.jar app.jar
RUN chown -R appuser:appgroup /app
USER appuser

EXPOSE 8083
HEALTHCHECK --interval=15s --timeout=5s --retries=8 --start-period=30s \
  CMD wget --quiet --tries=1 --spider http://127.0.0.1:8083/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]