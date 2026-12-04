# Etapa 1: Compilación con Maven Wrapper y Java 21
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B dependency:go-offline

COPY src/ src/
RUN ./mvnw -B clean package -DskipTests

# Etapa 2: Imagen de ejecución limpia con jar fijo
FROM eclipse-temurin:21-jre
WORKDIR /app

ENV TZ=America/Mexico_City
EXPOSE 8080

COPY --from=build /app/target/ti-desk-0.0.1-SNAPSHOT.jar app.jar

ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-jar", "/app/app.jar"]