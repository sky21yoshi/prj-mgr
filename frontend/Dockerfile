# ビルドステージ
FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /app

COPY pom.xml checkstyle.xml ./
RUN mvn dependency:go-offline -B

COPY src ./src
RUN mvn clean package -DskipTests -B

# 実行ステージ
FROM eclipse-temurin:21-jre
WORKDIR /app

RUN mkdir -p /var/log/prj-mgr
COPY --from=builder /app/target/*.jar app.jar
EXPOSE 8081

ENTRYPOINT ["java", "-jar", "app.jar"]
