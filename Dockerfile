FROM docker.io/library/eclipse-temurin:25-jre-alpine AS package
COPY build/libs/ /jars/
# .dockerignore excludes the Java 8 build and documentation archives.
RUN set -eu; set -- /jars/KotlinProxy-*.jar; \
    test "$#" -eq 1 && test -s "$1" && mv "$1" /KotlinProxy.jar

FROM docker.io/library/eclipse-temurin:25-jre-alpine
WORKDIR /app/run
COPY --from=package /KotlinProxy.jar /app/KotlinProxy.jar
ENTRYPOINT ["java", "-jar", "/app/KotlinProxy.jar", "config", "viaproxy.yml"]
