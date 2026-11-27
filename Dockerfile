# The build stage always runs on the machine doing the build (--platform=$BUILDPLATFORM): the jar is the same for
# every CPU, so there is no reason to run Gradle under CPU emulation when building the arm64 image.
# Build on the JDK, run on the JRE as a non-root user. The jar is split into layers so a code
# change rebuilds only the application layer, not the dependencies.
FROM --platform=$BUILDPLATFORM eclipse-temurin:25-jdk AS build
WORKDIR /src
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle gradle
RUN ./gradlew --no-daemon --console=plain dependencies > /dev/null
COPY src src
RUN ./gradlew --no-daemon --console=plain bootJar -x test \
 && java -Djarmode=tools -jar build/libs/app.jar extract --layers --destination /layers

FROM eclipse-temurin:25-jre
RUN groupadd --system --gid 10001 app && useradd --system --uid 10001 --gid app --no-create-home app
WORKDIR /app
COPY --from=build /layers/dependencies/ ./
COPY --from=build /layers/spring-boot-loader/ ./
COPY --from=build /layers/snapshot-dependencies/ ./
COPY --from=build /layers/application/ ./
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
