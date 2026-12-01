# 📚 Advanced Library Management System (Enterprise Edition)

A modular, full-stack, production-oriented Library Management System with strictly separated **Frontend**, **Backend**, **Database**, and **Documentation** directories.

---

## 🛠️ Tech Stack

- **Frontend (`frontend/`):** HTML5, CSS3, Bootstrap 5.3, Vanilla ES6+ JavaScript, Fetch API
- **Backend (`backend/`):** Java 21, Spring Boot 3.3.5 (Web, Data JPA, Security, Validation), JWT (JJWT 0.12.6), OpenPDF 1.3.39, Springdoc OpenAPI 3 (Swagger), Maven
- **Database (`database/`):** MySQL 8.0, Hibernate ORM
- **Testing:** JUnit 5, Mockito, H2 (test scope)

---

## 📂 Complete Project Structure

```text
LibraryManagementSystem/
│
├── frontend/
│   ├── index.html                   # Public Catalog & Landing Page
│   ├── login.html                   # JWT Login & Forgot Password
│   ├── register.html                # Student Self-Registration
│   ├── admin-dashboard.html         # Admin Portal (Books, Staff, Logs, Settings)
│   ├── librarian-dashboard.html     # Librarian Circulation Desk
│   ├── student-dashboard.html       # Student Portal (Loans, Requests, Receipts)
│   ├── books.html                   # Book Catalog & Inventory Page
│   ├── students.html                # Student Membership Directory
│   ├── issue-books.html             # Book Issue & Request Approval Desk
│   ├── return-books.html            # Book Return & Fine Assessment Desk
│   ├── payments.html                # Counter Fee & Fine Payments
│   ├── receipts.html                # Official PDF Receipts Archive
│   ├── reports.html                 # Analytics & CSV Exports
│   │
│   ├── assets/
│   │   ├── css/main.css             # Responsive Dashboard & Auth Styles
│   │   ├── js/
│   │   │   ├── api.js               # Fetch API Client + JWT Interceptor + Toast
│   │   │   ├── auth.js              # Role-Based AuthGuard & Router
│   │   │   └── components.js        # Shared Component Loader Utilities
│   │   └── images/library-logo.svg  # Vector Brand Logo
│   └── components/
│       ├── navbar.html              # Reusable Top Navbar Snippet
│       └── sidebar.html             # Reusable Sidebar Snippet
│
├── backend/
│   ├── pom.xml                      # Spring Boot Maven Project & Dependencies
│   └── src/
│       ├── main/
│       │   ├── java/com/library/
│       │   │   ├── controller/      # REST API Controllers
│       │   │   ├── service/         # Business Logic & OpenPDF Receipt Service
│       │   │   ├── repository/      # Spring Data JPA Repositories
│       │   │   ├── entity/          # JPA Entities & Enums
│       │   │   ├── dto/             # Validation DTOs & Records
│       │   │   ├── security/        # JWT Service, Filter, SecurityConfig
│       │   │   ├── config/          # App Properties & DataInitializer
│       │   │   ├── exception/       # GlobalExceptionHandler & Custom Exceptions
│       │   │   └── LibraryManagementApplication.java
│       │   └── resources/
│       │       ├── application.properties # Spring Boot & MySQL Config
│       │       └── db/
│       │           ├── schema.sql
│       │           └── seed-data.sql
│       └── test/
│           └── java/com/library/service/
│               ├── BookServiceTest.java
│               ├── IssueReturnServiceTest.java
│               └── PaymentServiceTest.java
│
├── database/
│   ├── schema.sql                   # Normalized MySQL 8 DDL (15 tables)
│   └── seed-data.sql                # Initial Roles, Settings, Books, Admin & Librarian
│
├── docs/
│   └── API-DOCUMENTATION.md         # REST API Reference & Payloads
│
├── .gitignore
├── .env.example
├── start.ps1                        # PowerShell Backend Launcher
├── run.bat                          # Windows Batch Backend Launcher
└── README.md
```

---

## ⚡ How to Run the Project

### Step 1: Configure Database (`MySQL 8.0`)
1. Make sure MySQL 8 is running on `localhost:3306`.
2. Optionally import schema/seed scripts manually (Hibernate also auto-creates/updates schema and `DataInitializer` seeds default accounts on startup):
```bash
mysql -u root -p < database/schema.sql
mysql -u root -p < database/seed-data.sql
```
3. Configure `.env` (copy from `.env.example`) or adjust `backend/src/main/resources/application.properties` (`DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`).

---

### Step 2: Run the Backend (Spring Boot)
```powershell
cd backend
..\mvn.cmd spring-boot:run
```
Or from the project root on Windows:
```powershell
.\start.ps1
```
Backend API runs at **`http://localhost:8080`**  
Health endpoint runs at **`http://localhost:8080/actuator/health`**  
Swagger UI (enabled in `dev` profile) runs at **`http://localhost:8080/swagger-ui.html`**

For **Production Deployment** (separate `prod` profile, MySQL hardening, Docker Compose, Nginx config, and verification steps), see **[docs/DEPLOYMENT.md](docs/DEPLOYMENT.md)**.

---

### Step 3: Run the Frontend (Separated Static Server or Directly via Backend)

**Option A — Run Frontend as an Independent Server (Recommended for Development):**
```powershell
cd frontend
python -m http.server 3000
# OR with Node: npx serve . -l 3000
```
Open **`http://localhost:3000/index.html`** in your browser (`frontend/assets/js/api.js` automatically points API requests to `http://localhost:8080/api` with CORS enabled).

**Option B — Access Directly via Backend:**
Because `spring.web.resources.static-locations` points to `file:../frontend/`, you can also visit **`http://localhost:8080/index.html`** when running the backend without duplicating files.

---

## 🔑 Default Credentials

| Role | Email | Password |
| :--- | :--- | :--- |
| **Admin** | `admin@library.edu` | `Admin@Library2026!` |
| **Librarian** | `librarian@library.edu` | `Librarian@2026!` |
| **Student** | Register on `register.html` | User-defined |

---

## 🧪 Run Unit Tests

```powershell
cd backend
..\mvn.cmd test
```
