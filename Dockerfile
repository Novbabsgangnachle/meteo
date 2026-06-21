FROM maven:3.9-eclipse-temurin-23 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package

FROM eclipse-temurin:23-jre
WORKDIR /app
RUN apt-get update \
    && apt-get install -y --no-install-recommends fontconfig fonts-dejavu-core \
    && rm -rf /var/lib/apt/lists/*
COPY --from=build /build/target/meteo.jar ./meteo.jar
COPY config.yml ./config.yml
RUN mkdir -p /app/out
ENV METEO_PDF_FONT=/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf
ENTRYPOINT ["java", "-Djava.awt.headless=true", "-Dfile.encoding=UTF-8", "-jar", "/app/meteo.jar"]
CMD ["--help"]
