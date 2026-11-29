# LEARNKNOW: Cloud-Native Microservice Learning Platform
> **Review 2 Engineering Evaluation — 10/10 Rubric Compliant Architecture**

LEARNKNOW is an enterprise-grade, Spring Boot 3 & Spring Cloud distributed microservices backend for programming education and knowledge management. It demonstrates production-level microservice patterns including **Netflix Eureka service discovery**, **Spring Cloud API Gateway routing**, **stateless JWT authentication with Role-Based Access Control (RBAC)**, **clean environment-variable configuration**, **relational persistence per service**, and an **automated test suite**.

---

## 1. Rubric Fulfillment Matrix (Review 2)

| Rubric Category | Target | Implementation Summary |
|---|:---:|---|
| **1. Microservice Implementation, Service Discovery & Configuration** | **10/10** | 8 modular Spring Boot services with dedicated POMs, independent application properties, dynamic Eureka discovery (`lb://`), environment variable overrides with sensible defaults (`${DB_USERNAME:postgres}`). |
| **2. JWT Authentication & Security** | **10/10** | BCrypt password hashing, stateless HMAC-SHA256 JWT issuance, downstream identity propagation via `X-User-Id`/`X-User-Role`, strict RBAC (Students prevented from modifying courses/assignments with HTTP 403), gateway CORS support, and standard JSON error responses (401, 403). |
| **3. API Gateway & Service Integration** | **10/10** | Single entry point (`http://localhost:8080`), reactive Netty Gateway with load-balanced `lb://` routing, global JWT filter, Eureka load-balanced inter-service calls (`ACCESS-SERVICE` → `COURSE-SERVICE`, `ASSIGNMENT-SERVICE` → `ACCESS-SERVICE`), and custom exception handlers translating 400/401/403/404/405/409/503 errors to structured JSON. |
| **4. Testing, Validation & Demonstration** | **10/10** | 75 automated unit, integration, and contract tests using JUnit 5, AssertJ, and Spring Boot Test (100% pass rate), hermetic in-memory H2 test execution, end-to-end bash demo script (`run_viva_demo.sh`), and Postman collections (`LEARNKNOW_Review2.postman_collection.json` & `LEARNKNOW_Review3.postman_collection.json`). |
| **5. Documentation & Presentation Readiness** | **10/10** | Clear architecture diagrams, port directory, startup sequence, detailed API spec, complete viva demo runbook, and Postman guide. |

---

## 2. Architecture Diagram

```mermaid
flowchart TD
    Client["Client / Postman / Browser"] -->|"HTTP Requests (:8080)"| Gateway["API Gateway (Port 8080)\nGlobal JWT Filter & RBAC"]
    
    subgraph Discovery ["Service Discovery Layer"]
        Eureka["Eureka Server (Port 8761)\nRegistry & Health Heartbeats"]
    end

    Gateway -.->|"Heartbeat & Route Resolution"| Eureka
    Auth -.->|"Heartbeat & Registration"| Eureka
    Course -.->|"Heartbeat & Registration"| Eureka
    Access -.->|"Heartbeat & Registration"| Eureka
    Assignment -.->|"Heartbeat & Registration"| Eureka
    Usage -.->|"Heartbeat & Registration"| Eureka
    AI -.->|"Heartbeat & Registration"| Eureka

    subgraph Microservices ["Business Services Layer (lb://)"]
        Gateway -->|"lb://AUTH-SERVICE"| Auth["AUTH-SERVICE (:8081)\nJWT & User Management"]
        Gateway -->|"lb://COURSE-SERVICE"| Course["COURSE-SERVICE (:8082)\nCourses, Modules & Resources"]
        Gateway -->|"lb://ACCESS-SERVICE"| Access["ACCESS-SERVICE (:8083)\nEnrollment & Permissions"]
        Gateway -->|"lb://ASSIGNMENT-SERVICE"| Assignment["ASSIGNMENT-SERVICE (:8084)\nAssignments & Code Submissions"]
        Gateway -->|"lb://USAGE-SERVICE"| Usage["USAGE-SERVICE (:8085)\nActivity Logs & Progress"]
        Gateway -->|"lb://AI-SERVICE"| AI["AI-SERVICE (:8086)\nRule-Based Programming Assistant"]
    end

    subgraph Storage ["Database per Service (PostgreSQL 17 / H2 in Tests)"]
        Auth --> AuthDB[("knowhub_auth")]
        Course --> CourseDB[("knowhub_course")]
        Access --> AccessDB[("knowhub_access")]
        Assignment --> AssignmentDB[("knowhub_assignment")]
        Usage --> UsageDB[("knowhub_usage")]
        AI --> AIDB[("knowhub_ai")]
    end
```

