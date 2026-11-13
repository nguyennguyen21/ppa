FROM eclipse-temurin:25-jdk AS build

WORKDIR /workspace

COPY . .

RUN chmod +x gradlew && ./gradlew :presentation:bootJar --no-daemon

FROM eclipse-temurin:25-jre

WORKDIR /app

COPY --from=build /workspace/presentation/build/libs/ /app/libs/

EXPOSE 8080

ENTRYPOINT ["sh", "-c", "java -jar /app/libs/*.jar"]