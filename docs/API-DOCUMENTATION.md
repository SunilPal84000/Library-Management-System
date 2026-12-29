# 📖 Advanced Library Management System - REST API Documentation

**Base URL:** `http://localhost:8080`  
**Swagger Interactive UI:** `http://localhost:8080/swagger-ui.html`  
**OpenAPI 3 JSON Schema:** `http://localhost:8080/v3/api-docs`  

All protected endpoints accept either an **`HttpOnly` JWT cookie (`LMS_ACCESS_TOKEN`) + `X-XSRF-TOKEN` header** (browser clients) or a Bearer JWT token:
```http
Authorization: Bearer <jwt_token>
```

---

## 🔐 1. Authentication (`/api/auth`)
- `GET /api/auth/csrf` — Issue `XSRF-TOKEN` cookie & CSRF token for cookie-authenticated sessions (`200 OK`)
- `POST /api/auth/login` — Authenticate with email/password & set `HttpOnly` JWT cookie (`200 OK` / `401 Unauthorized`)
- `POST /api/auth/register` — Student self-registration (`201 Created` / `400 Bad Request`)
- `GET /api/auth/me` — Get current authenticated user info & roles (`200 OK` / `401 Unauthorized`)
- `POST /api/auth/logout` — Clear `HttpOnly` JWT cookie & log sign-out activity (`200 OK`)
- `POST /api/auth/forgot-password` — Generate SHA-256-hashed password reset token (`200 OK`)
- `POST /api/auth/reset-password` — Reset password using reset token (`200 OK` / `400 Bad Request`)
- `GET /api/auth/otp-channels` — Check Gmail SMTP and SMS gateway configuration status (`200 OK`)
- `GET /api/auth/recovery-profile` & `PUT /api/auth/recovery-profile` — View/update recovery Gmail & Mobile Number for any authenticated user (Admin, Librarian, Student)
- `POST /api/auth/forgot-password-otp` — Generate 6-digit OTP & send to Gmail/Email or Mobile Number (`200 OK`)
- `POST /api/auth/reset-password-otp` — Verify 6-digit OTP (max 5 attempts) & set new BCrypt password (`200 OK` / `400 Bad Request`)

---

## 👥 2. Users & Roles (`/api/admin` & `/api/student/profile`)
- `GET /api/admin/profile/recovery` & `PUT /api/admin/profile/recovery` — View/update Admin recovery Gmail & Mobile Number (`ROLE_ADMIN`)
- `GET /api/admin/users` — List all users and assigned roles (`ROLE_ADMIN`)
- `GET /api/admin/roles` — List system security roles (`ROLE_ADMIN`)
- `PUT /api/admin/users/{userId}/roles` — Update user roles (`ROLE_ADMIN`)
- `PATCH /api/admin/users/{userId}/status?active=true|false` — Enable/disable user (`ROLE_ADMIN`)
- `GET /api/admin/librarians` — List all librarians (`ROLE_ADMIN`)
- `POST /api/admin/librarians` — Create librarian staff account (`ROLE_ADMIN`, `201 Created`)

---

## 📚 3. Books & Categories
- `GET /api/public/books?q=&categoryId=&availableOnly=false` — Search public catalog (`200 OK`)
- `GET /api/public/books/{id}` — Book detail (`200 OK` / `404 Not Found`)
- `GET /api/public/categories` — List all categories (`200 OK`)
- `POST /api/librarian/books` — Add book (`201 Created`)
- `PUT /api/librarian/books/{id}` — Update book (`200 OK`)
- `DELETE /api/librarian/books/{id}` — Delete book if no copies issued (`204 No Content`)
- `POST /api/librarian/categories` — Create category (`201 Created`)
- `PUT /api/librarian/categories/{id}` — Update category (`200 OK`)
- `DELETE /api/librarian/categories/{id}` — Delete empty category (`204 No Content`)

---