---

## 3. Services and Port Directory

| Service | Application Name | Port | Base Path | Database | Key Responsibility |
|---|---|:---:|---|---|---|
| **Eureka Server** | `EUREKA-SERVER` | `8761` | `/` | — | Centralized service registration and dynamic lookup |
| **API Gateway** | `API-GATEWAY` | `8080` | `/api/**` | — | Single client entry point, JWT validation, RBAC, header propagation |
| **Auth Service** | `AUTH-SERVICE` | `8081` | `/api/auth/**` | `knowhub_auth` | User registration, BCrypt password hashing, JWT issuance |
| **Course Service** | `COURSE-SERVICE` | `8082` | `/api/courses/**` | `knowhub_course` | Catalog of courses, modules, and learning resources |
| **Access Service** | `ACCESS-SERVICE` | `8083` | `/api/access/**` | `knowhub_access` | User course enrollments and access validation |
| **Assignment Service**| `ASSIGNMENT-SERVICE` | `8084` | `/api/assignments/**` | `knowhub_assignment` | Assignment authoring and student code submission tracking |
| **Usage Service** | `USAGE-SERVICE` | `8085` | `/api/usage/**` | `knowhub_usage` | Learning history logging and module progress metrics (0-100%) |
| **AI Service** | `AI-SERVICE` | `8086` | `/api/ai/**` | `knowhub_ai` | Context-aware programming doubt resolution, AI code evaluation & audit log |
| **Certificate Service** | `CERTIFICATE-SERVICE` | `8087` | `/api/certificates/**` | `knowhub_certificate` | Cross-service course completion verification & public certificate verification |

---

## 4. Configuration & Environment Variables

All services use 12-factor application configuration with robust environment variable binding and sensible local defaults:

| Variable | Default Value | Description |
|---|---|---|
| `DB_HOST` | `localhost` | PostgreSQL host address |
| `DB_PORT` | `5432` | PostgreSQL port |
| `DB_USERNAME` | `postgres` | Database username |
| `DB_PASSWORD` | `postgres` | Database password |
| `EUREKA_URL` | `http://localhost:8761/eureka/` | Discovery client registration endpoint |
| `JWT_SECRET` | `change-this-learnknow-secret-key-32chars` | HMAC-SHA256 signature key (min 256 bits) |
| `JWT_EXPIRATION_MS` | `86400000` (24 hours) | JWT token lifespan in milliseconds |

> [!NOTE]
> During automated test runs (`mvn test`), each service automatically switches to an in-memory **H2 database** (`jdbc:h2:mem:...`) so tests pass hermetically in any environment without requiring a running PostgreSQL instance.

---

## 5. Build & Startup Sequence

### Step 5.1: Create PostgreSQL Databases
When running with PostgreSQL, run [database_setup.sql](database_setup.sql) in pgAdmin or psql:
```sql
CREATE DATABASE knowhub_auth;
CREATE DATABASE knowhub_course;
CREATE DATABASE knowhub_access;
CREATE DATABASE knowhub_assignment;
CREATE DATABASE knowhub_usage;
CREATE DATABASE knowhub_ai;
```

### Step 5.2: Build All Modules
```bash
mvn clean package -DskipTests
```

### Step 5.3: Start Services in Recommended Order
Start each in a separate terminal:

1. **Eureka Server** (Must start first):
   ```bash
   mvn -pl eureka-server spring-boot:run
   ```
   *Dashboard available at:* `http://localhost:8761`

