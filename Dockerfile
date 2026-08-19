# 1. Aşama: Build (JDK ile JAR üretme)
FROM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /app

# Maven wrapper ve pom.xml kopyala (Dependency cache için)
COPY .mvn/ .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw
RUN ./mvnw dependency:go-offline -B

# Kaynak kodları kopyala ve derle
COPY src ./src
RUN ./mvnw clean package -DskipTests -B

# 2. Aşama: Production Runner (Hafif JRE)
FROM eclipse-temurin:21-jre-alpine AS runner
WORKDIR /app

ENV SPRING_PROFILES_ACTIVE=prod

# Non-root güvenli kullanıcı oluştur
RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring

COPY --from=builder /app/target/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]