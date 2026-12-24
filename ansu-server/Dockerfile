# 构建上下文为 01-源代码 根目录：打包后端 jar，并把前端生产包交给后端托管。
# 前置：已存在 ansu-server/target/ansu-server-0.1.0.jar 与 ansu-web/dist
#（本机执行一次 启动安宿.bat 或 mvn package / npm run build 即可生成）。
FROM eclipse-temurin:17-jre

ENV TZ=Asia/Shanghai \
    ANSU_WEB_DIST=/app/web \
    STORAGE_ROOT=/app/data/uploads \
    REGULATION_DIR=/app/data/regulations

WORKDIR /app

COPY ansu-server/target/ansu-server-0.1.0.jar /app/ansu-server.jar
COPY ansu-web/dist /app/web

RUN mkdir -p /app/data/uploads /app/data/regulations

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/ansu-server.jar"]