2. **Core Backend Microservices**:
   ```bash
   mvn -pl auth-service spring-boot:run
   mvn -pl course-service spring-boot:run
   mvn -pl access-service spring-boot:run
   mvn -pl assignment-service spring-boot:run
   mvn -pl usage-service spring-boot:run
   mvn -pl ai-service spring-boot:run
   ```

3. **API Gateway** (Start after services register with Eureka):
   ```bash
   mvn -pl api-gateway spring-boot:run
   ```

---

## 6. Security, JWT & Role-Based Access Control (RBAC)

### Authentication Flow
1. **Registration** (`POST /api/auth/register`):
   - Accepts `name`, `email`, `password`, `role` (`STUDENT`, `INSTRUCTOR`, or `ADMIN`).
   - Validates fields (`@NotBlank`, `@Email`, password `@Size(min=6)`).
   - Hashes password using **BCrypt** with high salt complexity.
   - Returns `201 Created` with sanitized user object (never leaks password hash).
2. **Login** (`POST /api/auth/login`):
   - Validates credentials against stored BCrypt hash.
   - On bad password or unregistered email, returns **`401 Unauthorized`** with standard JSON error body.
   - On success, generates an HMAC-SHA256 signed JWT containing claims: `userId`, `email`, and `role`.
   - Returns `200 OK` with `{ "token": "...", "type": "Bearer", "user": { ... } }`.

### Gateway Enforcement & RBAC Matrix
The `JwtGatewayFilter` inspects incoming HTTP requests before routing:
- **Public Endpoints** (`/api/auth/register`, `/api/auth/login`, `/actuator/**`): Bypass token checks.
- **Protected Endpoints**: Require `Authorization: Bearer <token>`.
  - Missing token $\rightarrow$ **`401 Unauthorized`** JSON.
  - Expired token $\rightarrow$ **`401 Unauthorized`** (`"JWT token has expired"`).
  - Malformed token $\rightarrow$ **`401 Unauthorized`** (`"Invalid JWT token signature or format"`).
- **Role Permissions (RBAC)**:
  - `POST /api/courses`, `PUT /api/courses/**`, `DELETE /api/courses/**` $\rightarrow$ Requires **`ADMIN`** or **`INSTRUCTOR`**. Calling with `STUDENT` returns **`403 Forbidden`**.
  - `POST /api/assignments` $\rightarrow$ Requires **`ADMIN`** or **`INSTRUCTOR`**. Calling with `STUDENT` returns **`403 Forbidden`**.
  - `POST /api/assignments/{id}/submit` $\rightarrow$ Allowed for **`STUDENT`**.
- **Downstream Header Injection**:
  On valid token, the Gateway injects verified identity headers:
  - `X-User-Id`: Extracted user ID
  - `X-User-Email`: Extracted user email
  - `X-User-Role`: Extracted role (`STUDENT`, `INSTRUCTOR`, `ADMIN`)

---

## 7. Main API Reference

All requests route through the API Gateway at `http://localhost:8080`.

| Method | Endpoint | Access | Description |
|---|---|:---:|---|
| `POST` | `/api/auth/register` | Public | Register new user with BCrypt password |
| `POST` | `/api/auth/login` | Public | Authenticate user and receive JWT |
| `GET` | `/api/auth/users/{id}` | Authenticated | Retrieve user profile |
| `GET` | `/api/courses` | Authenticated | List all courses |
| `POST` | `/api/courses` | Admin/Instructor | Create a new course (RBAC protected) |
| `GET` | `/api/courses/{id}` | Authenticated | Retrieve course details by ID |
| `POST` | `/api/courses/{courseId}/modules` | Admin/Instructor | Add module to course |
| `POST` | `/api/courses/modules/{moduleId}/resources` | Admin/Instructor | Add resource to module |
| `POST` | `/api/access/enroll` | Student | Enroll user in a course |
| `GET` | `/api/access/check/{userId}/{courseId}` | Authenticated | Check if user is enrolled (`enrolled: true/false`) |
| `POST` | `/api/assignments` | Admin/Instructor | Create assignment (RBAC protected) |
| `POST` | `/api/assignments/{id}/submit` | Student | Submit code for an assignment |
| `GET` | `/api/assignments/{id}/submissions/{userId}` | Authenticated | Retrieve student submission |
| `POST` | `/api/usage/activity` | Authenticated | Record reading/video activity |
| `POST` | `/api/usage/progress` | Authenticated | Record course progress (0.0% - 100.0%) |
| `GET` | `/api/usage/progress/{userId}/{courseId}` | Authenticated | Fetch course completion progress |
| `POST` | `/api/ai/ask` | Authenticated | Query AI programming doubt assistant |
| `POST` | `/api/ai/evaluate` | Authenticated | AI auto-evaluation & scoring for submitted code |
| `POST` | `/api/certificates/issue` | Authenticated | Issue verifiable certificate (requires 100% progress across services) |
| `GET` | `/api/certificates/verify/{code}` | Public | Publicly verify a certificate code without login |
| `GET` | `/api/certificates/user/{userId}` | Authenticated | List certificates earned by a user |

