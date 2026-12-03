# Worksy Backend

Spring Boot foundation initialized with **Java 25**, **Maven**, **Spring Web**, **Spring Data JPA**, **MySQL Driver**, **Validation**, **Lombok**, and **Spring Boot DevTools**.

## Package Architecture

```text
com.worksy
├── WorksyApplication.java
├── config/                 # Framework configuration (JPA auditing, etc.)
├── common/                 # Shared cross-cutting building blocks
│   ├── api/                # Standard ApiResponse envelope
│   ├── controller/         # Shared operational endpoints (health)
│   ├── entity/             # BaseAuditableEntity (createdAt / updatedAt)
│   └── exception/          # AppException hierarchy & GlobalExceptionHandler
└── modules/                # Feature modules
    ├── organization/       # employees, departments, roles
    ├── feed/               # posts, comments, likes
    ├── messaging/          # channels, messages
    ├── ticketing/          # tickets, ticket_comments
    └── hr/                 # hr_requests
```

Each feature module under `com.worksy.modules.<feature>` encapsulates its own `entity`, and will hold `repository`, `service`, `controller`, and `dto` packages as endpoints are built.

The standalone MySQL 8+ DDL for the 11 core tables is available at `src/main/resources/db/schema.sql`.

## Running Locally

Configure MySQL connection environment variables (defaults shown):

- `DB_URL` (`jdbc:mysql://localhost:3306/worksy?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC`)
- `DB_USERNAME` (`root`)
- `DB_PASSWORD` (empty)
- `JPA_DDL_AUTO` (`validate`, or `update` when running with `--spring.profiles.active=dev`)
- `SERVER_PORT` (`8080`)

Run web-slice tests without a database:

```powershell
.\mvnw.cmd test -Dtest=HealthControllerTest,GlobalExceptionHandlerTest
```

Run the application (dev profile):

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```
