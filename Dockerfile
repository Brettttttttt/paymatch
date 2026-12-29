FROM node:22-alpine AS website
WORKDIR /build/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend ./
RUN npm run build

FROM eclipse-temurin:25-jdk-alpine AS app
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -B -q dependency:go-offline
COPY src src
COPY --from=website /build/src/main/resources/static src/main/resources/static
RUN ./mvnw -B -q -DskipTests package \
    && java -Djarmode=tools -jar target/paymatch-0.0.1-SNAPSHOT.jar extract --layers --destination layers

FROM eclipse-temurin:25-jre-alpine
RUN adduser -S -H paymatch
USER paymatch
WORKDIR /app
# Libraries change less often than the code, so most releases only send the last layer.
COPY --from=app /build/layers/dependencies/ ./
COPY --from=app /build/layers/spring-boot-loader/ ./
COPY --from=app /build/layers/snapshot-dependencies/ ./
COPY --from=app /build/layers/application/ ./
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-jar", "paymatch-0.0.1-SNAPSHOT.jar"]
