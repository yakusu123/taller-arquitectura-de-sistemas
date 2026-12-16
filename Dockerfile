FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY gradlew .
COPY gradle gradle
COPY settings.gradle .
COPY build.gradle .

RUN sed -i 's/\r$//' gradlew && chmod +x gradlew
RUN ./gradlew dependencies --no-daemon
COPY src src

RUN ./gradlew installDist -x test --no-daemon
FROM eclipse-temurin:21-jre AS runtime
WORKDIR /app
RUN useradd --create-home --uid 10001 --shell /bin/bash appuser \
    && mkdir -p /data \
    && chown -R appuser:appuser /data /app
COPY --from=build --chown=appuser:appuser /workspace/build/install/library /app

ENV DB_PATH=/data/database.db
ENV GRPC_BIND_HOST=0.0.0.0
EXPOSE 7070
EXPOSE 50051
USER appuser
ENTRYPOINT ["/app/bin/library"]
