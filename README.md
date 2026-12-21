# Backend do Bico Já

API REST do Bico Já (Java 21, Spring Boot 4, PostgreSQL). Design: [docs/DESIGN.md](docs/DESIGN.md). Plano de construção: [docs/PLAN.md](docs/PLAN.md).

## Requisitos

- JDK 21 (`temurin-21-jdk`) e Maven 3.9+
- Docker ou Podman (com `podman-compose`)

Se `java -version` não mostrar a versão 21, aponte o Maven para o JDK 21 antes:

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-temurin-jdk
```

## Como rodar

```bash
docker compose up -d        # ou: podman-compose up -d
mvn spring-boot:run
```

A API roda em <http://localhost:8080>. Documentação da API (Swagger): <http://localhost:8080/swagger-ui.html>.

## Testes

`mvn test` roda os testes de unidade (`*Test`) e os de integração (`*IT`). Os testes de integração sobem o próprio PostgreSQL com Testcontainers, então o Docker ou o Podman precisa estar rodando.

Com Podman, ative o socket uma vez e exporte duas variáveis antes de rodar os testes:

```bash
systemctl --user enable --now podman.socket
export DOCKER_HOST=unix:///run/user/$(id -u)/podman/podman.sock
export TESTCONTAINERS_RYUK_DISABLED=true
mvn test
```

Sem Docker nem Podman, os testes de integração podem usar um PostgreSQL já instalado. Defina as três variáveis abaixo e o Testcontainers não é usado (os testes geram dados aleatórios, então o banco pode ser reaproveitado entre execuções):

```bash
export TEST_DB_URL=jdbc:postgresql://localhost:5432/bicoja
export TEST_DB_USER=bicoja
export TEST_DB_PASSWORD=bicoja
mvn test
```

## Configuração

| Variável | Padrão | O que é |
| --- | --- | --- |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | banco local `bicoja` | Conexão com o PostgreSQL |
| `JWT_SECRET` | valor de desenvolvimento em `application-dev.yml` | Segredo que assina os tokens de login (32+ caracteres) |
| `UPLOADS_DIR` | `./data/uploads` | Onde as fotos enviadas são salvas |
| `CORS_ORIGINS` | `http://localhost:5173` | Endereço do backoffice autorizado a chamar a API |
