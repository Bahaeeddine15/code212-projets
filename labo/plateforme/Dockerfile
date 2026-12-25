# Instance de suivi du labo, compilée une fois au démarrage.
FROM maven:3.9-eclipse-temurin-21 AS construction
WORKDIR /src
COPY pom.xml .
COPY src/main src/main
RUN mvn -B -ntp -Dmaven.test.skip=true -Dcyclonedx.skip=true package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=construction /src/target/lib lib
COPY --from=construction /src/target/code212-projets.jar .
ENV HOTE=0.0.0.0
USER 10001
ENTRYPOINT ["java", "-jar", "code212-projets.jar"]
