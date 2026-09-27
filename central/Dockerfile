# Etapa 1: compilar el EAR
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build
COPY . .
RUN mvn -q clean package -DskipTests


#Etapa 2: El servidor
FROM quay.io/wildfly/wildfly:41.0.0.Final-jdk25
ADD --chown=jboss:jboss https://repo1.maven.org/maven2/org/postgresql/postgresql/42.7.13/postgresql-42.7.13.jar /tmp/postgresql.jar
COPY --chown=jboss:jboss datasource.cli /tmp/datasource.cli
RUN /opt/jboss/wildfly/bin/jboss-cli.sh --file=/tmp/datasource.cli
COPY --from=build /build/ear/target/central.ear /opt/jboss/wildfly/standalone/deployments/

EXPOSE 8080


CMD ["/opt/jboss/wildfly/bin/standalone.sh", "-b", "0.0.0.0", "-c", "standalone-full.xml"]
