# Helpdesk Management System — Step-by-Step Architecture & Code Walkthrough

Use this guide to understand, review, and explain every layer of the **Helpdesk Management System** from startup to database persistence and UI rendering.

---

## Visual Overview: Request, Authentication & Authorization Flow

![Helpdesk Management System — Request, Authentication and Authorization Flow](./request-auth-flow.jpg)

---

## 1. High-Level Architecture & Design Philosophy

The project is split into two cleanly separated applications:
- **Backend (`helpdesk-system/`)**: Java 21 + Spring Boot 4 REST API following a **feature-packaged layered architecture** (`Controller → Service → Repository → Entity`).
- **Frontend (`helpdesk-ui/`)**: React 19 + Material UI v6 SPA using React Router v7 and Axios.

### Key Architectural Choices
| Decision | Why We Chose It |
| :--- | :--- |
| **Feature-based packages** (`auth`, `user`, `ticket`, `comment`, `dashboard`) | Easier to navigate and maintain than giant `controllers/` or `services/` folders. |
| **Java `record` DTOs + Bean Validation** | Immutable request/response contracts with declarative validation (`@NotBlank`, `@Size`, `@Email`, `@NotNull`), never exposing JPA entities directly. |
| **Stateless JWT (OAuth2 Resource Server)** | Scales cleanly without server-side session memory, while still enforcing immediate revocation via a lightweight DB lookup per request. |
| **Flyway + `ddl-auto=validate`** | Schema changes are versioned in SQL (`V1__init_schema.sql`), preventing accidental Hibernate schema drift in production. |
| **`open-in-view=false` + `@EntityGraph`** | Prevents lazy-loading N+1 queries during JSON serialization in controllers. |

---

## 2. Step-by-Step Lifecycle: From Startup to API Response

### Step 1 — Application Startup & Database Initialization
1. **Entry Point** (`HelpdeskSystemApplication.java`): Boots Spring Boot and scans `com.helpdesk.*`.
2. **Configuration & Profiles**:
   - `src/main/resources/application.properties` defines shared safe defaults (`open-in-view=false`, `ddl-auto=validate`, `flyway.enabled=true`, `server.error.include-message=never`, JWT expiration `86400s`). **No `dev` profile is active by default.**
   - `application-dev.properties` (activated via `-Dspring-boot.run.profiles=dev`) configures in-memory **H2 in MySQL compatibility mode** (`MODE=MySQL`), H2 console, SQL logging, and a dev JWT secret.
   - `application-prod.properties` (`--spring.profiles.active=prod`) connects to **MySQL 8** via environment variables (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `CORS_ALLOWED_ORIGINS`) and disables H2 console + Swagger UI.
3. **Flyway Migration** (`db/migration/V1__init_schema.sql`): Creates `users`, `tickets`, and `ticket_comments` tables with foreign keys, unique constraints (`uk_users_email`, `uk_tickets_number`), and composite indexes (`idx_users_role_active`, `idx_tickets_status_priority`, `idx_comments_ticket_created`).
4. **Dev Seed Data** (`DevDataInitializer.java`, `@Profile("dev")`): Runs on startup in `dev` mode only and seeds `admin@helpdesk.com`, `agent@helpdesk.com`, and `employee@helpdesk.com` with BCrypt-hashed passwords.
5. **JPA Auditing** (`JpaAuditingConfig.java` + `BaseAuditableEntity.java`): Automatically populates `createdAt` and `updatedAt` timestamps on entities.

---

### Step 2 — Authentication Flow (Register, Login & Session Restore)

