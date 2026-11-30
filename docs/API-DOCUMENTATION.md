# 📖 Advanced Library Management System - REST API Documentation

Base URL: `http://localhost:8080`  
Interactive Swagger UI: `http://localhost:8080/swagger-ui.html`  
OpenAPI JSON Schema: `http://localhost:8080/v3/api-docs`  

---

## 🔐 1. Authentication & Security

All protected endpoints require a Bearer JWT Token passed in the `Authorization` HTTP header:
```http
Authorization: Bearer <your_jwt_access_token>
```

### 1.1 User Login
- **Endpoint:** `POST /api/auth/login`
- **Access:** Public
- **Request Body:**
```json
{
  "email": "admin@library.edu",
  "password": "Admin@Library2026!"
}
```
- **Response (200 OK):**
```json
{
  "token": "eyJhbGciOiJIUzUxMiJ9...",
  "email": "admin@library.edu",
  "fullName": "Chief Administrator",
  "roles": ["ROLE_ADMIN"],
  "userId": 1,
  "profileId": null,
  "code": null
}
```

### 1.2 Student Registration
- **Endpoint:** `POST /api/auth/register-student`
- **Access:** Public
- **Request Body:**
```json
{
  "firstName": "Rahul",
  "lastName": "Sharma",
  "email": "rahul.sharma@student.edu",
  "password": "Student@2026!",
  "phone": "+91 9876543210",
  "department": "Computer Science",
  "semester": "5th Semester",
  "address": "Hostel Block B, Room 204"
}
```

### 1.3 Forgot Password
- **Endpoint:** `POST /api/auth/forgot-password`
- **Request Body:** `{"email": "student@library.edu"}`

---

## 📚 2. Book Management

### 2.1 Public Catalog Search
- **Endpoint:** `GET /api/public/books`
- **Query Parameters:** `q` (keyword query), `categoryId` (optional filter)
- **Access:** Public

### 2.2 Add New Book
- **Endpoint:** `POST /api/librarian/books`
- **Access:** `ROLE_ADMIN`, `ROLE_LIBRARIAN`
- **Request Body:**
```json
{
  "isbn": "978-0134685991",
  "title": "Effective Java",
  "author": "Joshua Bloch",
  "publisher": "Addison-Wesley",
  "publicationYear": 2018,
  "categoryId": 1,
  "quantity": 5,
  "shelfLocation": "CS-01-A",
  "coverImageUrl": null,
  "description": "Best practices for Java platform development."
}
```

### 2.3 Update Book
- **Endpoint:** `PUT /api/librarian/books/{id}`
- **Access:** `ROLE_ADMIN`, `ROLE_LIBRARIAN`

### 2.4 Delete Book
- **Endpoint:** `DELETE /api/librarian/books/{id}`
- **Access:** `ROLE_ADMIN`, `ROLE_LIBRARIAN`

---

## 🔄 3. Book Circulation (Issue & Return)

### 3.1 Issue Book to Student
- **Endpoint:** `POST /api/librarian/issues`
- **Access:** `ROLE_ADMIN`, `ROLE_LIBRARIAN`
- **Request Body:**
```json
{
  "bookId": 1,
  "studentId": 1,
  "dueDate": "2026-12-14",
  "remarks": "Standard 14-day borrowing"
}
```

### 3.2 Student Borrow Request
- **Endpoint:** `POST /api/student/requests`
- **Access:** `ROLE_STUDENT`
- **Request Body:**
```json
{
  "bookId": 1,
  "remarks": "Required for semester research project"
}
```

### 3.3 Return Book & Assess Fine
- **Endpoint:** `POST /api/librarian/returns`
- **Access:** `ROLE_ADMIN`, `ROLE_LIBRARIAN`
- **Request Body:**
```json
{
  "issueId": 10,
  "conditionStatus": "GOOD",
  "damageFine": 0.00,
  "remarks": "Returned in pristine condition"
}
```

---

## 💳 4. Fees, Payments & Receipts

### 4.1 Record Counter Payment (Cash / UPI)
- **Endpoint:** `POST /api/librarian/payments`
- **Access:** `ROLE_ADMIN`, `ROLE_LIBRARIAN`
- **Request Body:**
```json
{
  "studentId": 1,
  "fineId": 5,
  "paymentType": "FINE_PAYMENT",
  "paymentMethod": "UPI",
  "amount": 50.00,
  "transactionReference": "UPI-IND-8839210",
  "remarks": "Settled overdue fine"
}
```

### 4.2 Download Official PDF Receipt
- **Endpoint:** `GET /api/receipts/{id}/pdf`
- **Access:** Authenticated (Student, Librarian, Admin)
- **Response:** Binary `application/pdf` with Content-Disposition attachment.

---

## 📊 5. Dashboards & System Metrics

- `GET /api/admin/dashboard` - Global metrics, revenue by type, inventory breakdowns.
- `GET /api/librarian/dashboard` - Daily circulation desk statistics & today's collection.
- `GET /api/student/dashboard` - Active loans, due countdowns, pending fines & receipts.
- `GET /api/admin/logs` - System audit activity logs.
