# À construire après « mvn clean verify » : l'image contient le JAR testé, sans recompilation.
FROM eclipse-temurin:17-jre
ARG APP_COMMIT=local
ARG APP_BUILD=local
LABEL org.opencontainers.image.revision=$APP_COMMIT
ENV APP_COMMIT=$APP_COMMIT APP_BUILD=$APP_BUILD HOTE=0.0.0.0
WORKDIR /app
COPY target/lib/ lib/
COPY target/code212-projets.jar .
ENV SANTE_DEMO=ko
USER 10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "code212-projets.jar"]