#### A. User Registration (`POST /api/v1/auth/register`)
1. `AuthController.register(@Valid RegisterRequest)` validates `fullName`, `email`, `password` (8–72 chars to align with BCrypt's 72-byte limit), and optional `department`.
2. `AuthService.register()` normalizes email (`trim().toLowerCase()`), checks uniqueness (`DuplicateResourceException` → `409 Conflict`), hashes the password with **BCrypt** (`BCryptPasswordEncoder`), and **always assigns `Role.EMPLOYEE`** (preventing privilege escalation on self-signup).
3. `JwtTokenService.generateToken(user)` signs an **HS256** JWT containing `iss=helpdesk-system`, `sub=email`, `userId`, `role`, `fullName`, `iat`, and `exp`.
4. Returns `201 Created` with `AuthResponse` (`accessToken`, `tokenType="Bearer"`, `expiresIn`, `user`).

#### B. Login (`POST /api/v1/auth/login`)
1. `AuthService.login()` delegates credential verification to Spring Security's `AuthenticationManager`.
2. `CustomUserDetailsService.loadUserByUsername(email)` loads the user from `UserRepository` and maps `!user.isActive()` to `disabled(true)`.
3. Spring Security verifies the raw password against `passwordHash` using `BCryptPasswordEncoder` and rejects disabled accounts with `401 Unauthorized`.
4. On success, `JwtTokenService` issues the signed JWT and `AuthController` returns `200 OK`.
5. On the frontend, `AuthContext.jsx` stores the JWT in `localStorage` (`helpdesk_access_token`) and updates `user` state.

#### C. Page Reload / Session Restore (`GET /api/v1/auth/me`)
1. When the React app mounts, `AuthContext` checks `localStorage`. If a token exists, it calls `GET /api/v1/auth/me`.
2. If the token is valid and the user is active, `AuthContext` restores `user`. If the backend returns `401`, the Axios interceptor clears `localStorage` and redirects to `/login`.

---

### Step 3 — Every Protected Request: Security Filter Chain & Authorization

Every request to `/api/v1/**` passes through a **defense-in-depth pipeline**:

1. **Frontend Guard (`ProtectedRoute.jsx`)**:
   - Checks `user` from `AuthContext` (redirects unauthenticated visitors to `/login`).
   - Checks `allowedRoles` (e.g., `/users` requires `ADMIN`; non-admins redirect to `/dashboard`).
2. **Axios Request Interceptor (`client.js`)**:
   - Reads `helpdesk_access_token` from `localStorage` and attaches `Authorization: Bearer <token>`.
3. **Proxy (`vite.config.js` / reverse proxy in prod)**:
   - Forwards `/api/**` requests to the Spring Boot backend (`:8080`).
4. **CORS & Stateless Session (`SecurityConfig.java` + `CorsConfig.java`)**:
   - Applies allowed origins from `app.cors.allowed-origins`.
   - Enforces `SessionCreationPolicy.STATELESS` (no `JSESSIONID` cookies; CSRF disabled because Bearer headers aren't auto-sent by browsers).
   - Sets `X-Frame-Options: DENY` outside `dev` (and `SAMEORIGIN` in `dev` only for H2 console).
5. **Endpoint Matching (`SecurityConfig.java`)**:
   - Public: `/api/v1/auth/login`, `/api/v1/auth/register`, `/error`.
   - `dev`-only: `/swagger-ui.html`, `/swagger-ui/**`, `/v3/api-docs/**`, `/h2-console/**` (blocked outside `dev`).
   - Everything else requires authentication.
6. **JWT Signature + Live DB Validation (`JwtConfig.java`)**:
   - `NimbusJwtDecoder` verifies the **HS256** HMAC signature (`app.jwt.secret`, minimum 32 bytes) and token expiration.
   - `JwtAuthenticationConverter` looks up `userRepository.findByEmailIgnoreCase(jwt.getSubject())`:
     - If the user was deleted or `!user.isActive()`, it throws `InsufficientAuthenticationException` → **`401 Unauthorized`** (so deactivated users are locked out **immediately**, without waiting for JWT expiration).
     - Grants authority `"ROLE_" + user.getRole().name()` from the **live database record**, so demoting an admin takes effect immediately.
7. **Method-Level RBAC (`@PreAuthorize`)**:
   - Controllers enforce role rules before hitting services (e.g., `@PreAuthorize("hasRole('ADMIN')")` on `/api/v1/users/**`, `@PreAuthorize("hasAnyRole('ADMIN', 'SUPPORT_AGENT')")` on `/api/v1/tickets/{id}/assign` and `/api/v1/users/agents`).
8. **Service-Layer Ownership & Business Rules**:
   - Even if an authenticated `EMPLOYEE` reaches `GET /api/v1/tickets/{id}`, `TicketService.findAccessibleTicket()` verifies `ticket.createdBy.id == caller.id`, throwing `AccessDeniedException` (`403 Forbidden`) otherwise.

---

### Step 4 — Core Business Modules Explained

#### 1. User Management (`com.helpdesk.user`)
- **Admin CRUD**: `GET /api/v1/users` (filtered by `role`, `active`, `search` using `UserSpecification` with escaped `LIKE` wildcards), `POST /api/v1/users`, `PUT /api/v1/users/{id}`, `PATCH /api/v1/users/{id}/status`.
- **Safety Guards (`UserService.java`)**:
  - Prevents an admin from deactivating their own account.
  - Prevents demoting or deactivating the **last active `ADMIN`** (`countByRoleAndActiveTrue(Role.ADMIN) <= 1`).
- **Agent Lookup**: `GET /api/v1/users/agents` returns active `SUPPORT_AGENT` accounts for ticket assignment dropdowns.

#### 2. Ticket Management (`com.helpdesk.ticket`)
- **Creation (`POST /api/v1/tickets`)**: Saves a temporary ticket number inside `@Transactional`, receives the DB-generated `id`, and formats `ticketNumber` as `HD-00001`, `HD-00002`, etc.
- **Querying (`GET /api/v1/tickets`)**:
  - `EMPLOYEE` queries are automatically scoped (`createdById = caller.id`).
  - Dynamic filtering via `TicketSpecification` (status, priority, category, assignee, unassignedOnly, escaped `%`/`_`/`\` search across ticket number, title, and description).
  - Bounded pagination (`size` 1–100) and whitelisted `ALLOWED_SORT_FIELDS` to prevent invalid sort injection.
  - `TicketRepository` uses `@EntityGraph(attributePaths = {"createdBy", "assignedTo"})` to load ticket + users in a single join query.
- **Concurrency Control**: `Ticket` has `@Version`; concurrent edits throw `ObjectOptimisticLockingFailureException`, mapped to `409 Conflict`.
- **Assignment (`PATCH /api/v1/tickets/{id}/assign`)**: Validates assignee is active and `SUPPORT_AGENT`/`ADMIN`; auto-moves `OPEN` tickets to `IN_PROGRESS`.
- **Status State Machine (`PATCH /api/v1/tickets/{id}/status`)**:
  - `OPEN` → `IN_PROGRESS` or `CLOSED`
  - `IN_PROGRESS` → `RESOLVED` or `OPEN` (clears assignee if moved back to `OPEN`)
  - `RESOLVED` → `CLOSED` or `IN_PROGRESS` (reopen clears `resolvedAt`)
  - `CLOSED` → terminal state (no edits, no comments, no further transitions)
  - Employees can only close `OPEN`/`RESOLVED` tickets or reopen `RESOLVED` tickets back to `IN_PROGRESS`.

#### 3. Comments (`com.helpdesk.comment`)
- `GET /api/v1/tickets/{ticketId}/comments` & `POST /api/v1/tickets/{ticketId}/comments`.
- **Internal Support Notes**: Staff (`ADMIN` / `SUPPORT_AGENT`) can mark comments `internal = true`. Employees cannot post internal notes (`403`) and `CommentService.getComments()` filters out internal notes when the caller is an `EMPLOYEE`.
- Blocked completely when ticket status is `CLOSED` (`400 Bad Request`).

#### 4. Dashboard (`com.helpdesk.dashboard`)
- `GET /api/v1/dashboard/summary` aggregates counts by `status`, `priority`, `category`, unassigned active count, assigned-to-me count, and top-5 recent tickets using grouped JPQL queries (`DashboardService.java`).
- Automatically scoped to the logged-in user's own tickets if `EMPLOYEE`, or system-wide if `SUPPORT_AGENT`/`ADMIN`.

---

### Step 5 — Global Exception Handling & Traceability

- `SecurityConfig` routes filter-level `AuthenticationException` (`401`) and `AccessDeniedException` (`403`) into Spring's `HandlerExceptionResolver` so even security errors return uniform JSON instead of HTML error pages.
- `GlobalExceptionHandler` (`@RestControllerAdvice`) returns `ApiErrorResponse`:
  ```json
  {
    "timestamp": "2026-12-10T18:45:39Z",
    "status": 403,
    "error": "Forbidden",
    "message": "You do not have permission to perform this action",
    "path": "/api/v1/users",
    "traceId": "6b1af353cc1759167e93911aad667a59",
    "fieldErrors": null
  }
  ```
- Every error includes a **Micrometer Brave `traceId`** for log correlation without ever exposing stack traces to clients.

---

### Step 6 — Frontend Architecture & UX (`helpdesk-ui`)

- **Theming (`ThemeContext.jsx` + `theme.js`)**: Supports Light/Dark mode persisted in `localStorage`.
- **App Shell (`Layout.jsx`)**: Responsive permanent/temporary MUI `Drawer` sidebar + top `AppBar` with user badge, theme toggle, and logout.
- **Pages**:
  - `DashboardPage.jsx`: Compact single-row KPI cards, 2-column Priority & Category breakdown grids (clickable to filter `/tickets`), and **Recent Tickets** table above the fold.
  - `TicketsPage.jsx`: Syncs with URL search params (`?status=`, `?priority=`, `?category=`, `?unassignedOnly=`, `?assignedToMe=`), debounced search (300ms), server-side sorting & pagination.
  - `TicketDetailPage.jsx`: Displays ticket metadata, comments/internal notes, non-blocking agent lookup, workflow transition buttons, and in-dialog error handling.
  - `UsersPage.jsx`: Admin user table with search/role/status filters, Create/Edit user dialogs, and inline Activate/Deactivate controls.

---

## 3. 2-Minute Interview Walkthrough Script

> *"I built a full-stack Helpdesk Management System using Java 21, Spring Boot 4, Spring Security with JWT, Flyway, MySQL/H2, and React with Material UI.*
>
> *On the backend, I structured the app by domain modules (`auth`, `user`, `ticket`, `comment`, `dashboard`) following a thin-controller, service-driven layered architecture with immutable Java record DTOs and Bean Validation. Flyway manages versioned database migrations (`ddl-auto=validate`), and I used `@EntityGraph` plus `open-in-view=false` to avoid N+1 query issues.*
>
> *For security, login uses BCrypt and issues a stateless HS256 JWT via Spring's OAuth2 Resource Server. On every protected request, `JwtAuthenticationConverter` validates the user's active status and live role from the database so deactivated or demoted users lose access immediately. Authorization is enforced at three levels: route/method security (`@PreAuthorize`), service-layer ownership checks (employees can only access their own tickets and never see internal staff notes), and a strict ticket status state machine with `@Version` optimistic locking.*
>
> *Errors flow through a centralized `@RestControllerAdvice` returning consistent JSON with Micrometer `traceId`s. On the frontend, React + MUI provides dark/light mode, role-protected routes, Axios JWT interceptors with automatic `401` logout handling, and a compact interactive dashboard that deep-links directly into filtered ticket views."*
