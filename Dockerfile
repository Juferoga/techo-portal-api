FROM maven:3.9.16-eclipse-temurin-21 AS commons-repository
WORKDIR /commons
COPY --from=commons pom.xml ./
COPY --from=commons src/main ./src/main
RUN mvn --batch-mode --no-transfer-progress -Dmaven.repo.local=/repository -Dmaven.test.skip=true install

FROM maven:3.9.16-eclipse-temurin-21 AS base
WORKDIR /app
COPY pom.xml ./

FROM base AS wrapper-generate
RUN mvn --batch-mode --no-transfer-progress --non-recursive \
    org.apache.maven.plugins:maven-wrapper-plugin:3.3.4:wrapper \
    -Dtype=only-script \
    -Dmaven=3.9.16 \
    -DdistributionSha256Sum=5af3b743dd8b876b5c45da33b676251e5f1687712644abb4ee519ca56e1d89ce

FROM scratch AS wrapper
COPY --from=wrapper-generate /app/mvnw /app/mvnw.cmd /
COPY --from=wrapper-generate /app/.mvn /.mvn

FROM base AS dependencies
COPY --from=commons-repository /repository/co/techo /root/.m2/repository/co/techo
RUN mvn --batch-mode --no-transfer-progress dependency:go-offline

FROM dependencies AS build
COPY src/main ./src/main
RUN mvn --batch-mode --no-transfer-progress -Dmaven.test.skip=true package

FROM build AS test
COPY src/test ./src/test
COPY openapi ./openapi
RUN mvn --batch-mode --no-transfer-progress verify

FROM eclipse-temurin:21.0.13_9-jre-alpine AS runtime
RUN addgroup -S -g 10001 techo && adduser -S -D -H -u 10001 -G techo techo
WORKDIR /app
COPY --from=build /app/target/app.jar ./app.jar
USER 10001:10001
EXPOSE 8101
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
