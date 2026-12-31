# Etapa 1: compila la app. Las pruebas se corren antes, con ./gradlew check.
FROM eclipse-temurin:21-jdk AS compilar
WORKDIR /app
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN sh gradlew dependencies --configuration runtimeClasspath --no-daemon
COPY src src
RUN sh gradlew bootJar --no-daemon && mv build/libs/*-SNAPSHOT.jar app.jar \
    && java -Djarmode=tools -jar app.jar extract --destination lista

# Etapa 2: solo Java y la app, sin código fuente ni Gradle.
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=compilar /app/lista/ ./
# Arranca una vez sin base de datos y guarda las clases ya cargadas: después la app abre en cerca de la mitad del tiempo.
RUN java -XX:ArchiveClassesAtExit=app.jsa -Xlog:cds=off -Xlog:cds+dynamic=off -XX:TieredStopAtLevel=1 \
    -Dspring.context.exit=onRefresh -Dspring.flyway.enabled=false -Dspring.jpa.hibernate.ddl-auto=none \
    -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
    -Dspring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect -jar app.jar \
    && useradd --system app
USER app
# La ventaja de la próxima ronda pide mucho procesador: en el plan gratis tarda más de un minuto.
ENV CALCULAR_VENTAJA=false
# Al publicar se definen DB_URL (empieza por jdbc:postgresql://), DB_USER, DB_PASSWORD y CLAVE. Render pone PORT.
EXPOSE 8080
ENTRYPOINT ["java", "-XX:SharedArchiveFile=app.jsa", "-XX:TieredStopAtLevel=1", "-XX:MaxRAMPercentage=50", "-jar", "app.jar"]
