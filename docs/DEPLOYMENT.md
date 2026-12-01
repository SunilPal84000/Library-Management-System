# Production Deployment Guide — Advanced Library Management System

This guide covers configuring, migrating, deploying, and verifying the Library Management System in production.

---

## 1. Development vs. Production Profiles

The backend isolates development and production settings using Spring profiles:

| Setting | `dev` (`application-dev.properties`) | `prod` (`application-prod.properties`) |
|---|---|---|
| Schema DDL | `JPA_DDL_AUTO=update` | `JPA_DDL_AUTO=validate` (fail-fast against `schema.sql`) |
| Secrets | Dev fallback secret permitted | **Mandatory** `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `CORS_ALLOWED_ORIGINS` |
| Seeding (`DataInitializer`) | `APP_SEED_ENABLED=true` | `APP_SEED_ENABLED=false` |
| Swagger / OpenAPI | Enabled (`/swagger-ui.html`) | Disabled unless `SWAGGER_ENABLED=true` |
| Cookies (`HttpOnly`) | `COOKIE_SECURE=false` | `COOKIE_SECURE=true` (recommended behind HTTPS) |
| Error Responses | Detailed | Sanitized generic 500 JSON; stack traces logged to `logs/library-prod.log` |
| Health Probe | `/actuator/health` (`show-details=always`) | `/actuator/health` (`show-details=when_authorized` for `ADMIN`) |

---

## 2. Production Environment Variables

Configure via your host secret manager, systemd environment file, or a local `.env` (never commit `.env` to Git):

| Variable | Required | Example / Production Guidance |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | Yes | `prod` |
| `SERVER_PORT` | No | `8080` |
| `DB_URL` | Yes | `jdbc:mysql://db.internal:3306/library_management?useSSL=true&allowPublicKeyRetrieval=false&serverTimezone=UTC` |
| `DB_USERNAME` | Yes | Dedicated least-privilege MySQL user (`library_app`) |
| `DB_PASSWORD` | Yes | Strong randomly generated password |
| `JPA_DDL_AUTO` | Recommended | `validate` |
| `JWT_SECRET` | Yes | Cryptographically random string (>= 64 chars / 32+ bytes) |
| `JWT_EXPIRATION_MS` | No | `86400000` (24 hours) |
| `COOKIE_SECURE` | Yes (HTTPS) | `true` when terminated over TLS/HTTPS |
| `CORS_ALLOWED_ORIGINS` | Yes | Explicit comma-separated origin(s), e.g. `https://library.example.edu` |
| `SWAGGER_ENABLED` | No | `false` |
| `APP_SEED_ENABLED` | No | `false` (`true` only on first bootstrap if seeding initial admin) |
| `GATEWAY_PROVIDER` | Optional | `RAZORPAY` |
| `GATEWAY_KEY_ID` | Optional | Live/test gateway Key ID (leave empty to disable online gateway checkout) |
| `GATEWAY_KEY_SECRET` | Optional | Live/test gateway Key Secret |
| `LOG_FILE` | No | `/var/log/library/library-prod.log` or `logs/library-prod.log` |

Generate a secure 64-byte JWT secret:

```bash
openssl rand -hex 48
```

---

## 3. MySQL 8.0 Production Setup & Migration

### A. Provision Dedicated Database & Least-Privilege User

```sql
CREATE DATABASE IF NOT EXISTS library_management
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

CREATE USER 'library_app'@'%' IDENTIFIED BY 'REPLACE_WITH_STRONG_PASSWORD';
GRANT SELECT, INSERT, UPDATE, DELETE, EXECUTE ON library_management.* TO 'library_app'@'%';
FLUSH PRIVILEGES;
```

### B. Versioned Migrations (`Flyway`) & Manual Schema Setup

The backend now includes **Flyway versioned migrations** (`backend/src/main/resources/db/migration/`):
- `V1__init_schema.sql` — Creates all 15 normalized InnoDB tables (`utf8mb4_unicode_ci`).
- `V2__seed_defaults.sql` — Seeds core security roles and default `library_settings`.

On startup (including `SPRING_PROFILES_ACTIVE=prod` with `JPA_DDL_AUTO=validate`), Flyway executes pending versioned scripts and records them in `flyway_schema_history` (existing manually initialized schemas are baselined cleanly at `V1`), after which Hibernate validates the live MySQL schema.

To apply scripts manually in MySQL Workbench / CLI first:

```bash
mysql -h <DB_HOST> -u root -p library_management < database/schema.sql
mysql -h <DB_HOST> -u root -p library_management < database/seed-data.sql
```

> **Security Note:** Immediately change or disable any default demo passwords after initial login, or create your production Admin user via SQL / `ADMIN_SEED_*` one-time bootstrap and set `APP_SEED_ENABLED=false` afterward.

---

## 4. Deployment Options

### Option A: Docker Compose (`MySQL 8.0 + Spring Boot + Nginx`)

1. Copy `.env.example` to `.env` and fill in `MYSQL_ROOT_PASSWORD`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, and `CORS_ALLOWED_ORIGINS`.
2. Start the full stack:

```bash
docker compose up -d --build
```

3. Verify container health:

```bash
docker compose ps
docker compose logs -f backend
```

### Option B: Standalone Production JAR + Nginx Reverse Proxy

1. Build and test the JAR:

```powershell
.\mvn.cmd -f .\backend\pom.xml clean package
```

2. Export production environment variables and run with the `prod` profile (`JWT_SECRET`, `DB_USERNAME`, `DB_PASSWORD`, `CORS_ALLOWED_ORIGINS` set in environment):

```powershell
$env:SPRING_PROFILES_ACTIVE = "prod"
$env:JPA_DDL_AUTO = "validate"
$env:COOKIE_SECURE = "false" # Set "true" behind HTTPS
$env:CORS_ALLOWED_ORIGINS = "https://library.example.edu"
java -XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -jar .\backend\target\library-management-system-1.0.0.jar
```

3. Configure Nginx using [frontend/nginx.conf](../frontend/nginx.conf) (add TLS/Let's Encrypt `listen 443 ssl;` server block in front of port 8080).

---

## 5. Post-Deployment Verification Checklist

Run these live checks after deployment:

1. **Actuator Health Check**
   ```bash
   curl -fsS http://localhost:8080/actuator/health
   # Expected: {"status":"UP","groups":["liveness","readiness"]}
   ```
2. **Liveness / Readiness Probes**
   ```bash
   curl -fsS http://localhost:8080/actuator/health/readiness
   # Expected: {"status":"UP"}
   ```
3. **Swagger Disabled Check (when `SWAGGER_ENABLED=false`)**
   ```bash
   curl -i http://localhost:8080/swagger-ui.html
   # Expected: HTTP 404 (not exposed in production)
   ```
4. **Sanitized Error & Security Check**
   - Hit `GET /api/admin/users` unauthenticated -> `HTTP 401` JSON without stack trace.
   - Login via `POST /api/auth/login` -> `Set-Cookie: LMS_ACCESS_TOKEN=...; HttpOnly` (plus `Secure` when `COOKIE_SECURE=true` / HTTPS).
   - Send `Origin: https://untrusted-site.com` on `/api/public/books` -> verify CORS rejects unapproved origin (`Access-Control-Allow-Origin` omitted).
5. **Database & Business Smoke Check**
   - Load `/index.html` cleanly and verify `/api/public/books` returns catalog data from MySQL.
   - Verify logs are writing to the configured `LOG_FILE`.
