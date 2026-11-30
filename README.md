# 📚 Advanced Library Management System (Enterprise Edition)

A full-stack, production-grade Library Management System built with **Java 21**, **Spring Boot 3.3.5**, **Spring Security 6**, **Spring Data JPA**, **MySQL 8**, **OpenPDF**, and **Bootstrap 5.3**.

---

## 🚀 Live Access

The backend application is already built and running live on:
- **Web Application Portal:** [http://localhost:8080](http://localhost:8080)
- **Interactive Swagger / OpenAPI UI:** [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
- **OpenAPI Schema Definition:** [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs)

---

## 👥 Default User Roles & Credentials

The system automatically initializes and seeds these accounts on first startup:

| Role | Email | Password | Access / Capabilities |
| :--- | :--- | :--- | :--- |
| **Admin** | `admin@library.edu` | `Admin@Library2026!` | Full system control: Manage staff, categories, system settings, global payment history, audit logs, and metrics. |
| **Librarian** | `librarian@library.edu` | `Librarian@2026!` | Circulation desk: Issue/return books, assess fines, approve borrow requests, register students, and record counter payments. |
| **Student** | Registered via UI | User-chosen | Student portal: View borrowed books & due dates, request books, view fines, download official PDF receipts, manage profile. |

---

## 🛠️ Architecture & Tech Stack

### Backend
- **Java:** JDK 21 (LTS)
- **Framework:** Spring Boot 3.3.5 (Spring Web, Spring Data JPA, Spring Security, Validation)
- **Security:** Stateless JWT authentication (JJWT 0.12.6) with BCrypt password hashing
- **Database:** MySQL 8.0 with InnoDB and HikariCP connection pooling
- **Document Generation:** OpenPDF 1.3.39 for official dynamic payment receipts
- **API Documentation:** Springdoc OpenAPI 2.6.0 (Swagger 3)
- **Testing:** JUnit 5, Mockito

### Frontend
- **HTML5 & CSS3:** Responsive modern layout, custom glassmorphism components
- **Bootstrap 5.3:** Responsive grid system, modals, forms, and badges
- **JavaScript (ES6+):** Modular client with centralized Fetch API interceptor (`api.js`) and role-based Auth Guard (`auth.js`)

---

## ⚡ How to Run the Application

If you ever need to restart the application manually:

### Option 1: Double-Click or Run Batch File (Windows)
```cmd
cd E:\JAVA
run.bat
```

### Option 2: Run via PowerShell Startup Script
```powershell
cd E:\JAVA
.\start.ps1
```

### Option 3: Run via Maven Directly
```cmd
cd E:\JAVA
.\mvn.cmd spring-boot:run
```

---

## 🧪 Running Unit Tests

All unit tests verify book stock limits, borrowing rules, overdue fine calculations, and payment processing:
```cmd
cd E:\JAVA
.\mvn.cmd test
```
*(All 8 tests passing with 0 failures).*

---

## 📂 Project Directory Structure

```text
E:\JAVA
├── .env                          # Active environment variables (MySQL credentials, JWT secret)
├── .env.example                  # Environment template
├── pom.xml                       # Maven build descriptor with all dependencies
├── mvn.cmd                       # Project Maven runner
├── mvnw.cmd                      # Project Maven wrapper
├── start.ps1                     # PowerShell automated startup script
├── run.bat                       # Windows double-click launcher
├── src
│   ├── main
│   │   ├── java/com/library/lms
│   │   │   ├── config/           # App, JWT, Gateway properties & DataInitializer
│   │   │   ├── controller/       # Auth, Book, User, IssueReturn, Payment, Dashboard REST controllers
│   │   │   ├── dto/              # Strongly-typed Records and DTOs
│   │   │   ├── entity/           # JPA entities & Enums (User, Book, Issue, Return, Fine, Payment, Receipt)
│   │   │   ├── exception/        # GlobalExceptionHandler & custom exceptions
│   │   │   ├── repository/       # Spring Data JPA repositories with custom JPQL queries
│   │   │   ├── security/         # JwtService, JwtFilter, CustomUserDetailsService, SecurityConfig
│   │   │   ├── service/          # Core business services & OpenPDF receipt engine
│   │   │   └── LibraryManagementApplication.java
│   │   └── resources
│   │       ├── application.yml   # Spring Boot configurations
│   │       └── static/           # Responsive Web UI
│   │           ├── css/          # main.css stylesheet
│   │           ├── js/           # api.js & auth.js
│   │           ├── index.html    # Public Landing Page & Catalog
│   │           ├── login.html    # Authentication Portal & Password Reset
│   │           ├── register.html # Student Registration
│   │           ├── admin-dashboard.html     # Administrator Portal
│   │           ├── librarian-dashboard.html # Circulation Desk Portal
│   │           └── student-dashboard.html   # Student Portal
│   └── test/java/com/library/lms/service
│       ├── BookServiceTest.java
│       ├── IssueReturnServiceTest.java
│       └── PaymentServiceTest.java
└── target/
    └── library-management-system-1.0.0.jar  # Production fat JAR
```