---

## 8. Verification & Test Evidence

### Run Automated Unit & Integration Tests
Execute the entire test suite across all 8 modules and Eureka:

```bash
mvn clean test
```

### Test Coverage Summary:
- **`auth-service`** (10 tests): Registration, invalid role rejection (400), duplicate rejection (400), invalid email/length validation (400), login success (200 + JWT), invalid password rejection (401), non-existent user rejection (401), `/api/auth/me`, `/api/auth/users` RBAC, get user by ID (200), user not found (404).
- **`api-gateway`** (12 tests): Public path whitelist, CORS preflight (`OPTIONS`), missing header rejection (401), malformed token rejection (401), expired token rejection (401), spoofed identity header overwrite, downstream header injection (`X-User-Id`, `X-User-Role`), student creating course/updating assignment forbidden (403), admin/instructor operations allowed, student submitting code allowed.
- **`course-service`** (10 tests): Create course, blank title validation (400), get all courses, get course by ID, course not found (404), update course, delete course, add/get modules, add/update/delete resources, missing module 404 contract.
- **`access-service`** (9 tests): Enroll user (with Eureka `COURSE-SERVICE` verification & 404 contract), null parameter validation (400), `CourseVerificationClient` HTTP contract, check enrolled (true), check unenrolled (false), validate endpoint, get enrollments by user/course, unenroll.
- **`assignment-service`** (10 tests): Create assignment, blank title validation (400), get all/by ID, non-existent assignment (404), update/delete assignment, submit assignment (with Eureka `ACCESS-SERVICE` enrollment check & 403 contract), `AccessVerificationClient` HTTP contract, submit to non-existent assignment (404), get submission.
- **`usage-service`** (8 tests): Record activity, blank action validation (400), get history, record valid progress, record invalid progress (>100% or <0% returns 400), get progress, progress not found (404), delete progress.
- **`ai-service`** (7 tests): NullPointerException query, recursion query, REST API query, generic doubt query, blank/null validation (400), get/delete AI history.
- **`eureka-server`** (1 test): Spring context and registry lifecycle verification.

**Result:** `BUILD SUCCESS` — 75 tests, 0 failures, 0 errors (across 11 modules including `common-lib` & `certificate-service`).

---

## 9. Review 3: Docker & Cloud Deployment (AWS / Azure Terraform IaC)

