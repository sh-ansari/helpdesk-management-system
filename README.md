# Helpdesk Management System

A full-stack Helpdesk Management System built with **Java 21**, **Spring Boot 4**, **Spring Security (JWT)**, **Spring Data JPA**, **Flyway**, **MySQL / H2**, **React.js**, and **Material UI**.

---

## Architecture & Modules

> 📖 **Detailed Guide**: Read the [Step-by-Step Architecture & Code Walkthrough](docs/ARCHITECTURE_WALKTHROUGH.md) (includes the visual request, authentication & authorization flow diagram and interview summary).

The repository contains two applications:

```text
helpdesk-management-system/
├── helpdesk-system/     # Spring Boot 4 REST API (Maven)
└── helpdesk-ui/         # React.js + Material UI SPA (Vite)
```

### Backend (`helpdesk-system`)
Layered architecture (`Controller` → `Service` → `Repository` → `Entity`) organized by feature:
- **`auth`**: Employee registration, JWT login, current user profile (`/api/v1/auth/**`), BCrypt password hashing, OAuth2 Resource Server JWT validation.
- **`user`**: Admin user management, role updates, account activation/deactivation, active support agent lookup (`/api/v1/users/**`).
- **`ticket`**: Ticket creation (`HD-xxxxx`), pagination/sorting/filtering via JPA `Specification`, `@EntityGraph` eager relation fetching, optimistic locking (`@Version`), assignment, and role-enforced state machine (`OPEN`, `IN_PROGRESS`, `RESOLVED`, `CLOSED`).
- **`comment`**: Chronological ticket comments with public vs. internal support note visibility (`/api/v1/tickets/{ticketId}/comments`).
- **`dashboard`**: Role-aware summary metrics and recent tickets (`/api/v1/dashboard/summary`).
- **`common` & `config`**: Global exception handling (`ApiErrorResponse` with Micrometer `traceId` and `fieldErrors`), Flyway migrations (`V1__init_schema.sql`), CORS, and OpenAPI/Swagger configuration.

### Frontend (`helpdesk-ui`)
- React 19 + React Router + Material UI v6 + Axios
- JWT session management via `AuthContext` and Axios interceptors
- Protected routes & role-based UI (`ADMIN`, `SUPPORT_AGENT`, `EMPLOYEE`)
- Dashboard KPIs, searchable/filterable/sortable Tickets table, Ticket Detail workflow & comments, Admin User Management

---

## Tech Stack

- **Backend**: Java 21, Spring Boot 4.2.0, Spring Security, Spring Data JPA, Flyway, Bean Validation, Lombok, Springdoc OpenAPI, JUnit 5, Mockito
- **Database**: H2 in MySQL compatibility mode (dev) / MySQL 8 (prod)
- **Frontend**: React.js, Material UI, React Router, Axios, Vite, Vitest, React Testing Library

---

## Prerequisites

- **Java 21+**
- **Node.js 20+** and **npm**
- **MySQL 8+** *(optional — `dev` profile runs out-of-the-box with H2 in-memory database)*

---

## Getting Started (Local Development)

### 1. Run the Backend (`helpdesk-system`)

```bash
cd helpdesk-system
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

The backend starts on `http://localhost:8080` using the `dev` profile (`H2` in-memory database + Flyway migrations + seeded demo users).

- **Swagger UI** *(dev profile only)*: http://localhost:8080/swagger-ui.html
- **H2 Console** *(dev profile only)*: http://localhost:8080/h2-console (`jdbc:h2:mem:helpdeskdb`, user `sa`, blank password)

### 2. Run the Frontend (`helpdesk-ui`)

```bash
cd helpdesk-ui
npm install
npm run dev
```

The React app starts on `http://localhost:5173` and proxies `/api` requests to `http://localhost:8080`.

---

## Default Dev Credentials

Seeded automatically on startup when running with the `dev` profile (`DevDataInitializer`):

| Role | Email | Password |
| :--- | :--- | :--- |
| `ADMIN` | `admin@helpdesk.com` | `Admin@123` |
| `SUPPORT_AGENT` | `agent@helpdesk.com` | `Agent@123` |
| `EMPLOYEE` | `employee@helpdesk.com` | `Employee@123` |

*(The Login page also includes one-click **Dev Quick Fill** chips for these accounts.)*

---

## Production Configuration (`prod` profile)

Run with `--spring.profiles.active=prod` and configure the following environment variables:

| Variable | Description | Default |
| :--- | :--- | :--- |
| `DB_URL` | MySQL JDBC URL | `jdbc:mysql://localhost:3306/helpdesk_db?useSSL=true&serverTimezone=UTC` |
| `DB_USERNAME` | MySQL username | `helpdesk_user` |
| `DB_PASSWORD` | MySQL password | *(empty)* |
| `JWT_SECRET` | HMAC-SHA256 signing secret (min 32 chars) | *(required)* |
| `CORS_ALLOWED_ORIGINS` | Comma-separated frontend origins | `http://localhost:3000` |

---

## REST API Overview

| Module | Endpoint | Access |
| :--- | :--- | :--- |
| **Auth** | `POST /api/v1/auth/register` | Public |
| | `POST /api/v1/auth/login` | Public |
| | `GET /api/v1/auth/me` | Authenticated |
| **Users** | `GET /api/v1/users` | `ADMIN` |
| | `GET /api/v1/users/agents` | `ADMIN`, `SUPPORT_AGENT` |
| | `GET /api/v1/users/{id}` | `ADMIN` or self |
| | `POST /api/v1/users` | `ADMIN` |
| | `PUT /api/v1/users/{id}` | `ADMIN` |
| | `PATCH /api/v1/users/{id}/status` | `ADMIN` |
| **Tickets** | `GET /api/v1/tickets` | Authenticated *(employees scoped to own)* |
| | `GET /api/v1/tickets/{id}` | `ADMIN`, `SUPPORT_AGENT`, or ticket creator |
| | `POST /api/v1/tickets` | Authenticated |
| | `PUT /api/v1/tickets/{id}` | Creator (`OPEN` only for employee) or Staff (not `CLOSED`) |
| | `PATCH /api/v1/tickets/{id}/assign` | `ADMIN`, `SUPPORT_AGENT` |
| | `PATCH /api/v1/tickets/{id}/status` | Role-validated transitions |
| **Comments** | `GET /api/v1/tickets/{ticketId}/comments` | Ticket access *(internal notes hidden from employees)* |
| | `POST /api/v1/tickets/{ticketId}/comments` | Ticket access *(internal notes Staff only; blocked on `CLOSED`)* |
| **Dashboard** | `GET /api/v1/dashboard/summary` | Authenticated *(role-scoped)* |

---

## Running Tests

### Backend Tests (JUnit 5 + Mockito + Spring Boot Integration)
```bash
cd helpdesk-system
./mvnw test
```

### Frontend Tests & Production Build (Vitest + React Testing Library + Vite)
```bash
cd helpdesk-ui
npm test
npm run build
```
# helpdesk-management-system
# helpdesk-management-system
