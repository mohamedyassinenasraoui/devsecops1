FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src src
RUN mvn -B -ntp clean verify

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S notes && adduser -S -G notes notes
WORKDIR /app
COPY --from=build /build/target/securenotes-1.0.0.jar app.jar
USER notes:notes
ENV NOTES_BIND=0.0.0.0
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=4s --start-period=45s --retries=3 CMD wget -q -O /dev/null http://127.0.0.1:8080/actuator/health || exit 1
ENTRYPOINT ["java","-jar","/app/app.jar"]