## 🎓 4. Students
- `GET /api/librarian/students?q=` — Search/list students (`ROLE_ADMIN`, `ROLE_LIBRARIAN`)
- `GET /api/librarian/students/{id}` — Student details (`200 OK` / `404 Not Found`)
- `POST /api/librarian/students` — Staff enrollment (`201 Created`)
- `PUT /api/librarian/students/{id}` — Update membership & profile (`200 OK`)
- `DELETE /api/librarian/students/{id}` — Deactivate student if zero active loans (`204 No Content`)
- `GET /api/student/profile` — Own profile (`ROLE_STUDENT`)
- `PUT /api/student/profile` — Update own profile (`ROLE_STUDENT`)

---

## 🔄 5. Book Issue & Return
- `GET /api/librarian/issues?status=` — List circulation records (`200 OK`)
- `POST /api/librarian/issues` — Issue book to student transactionally (`201 Created`)
- `POST /api/librarian/issues/{id}/approve` — Approve borrow request (`200 OK`)
- `POST /api/librarian/issues/{id}/reject` — Reject borrow request (`200 OK`)
- `POST /api/librarian/returns` — Process return, restore stock & assess fines (`200 OK`)
- `GET /api/librarian/returns` — List historical returns (`200 OK`)
- `POST /api/student/requests` — Submit borrow request (`ROLE_STUDENT`, `201 Created`)
- `POST /api/student/issues/{id}/reissue` — Reissue active non-overdue loan, record `reissueDate`, extend `dueDate` (`ROLE_STUDENT`, `200 OK`)
- `GET /api/student/my-books` — Student active/past books (`ROLE_STUDENT`)

---

## ⚖️ 6. Fine Calculation & Settlement
- `GET /api/librarian/fines` — List all assessed fines (`200 OK`)
- `GET /api/librarian/fines/calculate/{issueId}` — Real-time overdue fine preview (`200 OK`)
- `PATCH /api/librarian/fines/{id}/waive` — Waive pending fine (`200 OK`)
- `GET /api/student/my-fines` — Student pending & cleared fines (`ROLE_STUDENT`)

---

## 💳 7. Fees, Payments & Gateway
- `GET /api/payments/gateway-status` — Check whether real online gateway credentials are configured (`200 OK`)
- `GET /api/payments/upi-qr-config` — Get Admin-configured Library UPI ID & payee name for Student QR payments (`200 OK`)
- `POST /api/student/upi-payments` — Submit a Student UPI QR payment UTR strictly as `PENDING` for Admin/Librarian verification (`ROLE_STUDENT`, `201 Created`)
- `POST /api/payments/gateway/order` — Initiate a `PENDING` online gateway order when real credentials are configured (`201 Created` / `400 Bad Request`)
- `POST /api/payments/gateway/verify` — Verify gateway HMAC-SHA256 signature before marking `SUCCESS` & issuing receipt (`200 OK` / `400 Bad Request`)
- `POST /api/librarian/payments` — Record counter `CASH`/`UPI` payment (`SUCCESS` when verified with reference, or `PENDING` when `confirmed=false`) (`201 Created`)
- `POST /api/librarian/payments/{id}/confirm` — Confirm a `PENDING` counter payment and issue receipt (`200 OK` / `400 Bad Request`)
- `POST /api/librarian/payments/{id}/fail` — Mark a `PENDING` payment `FAILED` without generating a receipt (`200 OK`)
- `GET /api/librarian/payments` — List all payments (`200 OK`)
- `GET /api/student/my-payments` — Student payment history (`ROLE_STUDENT`)

---

## 🧾 8. Receipts
- `GET /api/librarian/receipts` — List all receipts (`ROLE_ADMIN`, `ROLE_LIBRARIAN`)
- `GET /api/student/my-receipts` — Student receipts (`ROLE_STUDENT`)
- `GET /api/receipts/verify/{receiptNumber}` — Verify paid status & receipt authenticity (`200 OK` / `404 Not Found`)
- `GET /api/receipts/{id}/pdf` — Download official OpenPDF receipt (`application/pdf`)

