# PerformanceTracker — Performance Management System

A configurable Performance Management System (PMS) built with Java 21, Spring Boot, PostgreSQL, Spring Security, and Keycloak.

## Table of Contents

- [Overview](#overview)
- [Objectives](#objectives)
- [Technology Stack](#technology-stack)
- [Architecture](#architecture)
- [Functional Modules](#functional-modules)
- [Performance Management Workflow](#performance-management-workflow)
- [User Roles and Authorization](#user-roles-and-authorization)
- [Authentication and Keycloak Integration](#authentication-and-keycloak-integration)
- [Database Design](#database-design)
- [API and Response Handling](#api-and-response-handling)
- [Prerequisites](#prerequisites)
- [Local Setup](#local-setup)
- [Configuration](#configuration)
- [Build and Test](#build-and-test)
- [Running the Application](#running-the-application)
- [Actuator and API Documentation](#actuator-and-api-documentation)
- [Deployment](#deployment)
- [Security Considerations](#security-considerations)
- [Current Scope and Future Enhancements](#current-scope-and-future-enhancements)
- [Project Structure](#project-structure)

## Overview

PerformanceTracker is designed to manage employee performance through organizational master data, projects, Key Result Areas (KRAs), Key Performance Areas (KPAs), employee assignments, and task tracking.

The application provides a foundation for role-based access control, department-level data access, centralized authentication, and structured performance tracking.

The current implementation focuses on the following workflow:

**Organization → Project → KRA → KPA → Employee Assignment → Tasks**

The system is being developed as a modular monolith, keeping related business functionality within one Spring Boot application while maintaining clear module boundaries.

## Objectives

- Maintain organizational master data such as departments, designations, and employee records.
- Manage projects and their associated KRAs and KPAs.
- Assign KPAs to employees within a project.
- Track tasks and their statuses.
- Provide centralized authentication through Keycloak.
- Enforce role-based authorization and department-level data access.
- Support filtering, sorting, pagination, and structured API responses where implemented.
- Maintain a foundation for future performance calculations and reporting.

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 21 | Application programming language |
| Spring Boot 4.1.0 | Application framework |
| Spring Web | REST API development |
| Spring Data JPA | Database persistence |
| Hibernate | ORM and database mapping |
| PostgreSQL | Relational database |
| Spring Security | Authentication and authorization integration |
| OAuth2 Resource Server | JWT-based API authentication |
| Keycloak | Identity and access management |
| Maven | Build and dependency management |
| MapStruct | Entity and DTO mapping |
| Lombok | Reduces repetitive Java boilerplate |
| Spring Boot Actuator | Application health and information endpoints |
| Springdoc OpenAPI | API documentation support |
| JUnit and Spring Boot Test | Automated testing |

## Architecture

PerformanceTracker follows a **modular monolithic architecture**.

The application runs as one deployable Spring Boot service. Business functionality is separated into modules to make the codebase easier to maintain and extend.

```text
                        Clients / Postman
                               |
                               v
                       Spring Boot REST API
                               |
                    Spring Security / JWT
                               |
                               v
                         Keycloak Realm
                               |
                               v
                       Business Modules
                               |
             +-----------------+-----------------+
             |                 |                 |
             v                 v                 v
       Organization        Performance       Common
          Modules            Modules        Components
             |                 |                 |
             +-----------------+-----------------+
                               |
                               v
                          PostgreSQL
```

### Architectural principles

- Keep business functionality organized into modules.
- Use DTOs for API request and response models instead of exposing persistence entities directly.
- Keep business logic in services rather than controllers.
- Use repositories for database access.
- Use MapStruct where configured for entity-to-DTO mapping.
- Use centralized exception handling and consistent response structures.
- Apply authentication and authorization at the appropriate security and service boundaries.
- Preserve department-level data restrictions.
- Keep configuration environment-specific.

## Functional Modules

### 1. Organizational Master Data

Maintains the organizational structure required by performance management.

Includes:

- Departments
- Designations
- Department-designation mappings
- Employee records

Departments and designations provide the organizational context for employee assignments and access-scope decisions.

### 2. Employee Management

Maintains employee information and organizational associations.

Key responsibilities include:

- Employee records and employee codes
- Employee names and email addresses
- Department and designation associations
- Employee lookup and filtering
- Active/inactive state management where supported

Employee records are stored in PostgreSQL and are associated with PMS users where applicable.

### 3. Project Management

Provides project-related functionality used by the performance workflow.

Projects act as the context for KRAs, KPAs, employee assignments, and task tracking.

### 4. Key Result Areas (KRA)

KRAs represent the result areas associated with a project.

They provide the higher-level performance structure under which KPAs are organized.

### 5. Key Performance Areas (KPA)

KPAs represent the performance areas associated with a KRA.

KPAs can be assigned to employees within a project, providing a structured basis for task planning and progress tracking.

### 6. Employee KPA Assignment

Associates employees with KPAs within a project.

The assignment provides the link between project performance areas and individual employees.

### 7. Task Management

Provides task tracking under employee KPA assignments.

Key functionality includes task creation, updating, status management, activation, deactivation, and querying through the relevant APIs.

Task status is represented using the application's task-status model.

Task completion percentage and broader performance calculations should only be considered implemented once their corresponding business logic is present and verified.

### 8. User and Access Management

Connects PMS user records with Keycloak identities.

Responsibilities include:

- Mapping PMS users to Keycloak user IDs
- Reading Keycloak users
- Synchronizing eligible Keycloak users with PMS records
- Verifying the consistency of PMS and Keycloak user mappings
- Using Keycloak roles for authorization

The application does not need to create PMS employee records for every account that exists in Keycloak.

## Performance Management Workflow

The current functional flow is:

```text
Organizational Master Data
          |
          v
        Project
          |
          v
         KRA
          |
          v
         KPA
          |
          v
 Employee KPA Assignment
          |
          v
         Tasks
          |
          v
   Task Status Tracking
```

### Workflow description

1. Maintain the required departments, designations, and employee records.
2. Create or manage projects.
3. Associate KRAs with the relevant projects.
4. Define KPAs under the applicable KRAs.
5. Assign KPAs to employees within a project.
6. Create and manage tasks associated with those assignments.
7. Track task statuses and use the resulting information for future performance reporting.

The current implementation prioritizes project and task tracking. Advanced KPI/KRI calculations and final performance scoring are outside the current scope unless separately implemented.

## User Roles and Authorization

The agreed application roles are:

| Role | Intended responsibility |
|---|---|
| `ADMIN` | Administrative access to authorized system functions |
| `HR_ADMIN` | HR and organizational administration within permitted operations |
| `MANAGER` | Management functions and data within the user's permitted scope |
| `EMPLOYEE` | Employee-level functionality and authorized self-access |

Actual permissions depend on the endpoint authorization rules and the associated business-scope checks.

### Authorization principles

- Keycloak is the intended source of truth for application roles.
- JWT role claims are converted into Spring Security authorities.
- PostgreSQL stores PMS business data and organizational relationships.
- Department-level scope must be enforced for operations involving organizational data.
- Authentication alone does not grant permission to perform every operation.
- Unauthorized requests should be rejected by the application.

Role names must remain consistent across Keycloak configuration, JWT role conversion, controller annotations, and security tests. `HR_MANAGER` is not an agreed application role.

## Authentication and Keycloak Integration

Keycloak provides centralized identity management and issues JWT access tokens.

The Spring Boot application operates as an OAuth2 Resource Server and validates access tokens before allowing access to protected endpoints.

### Authentication flow

1. The user authenticates through the configured Keycloak client.
2. Keycloak issues an access token.
3. The client sends the token to the PMS API using the `Authorization` header.
4. Spring Security validates the JWT using the configured issuer and signing-key information.
5. The application converts the configured Keycloak role claims into Spring Security authorities.
6. Controller and service authorization rules determine whether the operation is permitted.

Example request header:

```http
Authorization: Bearer <access-token>
```

The application client is named `performance-tracker`. Client roles are expected under the following JWT claim:

```text
resource_access.performance-tracker.roles
```

The exact claim structure depends on the Keycloak client and token configuration and must match the configured role converter.

### Keycloak administration

The application also uses the Keycloak Admin Client for administrative operations, including user lookup, synchronization, and verification.

Administrative API access requires a properly configured service account with the necessary Keycloak permissions.

Administrative client credentials must be stored securely and must never be committed to the repository.

### Former employee accounts

Former employee accounts may remain in Keycloak for record retention. Their accounts must not be automatically re-enabled as part of bulk synchronization or verification.

Keycloak accounts without corresponding PMS employee records must not automatically result in new employee records.

The verification operation should be used to identify mapping inconsistencies without changing account status or deleting records.

## Database Design

PostgreSQL is the primary persistence layer.

The database contains organizational data, user mappings, project and performance-related records, and task information.

### Main business concepts

- Departments
- Designations
- Department-designation mappings
- Employees
- PMS users and roles
- Projects
- KRAs
- KPAs
- Employee KPA assignments
- Tasks

### Data integrity

The application should preserve:

- Unique employee codes and applicable email constraints
- Valid relationships between employees and organizational master data
- Valid relationships between projects, KRAs, KPAs, assignments, and tasks
- Consistent PMS user-to-Keycloak identity mappings
- Appropriate active/inactive state handling

Database constraints, indexes, and repository query design should support data integrity and efficient access.

### Existing data

The development database contains employee master data, department and designation mappings, and PMS user records linked to Keycloak identities.

Do not reset, drop, or recreate the existing database when deploying an updated application.

Back up the database before deployment or schema changes.

## API and Response Handling

The application exposes REST endpoints through Spring Web.

The implementation includes shared response and exception-handling components to support consistent API behavior.

### HTTP status expectations

| Status | Meaning |
|---|---|
| `200 OK` | Request completed successfully |
| `201 Created` | Resource created successfully, where applicable |
| `400 Bad Request` | Invalid request or validation failure |
| `401 Unauthorized` | Authentication is missing or invalid |
| `403 Forbidden` | Authenticated caller is not authorized |
| `404 Not Found` | Requested resource does not exist |
| `409 Conflict` | Request conflicts with existing data, where applicable |
| `500 Internal Server Error` | Unexpected server-side failure |

Actual status codes depend on each endpoint's implementation.

### API conventions

- Use request DTOs to validate incoming data.
- Use response DTOs to control returned fields.
- Use centralized exception handling where applicable.
- Apply pagination and filtering to collection endpoints where implemented.
- Use the application's existing activation/deactivation behavior rather than assuming that resources should be physically deleted.

For the exact available endpoints and request formats, inspect the controllers or use the configured OpenAPI documentation when enabled and authorized.

## Prerequisites

Before running the application locally, install or configure:

- Java Development Kit 21
- Apache Maven 3.9 or a compatible version
- PostgreSQL
- A reachable Keycloak instance with the required realm and clients
- A database and application configuration suitable for the selected environment

Check Java and Maven:

```bash
java -version
mvn -version
```

## Local Setup

### 1. Clone the repository

```bash
git clone <YOUR_GIT_REPOSITORY_URL>
cd PerformanceTracker
```

Replace `<YOUR_GIT_REPOSITORY_URL>` with the actual Git repository URL.

### 2. Configure PostgreSQL

Create or identify the PostgreSQL database used by the application.

The development profile currently expects:

```text
Database: performance_tracker
Host: localhost
Port: 5432
```

Configure the username and password in your local development properties. Do not commit real credentials.

### 3. Configure Keycloak

Ensure that Keycloak is reachable from the machine running the application.

Configure:

- The correct realm
- The `performance-tracker` application client
- The required application roles
- The JWT issuer URL
- The JWK set URL
- The administrative service-account client, if using Keycloak administration APIs

The issuer URL and JWK set URL must correspond to the actual Keycloak environment.

### 4. Configure the application

The project includes these property files:

```text
src/main/resources/
├── application.properties
├── application-dev.properties
└── application-prod.properties
```

The base configuration currently activates the `dev` profile by default. Override the active profile explicitly when running in a different environment.

Do not use development credentials or development logging settings in a production deployment.

## Configuration

### Development profile

The development profile contains local PostgreSQL and Keycloak settings.

Review and adjust the following properties in `application-dev.properties`:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/performance_tracker
spring.datasource.username=${DB_USERNAME}
spring.datasource.password=${DB_PASSWORD}

spring.security.oauth2.resourceserver.jwt.issuer-uri=${KEYCLOAK_ISSUER_URI}
spring.security.oauth2.resourceserver.jwt.jwk-set-uri=${KEYCLOAK_JWK_SET_URI}

keycloak.admin.server-url=${KEYCLOAK_SERVER_URL}
keycloak.admin.realm=${KEYCLOAK_ADMIN_REALM}
keycloak.admin.target-realm=${KEYCLOAK_TARGET_REALM}
keycloak.admin.client-id=${KEYCLOAK_ADMIN_CLIENT_ID}
keycloak.admin.client-secret=${KEYCLOAK_ADMIN_CLIENT_SECRET}
```

These are illustrative externalized settings. Ensure that the properties required by your selected profile are defined and that the configuration does not conflict with existing values.

### Production profile

The production profile uses environment variables for database and Keycloak settings.

The current production configuration expects:

| Environment variable | Purpose |
|---|---|
| `DB_URL` | PostgreSQL JDBC URL |
| `DB_USERNAME` | Database username |
| `DB_PASSWORD` | Database password |
| `KEYCLOAK_ISSUER_URI` | JWT issuer URL |
| `KEYCLOAK_JWK_SET_URI` | JWT signing-key endpoint |
| `KEYCLOAK_SERVER_URL` | Keycloak server URL for administrative operations |
| `KEYCLOAK_ADMIN_REALM` | Realm used for administrative authentication |
| `KEYCLOAK_TARGET_REALM` | Realm containing the target users and client |
| `KEYCLOAK_ADMIN_CLIENT_ID` | Administrative client ID |
| `KEYCLOAK_ADMIN_CLIENT_SECRET` | Administrative client secret |
| `CORS_ALLOWED_ORIGINS` | Comma-separated list of trusted frontend origins |

Use actual environment-specific values. Do not copy development IP addresses into production without verifying connectivity and topology.

The production profile currently uses Hibernate schema validation. Ensure the database schema is prepared before starting the application.

## Build and Test

Run the following commands from the directory containing `pom.xml`.

### Clean and compile

```bash
mvn clean compile
```

### Run automated tests

```bash
mvn test
```

### Package the application

```bash
mvn clean package
```

The executable JAR is normally generated under:

```text
target/
```

The precise JAR filename depends on the Maven project version.

A successful build confirms that compilation and the tests executed by Maven succeeded. It does not independently prove that every authorization rule or deployment integration works correctly.

## Running the Application

### Run using Maven

For local development:

```bash
mvn spring-boot:run
```

### Run using the packaged JAR

First package the application:

```bash
mvn clean package
```

Then run the generated JAR:

```bash
java -jar target/PerformanceTracker-0.0.1-SNAPSHOT.jar
```

For a production environment, activate the production profile explicitly and provide all required environment variables before starting the application.

Example:

```bash
java -jar target/PerformanceTracker-0.0.1-SNAPSHOT.jar \
  --spring.profiles.active=prod
```

The application currently uses port `8080` by default. The actual port can be overridden through configuration.

## Actuator and API Documentation

### Actuator

The base configuration exposes the following Actuator endpoint paths:

- `/actuator/health`
- `/actuator/info`

Availability and access depend on the deployed security configuration and any reverse proxy or network restrictions.

### OpenAPI / Swagger

The project includes Springdoc OpenAPI support.

The configured paths are:

- `/v3/api-docs`
- `/swagger-ui.html`

Swagger opens without a login in the `dev` profile only (`app.swagger.public=true`). Elsewhere it needs an `ADMIN` or `HR_ADMIN` token.

Verify the actual endpoint behavior after deployment rather than assuming that a configuration property alone enforces authorization.

## Deployment

The application can be packaged as an executable JAR and deployed to an environment with a compatible Java runtime, network access to PostgreSQL, and network access to Keycloak.

A typical deployment sequence is:

1. Back up the PostgreSQL database.
2. Build and test the application.
3. Transfer the executable JAR to the deployment host.
4. Configure environment variables and the production profile.
5. Confirm PostgreSQL and Keycloak connectivity.
6. Start the application using the chosen process manager.
7. Inspect application startup logs.
8. Verify health, authentication, database connectivity, and role-based access.
9. Configure restart behavior, monitoring, and rollback procedures.

For an Ubuntu deployment, use the actual server IPs and environment settings. Do not assume that Windows `localhost` addresses are accessible from Ubuntu.

The deployment topology, frontend URL, database host, and Keycloak host must be determined for the target environment.

## Security Considerations

- Keep credentials and secrets out of Git.
- Use environment-specific configuration.
- Use HTTPS when communicating across untrusted networks.
- Restrict CORS to trusted frontend origins.
- Keep Keycloak administrative permissions limited to the operations the application needs.
- Do not automatically enable former employee accounts.
- Preserve the distinction between authentication and authorization.
- Validate department-level access in addition to checking application roles.
- Protect administrative and data-modifying endpoints.
- Avoid verbose SQL parameter and security trace logging in production.
- Back up PostgreSQL before schema changes or deployment.
- Test `401 Unauthorized` and `403 Forbidden` behavior.
- Verify authorization at both the API and business-service boundaries.

The authorization implementation is still subject to further verification. A successful build alone is not a complete security audit. Review and test the relevant controller and service access paths before exposing the application publicly.

## Current Scope and Future Enhancements

The current implementation focuses on organizational data, projects, KRAs, KPAs, employee assignments, tasks, and Keycloak integration.

Potential future improvements include:

- Comprehensive automated role-based authorization tests
- Department-level data-isolation tests
- Further review of service-level authorization
- More complete performance progress calculations
- KPI/KRI management and performance scoring
- Reporting and dashboards
- Improved deployment automation and operational monitoring
- Further database and query performance optimization

These are future or verification items, not claims that every feature is already implemented.

## Project Structure

The main application source code is organized under:

```text
src/main/java/com/pt/PerformanceTracker/
├── common/
│   ├── config/
│   ├── constants/
│   ├── entity/
│   ├── enums/
│   ├── exception/
│   ├── response/
│   └── sequence/
├── organization/
│   └── ...
├── performance/
│   ├── kpaTask/
│   ├── kpaEmployee/
│   └── ...
├── security/
│   └── ...
└── PerformanceTrackerApplication.java
```

The exact module and package names should be confirmed against the latest source tree as the project evolves.

Additional project resources include:

```text
src/main/resources/
├── application.properties
├── application-dev.properties
├── application-prod.properties
└── ...
```

Other repository resources may include:

- `pom.xml` — Maven project and dependency configuration
- `docker/keycloak/` — Keycloak container-related resources and realm configuration
- `postman/` — Postman-related resources, if maintained in the repository
- `docs/` — technical and security documentation, where available

## License

Add the applicable license information before distributing the project publicly or outside the organization.

---

**Project:** PerformanceTracker  
**Description:** Performance Management System  
**Architecture:** Modular monolith  
**Backend:** Java 21 and Spring Boot  
**Database:** PostgreSQL  
**Identity and Access Management:** Keycloak  
**Build Tool:** Maven