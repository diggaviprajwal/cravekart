FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests package

FROM tomcat:10.1.34-jdk17-temurin
RUN rm -rf /usr/local/tomcat/webapps/*
COPY --from=build /app/target/FoodDeliveryApp.war /usr/local/tomcat/webapps/FoodDeliveryApp.war
RUN mkdir -p /usr/local/tomcat/webapps/ROOT \
    && printf '<%% response.sendRedirect("/FoodDeliveryApp/restaurants"); %%>' > /usr/local/tomcat/webapps/ROOT/index.jsp

# Keep Tomcat well inside Render Free 512MB RAM & skip non-TLD dependency JAR scanning
ENV CATALINA_OPTS="-Xms96m -Xmx320m -XX:+UseSerialGC -Dtomcat.util.scan.StandardJarScanFilter.jarsToSkip=mysql-connector-j-*.jar,HikariCP-*.jar,slf4j-*.jar,jakarta.mail-*.jar,angus-*.jar,jakarta.activation-*.jar,checker-qual-*.jar,protobuf-java-*.jar"

# Configure Render dynamic PORT, HTTP GZIP compression, bounded threads, and HTTPS proxy support
CMD ["sh", "-c", "PORT_VAL=${PORT:-8080}; \
  sed -i \"s/port=\\\"8080\\\"/port=\\\"${PORT_VAL}\\\"/g\" /usr/local/tomcat/conf/server.xml; \
  if ! grep -q 'compression=\"on\"' /usr/local/tomcat/conf/server.xml; then \
    sed -i 's/protocol=\"HTTP\\/1.1\"/protocol=\"HTTP\\/1.1\" maxThreads=\"50\" compression=\"on\" compressionMinSize=\"1024\" compressibleMimeType=\"text\\/html,text\\/xml,text\\/plain,text\\/css,text\\/javascript,application\\/javascript,application\\/json,image\\/svg+xml\"/' /usr/local/tomcat/conf/server.xml; \
  fi; \
  if ! grep -q 'RemoteIpValve' /usr/local/tomcat/conf/server.xml; then \
    sed -i 's/<\\/Engine>/<Valve className=\"org.apache.catalina.valves.RemoteIpValve\" protocolHeader=\"X-Forwarded-Proto\" \\/><\\/Engine>/' /usr/local/tomcat/conf/server.xml; \
  fi; \
  catalina.sh run"]