---

## 🕒 8B. Student Library Attendance
- `POST /api/student/attendance/check-in` — Record entry arrival (`checkInTime`) (`ROLE_STUDENT`, `201 Created`)
- `POST /api/student/attendance/check-out` — Record exit departure (`checkOutTime`) (`ROLE_STUDENT`, `200 OK`)
- `GET /api/student/attendance?from=YYYY-MM-DD&to=YYYY-MM-DD` — Student attendance history filtered by starting & ending date (`ROLE_STUDENT`, `200 OK`)
- `GET /api/librarian/attendance?from=YYYY-MM-DD&to=YYYY-MM-DD` — Staff view of student attendance records (`ROLE_ADMIN`, `ROLE_LIBRARIAN`)

---

## 📅 8C. Daily & Monthly Student Study & Attendance Reports
- `GET /api/student/reports/daily?date=YYYY-MM-DD` — Logged-in student's Daily Attendance & Study Report (`ROLE_STUDENT`, `200 OK`)
- `GET /api/student/reports/monthly?year=2026&month=12` — Logged-in student's Monthly Attendance Report & Study Summary (`ROLE_STUDENT`, `200 OK`)
- `POST /api/student/study-logs` — Student logs subject study hours, homework completion, and self-test scores (`ROLE_STUDENT`, `201 Created`)
- `DELETE /api/student/study-logs/{id}` — Delete own study log entry (`ROLE_STUDENT`, `204 No Content`)
- `GET /api/admin/students/{studentId}/reports/daily?date=YYYY-MM-DD` — Admin view of a student's Daily Report (`ROLE_ADMIN`, `200 OK`)
- `GET /api/admin/students/{studentId}/reports/monthly?year=2026&month=12` — Admin view of a student's Monthly Report (`ROLE_ADMIN`, `200 OK`)
- `POST /api/admin/students/{studentId}/study-logs` — Admin records study hours, homework, test marks & performance (`ROLE_ADMIN`, `201 Created`)
- `POST /api/admin/students/{studentId}/attendance` — Admin marks Present attendance for a date (`ROLE_ADMIN`, `201 Created`)
- `DELETE /api/admin/study-logs/{id}` — Admin deletes a study log entry (`ROLE_ADMIN`, `204 No Content`)

---

## 📊 9. Reports & Exports (`/api/reports`)
*(Requires `ROLE_ADMIN` or `ROLE_LIBRARIAN`)*
- `GET /api/reports/daily-collection?date=YYYY-MM-DD` — Daily fee & fine collection report
- `GET /api/reports/monthly-collection?year=2026&month=12` — Monthly revenue & daily breakdown
- `GET /api/reports/book-issues?from=&to=` — Book circulation issue report
- `GET /api/reports/book-returns?from=&to=` — Book returns & fines report
- `GET /api/reports/overdue` — Overdue loans & estimated dues report
- `GET /api/reports/students` — Student borrowing & financial activity report
- `GET /api/reports/export/{type}/csv` — Download CSV (`books`, `issues`, `returns`, `overdue`, `payments`, `students`)
- `GET /api/reports/export/{type}/pdf` — Download PDF (`daily-collection`, `overdue`, `issues`, `payments`)

---

## ⚙️ Dashboards, Audit, Settings & Health
- `GET /api/admin/dashboard` / `GET /api/librarian/dashboard` / `GET /api/student/dashboard`
- `GET /api/admin/activity-logs`
- `GET /api/admin/settings` / `PUT /api/admin/settings/{key}`
- `GET /actuator/health` / `GET /actuator/health/liveness` / `GET /actuator/health/readiness` — System & MySQL health probes (`200 OK`)
- `GET /actuator/info` — Application metadata (`ROLE_ADMIN`)