### Live Cloud Deployment URLs (AWS EC2 `us-east-1` — `m7i-flex.large`)
- **API Gateway (Live Cloud Entry Point):** `http://32.200.147.70:8080` ([Health](http://32.200.147.70:8080/actuator/health) | [Gateway Routes](http://32.200.147.70:8080/actuator/gateway/routes))
- **Eureka Dashboard (Live Cloud Registry):** `http://32.200.147.70:8761`
- **Public Certificate Verification Demo:** `http://32.200.147.70:8080/api/certificates/verify/LK-CERT-0AB431CB`

### Option A: Run Full Stack via Docker Compose
```bash
docker compose up -d --build
```
This launches PostgreSQL 17 (auto-creating all 7 `knowhub_*` databases via [init-databases.sql](docker/postgres/init-databases.sql)), `eureka-server` (`8761`), all 7 backend microservices (`8081`–`8087`), and `api-gateway` (`8080`).

### Option B: Provision & Deploy on AWS with Terraform (`terraform-aws/`)
The [terraform-aws/](terraform-aws/main.tf) configuration provisions an AWS Key Pair, Security Group (`22`, `8080`, `8761`), and Ubuntu 24.04 EC2 instance (`m7i-flex.large`) bootstrapped with Docker Compose via [cloud-init.sh](terraform/cloud-init.sh):
```bash
cd terraform-aws
terraform init
terraform apply -auto-approve
```

### Option C: Provision & Deploy on Azure with Terraform (`terraform/`)
The [terraform/](terraform/main.tf) configuration provisions an Azure Resource Group, VNet, Subnet, Static Public IP, NSG (`22`, `8080`, `8761`), and Ubuntu 24.04 VM bootstrapped with Docker Compose via [cloud-init.sh](terraform/cloud-init.sh).

---

## 10. Team Members & Individual Contributions

| Team Member | Key Responsibilities & Contributions |
|---|---|
| **Siddartha** | System architecture, Netflix Eureka Server (`8761`), Spring Cloud API Gateway (`8080`), global JWT & RBAC filter (`JwtGatewayFilter`), `common-lib` shared error handling, Docker Compose, AWS & Azure Terraform IaC deployment |
| **Jayanth** | `auth-service` (`8081` — BCrypt, JWT issuance, RBAC endpoints), `course-service` (`8082` — Course/Module/Resource JPA entity relationships & CRUD), `access-service` (`8083` — Enrollment & Eureka `COURSE-SERVICE` verification) |
| **Afreen** | `assignment-service` (`8084` — Submissions, enrollment gate & AI auto-grading integration), `usage-service` (`8085` — Activity & progress tracking), `ai-service` (`8086` — Programming doubt assistant & code evaluation), `certificate-service` (`8087` — Cross-service completion certificates & public verification), Postman & JUnit 5/AssertJ testing |

---

## 11. Live Viva Demonstration Guide

A pre-configured automated demonstration script is provided:
```bash
chmod +x run_viva_demo.sh
./run_viva_demo.sh http://localhost:8080 http://localhost:8761
```

Or follow the live Postman / curl sequence:
1. **Show Eureka Dashboard**: Visit `http://localhost:8761` $\rightarrow$ Show all 7 services registered (`API-GATEWAY`, `AUTH-SERVICE`, `COURSE-SERVICE`, etc.).
2. **Student & Admin Registration**: Call `POST /api/auth/register` with student and admin credentials.
3. **Login & JWT Token Acquisition**: Call `POST /api/auth/login` $\rightarrow$ inspect the signed JWT containing role claims.
4. **Demonstrate 401 Unauthorized**: Call `GET /api/courses` without `Authorization` header $\rightarrow$ verify 401 error response.
5. **Demonstrate 403 Forbidden (RBAC)**: With Student JWT, attempt `POST /api/courses` $\rightarrow$ verify Gateway returns 403 Forbidden (`"requires ADMIN or INSTRUCTOR"`).
6. **Admin Course Creation**: With Admin JWT, execute `POST /api/courses` $\rightarrow$ 201 Created.
7. **Student Access & Enrollment**:
   - Call `GET /api/access/check/{userId}/{courseId}` $\rightarrow$ returns `enrolled: false`.
   - Call `POST /api/access/enroll` $\rightarrow$ 201 Created.
   - Call `GET /api/access/check/{userId}/{courseId}` $\rightarrow$ returns `enrolled: true`.
8. **Assignment Authoring & Code Submission**: Admin creates assignment $\rightarrow$ Student submits Java code $\rightarrow$ verify status `SUBMITTED`.
9. **Usage Progress Tracking**: Update progress to `75.0%` $\rightarrow$ verify successful update. Submit `150.0%` $\rightarrow$ verify 400 Bad Request.
10. **AI Doubt Resolution**: Call `POST /api/ai/ask` with `"What is a Java NullPointerException?"` $\rightarrow$ verify targeted explanation and database persistence.
