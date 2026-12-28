package com.library;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.library.repository.BookIssueRepository;
import com.library.repository.FineRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class LibraryApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BookIssueRepository bookIssueRepository;

    @Autowired
    private FineRepository fineRepository;

    private String loginAndGetToken(String email, String password) throws Exception {
        String body = "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }

    @Test
    @Order(1)
    @DisplayName("1. Authentication & Security Status Codes (401, 403, 200, 201)")
    void testAuthAndRoleAuthorization() throws Exception {
        // Unauthenticated protected endpoint -> 401
        mockMvc.perform(get("/api/admin/dashboard"))
                .andExpect(status().isUnauthorized());

        // Student self-registration -> 201
        String regBody = """
                {
                  "firstName": "Priya",
                  "lastName": "Nair",
                  "email": "priya.nair@student.edu",
                  "password": "Password@123",
                  "phone": "+91 9000011111",
                  "department": "Data Science",
                  "semester": "3rd",
                  "address": "Campus Block C"
                }
                """;
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(regBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.roles", hasItem("ROLE_STUDENT")));

        String studentToken = loginAndGetToken("priya.nair@student.edu", "Password@123");

        // Student hitting Admin endpoint -> 403 Forbidden
        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        // Student hitting /api/auth/me -> 200 OK
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("priya.nair@student.edu"));

        // Invalid login credentials -> 401
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@library.edu\",\"password\":\"WrongPassword\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(2)
    @DisplayName("2. Users, Roles & Admin Endpoints")
    void testUsersAndRolesApis() throws Exception {
        String adminToken = loginAndGetToken("admin@library.edu", "Admin@Library2026!");

        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(3))));

        mockMvc.perform(get("/api/admin/roles")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalBookTitles").isNumber());
    }

    @Test
    @Order(3)
    @DisplayName("3. Books & Categories CRUD + Validation Errors (400, 404)")
    void testBooksAndCategoriesCrud() throws Exception {
        String libToken = loginAndGetToken("librarian@library.edu", "Librarian@2026!");

        // Public catalog
        mockMvc.perform(get("/api/public/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(3))));

        // Validation error -> 400
        mockMvc.perform(post("/api/librarian/books")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isbn\":\"\",\"title\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors").isMap());

        // Not found -> 404
        mockMvc.perform(get("/api/public/books/999999"))
                .andExpect(status().isNotFound());

        // Create Category -> 201
        MvcResult catRes = mockMvc.perform(post("/api/librarian/categories")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Cloud Architecture\",\"description\":\"Distributed systems and cloud\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long catId = objectMapper.readTree(catRes.getResponse().getContentAsString()).get("id").asLong();

        // Create Book -> 201
        String bookPayload = """
                {
                  "isbn": "978-1492040347",
                  "title": "Designing Data-Intensive Applications",
                  "author": "Martin Kleppmann",
                  "publisher": "O'Reilly Media",
                  "publicationYear": 2017,
                  "categoryId": %d,
                  "quantity": 3,
                  "shelfLocation": "CL-01",
                  "description": "Big ideas behind reliable, scalable, maintainable systems."
                }
                """.formatted(catId);

        MvcResult bookRes = mockMvc.perform(post("/api/librarian/books")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.availableQuantity").value(3))
                .andReturn();
        long bookId = objectMapper.readTree(bookRes.getResponse().getContentAsString()).get("id").asLong();

        // Delete created Book -> 204
        mockMvc.perform(delete("/api/librarian/books/" + bookId)
                        .header("Authorization", "Bearer " + libToken))
                .andExpect(status().isNoContent());

        // Delete created Category -> 204
        mockMvc.perform(delete("/api/librarian/categories/" + catId)
                        .header("Authorization", "Bearer " + libToken))
                .andExpect(status().isNoContent());
    }

    @Test
    @Order(4)
    @DisplayName("4. Issue, Return, Fine Calculation, Payments, PDF Receipts & Reports Flow")
    void testEndToEndCirculationPaymentReceiptAndReports() throws Exception {
        String libToken = loginAndGetToken("librarian@library.edu", "Librarian@2026!");
        String stuToken = loginAndGetToken("student@library.edu", "Student@2026!");

        // Fetch student profile & first book
        MvcResult profRes = mockMvc.perform(get("/api/student/profile")
                        .header("Authorization", "Bearer " + stuToken))
                .andExpect(status().isOk())
                .andReturn();
        long studentId = objectMapper.readTree(profRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult booksRes = mockMvc.perform(get("/api/public/books")).andExpect(status().isOk()).andReturn();
        long bookId = objectMapper.readTree(booksRes.getResponse().getContentAsString()).get(0).get("id").asLong();

        // Issue book -> 201
        String issueBody = "{\"bookId\":" + bookId + ",\"studentId\":" + studentId + ",\"remarks\":\"E2E issue test\"}";
        MvcResult issueRes = mockMvc.perform(post("/api/librarian/issues")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(issueBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ISSUED"))
                .andReturn();
        long issueId = objectMapper.readTree(issueRes.getResponse().getContentAsString()).get("id").asLong();

        // Fine calculation endpoint -> 200
        mockMvc.perform(get("/api/librarian/fines/calculate/" + issueId)
                        .header("Authorization", "Bearer " + libToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.issueId").value(issueId));

        // Return book with minor damage fine -> 200
        String returnBody = "{\"issueId\":" + issueId + ",\"conditionStatus\":\"DAMAGED\",\"damageFine\":50.00,\"remarks\":\"Cover tear\"}";
        mockMvc.perform(post("/api/librarian/returns")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(returnBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fineAmount").value(50.0));

        // Find the created pending fine
        MvcResult finesRes = mockMvc.perform(get("/api/student/my-fines")
                        .header("Authorization", "Bearer " + stuToken))
                .andExpect(status().isOk())
                .andReturn();
        long fineId = objectMapper.readTree(finesRes.getResponse().getContentAsString()).get(0).get("id").asLong();

        // Record Payment -> 201 & generates Receipt
        String payBody = """
                {
                  "studentId": %d,
                  "paymentType": "FINE_PAYMENT",
                  "paymentMethod": "UPI",
                  "amount": 50.00,
                  "transactionReference": "UPI-TEST-998877",
                  "remarks": "Settled damage fine",
                  "fineId": %d
                }
                """.formatted(studentId, fineId);

        MvcResult payRes = mockMvc.perform(post("/api/librarian/payments")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.receiptId").isNumber())
                .andExpect(jsonPath("$.receiptNumber").isNotEmpty())
                .andReturn();

        JsonNode payJson = objectMapper.readTree(payRes.getResponse().getContentAsString());
        long receiptId = payJson.get("receiptId").asLong();
        String receiptNumber = payJson.get("receiptNumber").asText();

        // Duplicate transaction reference must return 400
        mockMvc.perform(post("/api/librarian/payments")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payBody))
                .andExpect(status().isBadRequest());

        // Verify Receipt -> 200
        mockMvc.perform(get("/api/receipts/verify/" + receiptNumber)
                        .header("Authorization", "Bearer " + stuToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.receiptNumber").value(receiptNumber));

        // Download Receipt PDF -> 200 application/pdf
        mockMvc.perform(get("/api/receipts/" + receiptId + "/pdf")
                        .header("Authorization", "Bearer " + stuToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));

        // Reports APIs -> 200
        mockMvc.perform(get("/api/reports/daily-collection")
                        .header("Authorization", "Bearer " + libToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionCount").value(greaterThanOrEqualTo(1)));

        mockMvc.perform(get("/api/reports/monthly-collection")
                        .header("Authorization", "Bearer " + libToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/reports/students")
                        .header("Authorization", "Bearer " + libToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/reports/export/payments/csv")
                        .header("Authorization", "Bearer " + libToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/reports/export/daily-collection/pdf")
                        .header("Authorization", "Bearer " + libToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));
    }

    @Test
    @Order(5)
    @DisplayName("5. Edge Cases: Unavailable Stock, Duplicate Returns, Pending/Failed/Gateway Payments & Cross-Student Access")
    void testNegativeAndPaymentLifecycleIntegration() throws Exception {
        String libToken = loginAndGetToken("librarian@library.edu", "Librarian@2026!");
        String stu1Token = loginAndGetToken("student@library.edu", "Student@2026!");
        String stu2Token = loginAndGetToken("priya.nair@student.edu", "Password@123");

        // Duplicate student email registration -> 400
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Dup\",\"lastName\":\"User\",\"email\":\"priya.nair@student.edu\",\"password\":\"Password@123\"}"))
                .andExpect(status().isBadRequest());

        // Create category & single-copy book -> issue copy -> second issue must fail (400)
        MvcResult catRes = mockMvc.perform(post("/api/librarian/categories")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Negative Test Cat\",\"description\":\"Edge cases\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long catId = objectMapper.readTree(catRes.getResponse().getContentAsString()).get("id").asLong();

        String singleBookBody = """
                {
                  "isbn": "978-0000000555",
                  "title": "Single Copy Edge Test",
                  "author": "Edge Author",
                  "categoryId": %d,
                  "quantity": 1
                }
                """.formatted(catId);
        MvcResult bookRes = mockMvc.perform(post("/api/librarian/books")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(singleBookBody))
                .andExpect(status().isCreated())
                .andReturn();
        long bookId = objectMapper.readTree(bookRes.getResponse().getContentAsString()).get("id").asLong();

        long stu1Id = objectMapper.readTree(mockMvc.perform(get("/api/student/profile")
                        .header("Authorization", "Bearer " + stu1Token))
                .andReturn().getResponse().getContentAsString()).get("id").asLong();
        long stu2Id = objectMapper.readTree(mockMvc.perform(get("/api/student/profile")
                        .header("Authorization", "Bearer " + stu2Token))
                .andReturn().getResponse().getContentAsString()).get("id").asLong();

        MvcResult issueRes = mockMvc.perform(post("/api/librarian/issues")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":" + bookId + ",\"studentId\":" + stu1Id + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        long issueId = objectMapper.readTree(issueRes.getResponse().getContentAsString()).get("id").asLong();

        // Unavailable book issue -> 400
        mockMvc.perform(post("/api/librarian/issues")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":" + bookId + ",\"studentId\":" + stu2Id + "}"))
                .andExpect(status().isBadRequest());

        // Return book -> 200, then duplicate return -> 400, deleting book with history -> 400
        mockMvc.perform(post("/api/librarian/returns")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"issueId\":" + issueId + ",\"conditionStatus\":\"GOOD\",\"damageFine\":0}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/librarian/returns")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"issueId\":" + issueId + ",\"conditionStatus\":\"GOOD\",\"damageFine\":0}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(delete("/api/librarian/books/" + bookId)
                        .header("Authorization", "Bearer " + libToken))
                .andExpect(status().isBadRequest());

        // Online gateway order without credentials -> 400
        mockMvc.perform(post("/api/payments/gateway/order")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":" + stu1Id + ",\"paymentType\":\"MEMBERSHIP_FEE\",\"amount\":500.00}"))
                .andExpect(status().isBadRequest());

        // Pending payment -> Confirm with UTR -> Verify cross-student PDF receipt access is 403
        MvcResult pendRes = mockMvc.perform(post("/api/librarian/payments")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":" + stu1Id + ",\"paymentType\":\"MEMBERSHIP_FEE\",\"paymentMethod\":\"UPI\",\"amount\":250.00,\"confirmed\":false}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.receiptId").doesNotExist())
                .andReturn();
        long pendingPayId = objectMapper.readTree(pendRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult confRes = mockMvc.perform(post("/api/librarian/payments/" + pendingPayId + "/confirm")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"transactionReference\":\"UTR-INT-5566\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.receiptNumber").isNotEmpty())
                .andReturn();
        long stu1ReceiptId = objectMapper.readTree(confRes.getResponse().getContentAsString()).get("receiptId").asLong();

        // Student 2 trying to download Student 1's receipt PDF -> 403 Forbidden
        mockMvc.perform(get("/api/receipts/" + stu1ReceiptId + "/pdf")
                        .header("Authorization", "Bearer " + stu2Token))
                .andExpect(status().isForbidden());

        // Fail another pending payment -> FAILED, re-confirm rejected -> 400
        MvcResult pendFailRes = mockMvc.perform(post("/api/librarian/payments")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":" + stu2Id + ",\"paymentType\":\"OTHER\",\"paymentMethod\":\"CASH\",\"amount\":30.00,\"confirmed\":false}"))
                .andExpect(status().isCreated())
                .andReturn();
        long failPayId = objectMapper.readTree(pendFailRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/librarian/payments/" + failPayId + "/fail")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Counter canceled\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.receiptId").doesNotExist());

        mockMvc.perform(post("/api/librarian/payments/" + failPayId + "/confirm")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"transactionReference\":\"RETRY-FAIL\"}"))
                .andExpect(status().isBadRequest());

        // Student UPI QR flow: disabled when unconfigured -> Admin sets LIBRARY_UPI_ID -> Student submits PENDING -> Admin confirms -> Receipt generated
        mockMvc.perform(get("/api/payments/upi-qr-config")
                        .header("Authorization", "Bearer " + stu1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(false));

        String adminToken = loginAndGetToken("admin@library.edu", "Admin@Library2026!");
        mockMvc.perform(put("/api/admin/settings/LIBRARY_UPI_ID")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\":\"apexlibrary@okaxis\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/payments/upi-qr-config")
                        .header("Authorization", "Bearer " + stu1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(true))
                .andExpect(jsonPath("$.upiId").value("apexlibrary@okaxis"));

        MvcResult qrSubRes = mockMvc.perform(post("/api/student/upi-payments")
                        .header("Authorization", "Bearer " + stu1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentType\":\"MEMBERSHIP_FEE\",\"amount\":500.00,\"transactionReference\":\"UTRQR987654321\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.receiptId").doesNotExist())
                .andReturn();
        long qrPayId = objectMapper.readTree(qrSubRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/librarian/payments/" + qrPayId + "/confirm")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"transactionReference\":\"UTRQR987654321\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.receiptNumber").isNotEmpty());
    }

    @Test
    @Order(6)
    @DisplayName("6. Student Book Reissue & Library Attendance (Check-In, Check-Out & Date Range Filter)")
    void testStudentReissueAndAttendanceLifecycle() throws Exception {
        String libToken = loginAndGetToken("librarian@library.edu", "Librarian@2026!");
        String stuToken = loginAndGetToken("student@library.edu", "Student@2026!");
        String stu2Token = loginAndGetToken("priya.nair@student.edu", "Password@123");

        // Fetch student profile & first book
        MvcResult profRes = mockMvc.perform(get("/api/student/profile")
                        .header("Authorization", "Bearer " + stuToken))
                .andExpect(status().isOk())
                .andReturn();
        long studentId = objectMapper.readTree(profRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult booksRes = mockMvc.perform(get("/api/public/books")).andExpect(status().isOk()).andReturn();
        long bookId = objectMapper.readTree(booksRes.getResponse().getContentAsString()).get(0).get("id").asLong();

        // Issue book -> 201
        MvcResult issueRes = mockMvc.perform(post("/api/librarian/issues")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":" + bookId + ",\"studentId\":" + studentId + ",\"remarks\":\"Reissue E2E test\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reissueCount").value(0))
                .andReturn();
        long issueId = objectMapper.readTree(issueRes.getResponse().getContentAsString()).get("id").asLong();

        // Cross-student reissue must be rejected
        mockMvc.perform(post("/api/student/issues/" + issueId + "/reissue")
                        .header("Authorization", "Bearer " + stu2Token))
                .andExpect(status().isBadRequest());

        // Student reissues #1 and #2 -> 200; #3 -> 400 (max limit 2)
        mockMvc.perform(post("/api/student/issues/" + issueId + "/reissue")
                        .header("Authorization", "Bearer " + stuToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reissueCount").value(1))
                .andExpect(jsonPath("$.reissueDate").isNotEmpty());

        mockMvc.perform(post("/api/student/issues/" + issueId + "/reissue")
                        .header("Authorization", "Bearer " + stuToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reissueCount").value(2));

        mockMvc.perform(post("/api/student/issues/" + issueId + "/reissue")
                        .header("Authorization", "Bearer " + stuToken))
                .andExpect(status().isBadRequest());

        // Return book to keep stock clean
        mockMvc.perform(post("/api/librarian/returns")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"issueId\":" + issueId + ",\"conditionStatus\":\"GOOD\"}"))
                .andExpect(status().isOk());

        // Student Attendance: Check-In -> Duplicate blocked -> Check-Out -> Date range filter
        mockMvc.perform(post("/api/student/attendance/check-in")
                        .header("Authorization", "Bearer " + stuToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remarks\":\"Morning study\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PRESENT"))
                .andExpect(jsonPath("$.checkInTime").isNotEmpty());

        mockMvc.perform(post("/api/student/attendance/check-in")
                        .header("Authorization", "Bearer " + stuToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/student/attendance/check-out")
                        .header("Authorization", "Bearer " + stuToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remarks\":\"Done for the day\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.checkOutTime").isNotEmpty());

        String today = java.time.LocalDate.now().toString();
        mockMvc.perform(get("/api/student/attendance?from=" + today + "&to=" + today)
                        .header("Authorization", "Bearer " + stuToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))));

        mockMvc.perform(get("/api/student/attendance?from=2026-12-31&to=2026-01-01")
                        .header("Authorization", "Bearer " + stuToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/librarian/attendance?from=" + today + "&to=" + today)
                        .header("Authorization", "Bearer " + libToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))));
    }

    @Test
    @Order(7)
    @DisplayName("7. Daily & Monthly Student Study, Homework, Test Marks & Attendance Reports (Student & Admin)")
    void testStudentAndAdminDailyMonthlyReportsLifecycle() throws Exception {
        String adminToken = loginAndGetToken("admin@library.edu", "Admin@Library2026!");
        String stuToken = loginAndGetToken("student@library.edu", "Student@2026!");

        MvcResult profRes = mockMvc.perform(get("/api/student/profile")
                        .header("Authorization", "Bearer " + stuToken))
                .andExpect(status().isOk())
                .andReturn();
        long studentId = objectMapper.readTree(profRes.getResponse().getContentAsString()).get("id").asLong();

        // Student logs Java (2 hrs) & DBMS (2 hrs)
        MvcResult javaLog = mockMvc.perform(post("/api/student/study-logs")
                        .header("Authorization", "Bearer " + stuToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "studyDate": "2026-12-28",
                                  "subjectName": "Java",
                                  "studyHours": 2.00,
                                  "homeworkAssigned": 1,
                                  "homeworkCompleted": 1,
                                  "testName": "Java Unit Test",
                                  "testMarksObtained": 45,
                                  "testMaxMarks": 50,
                                  "performanceRating": "Good",
                                  "remarks": "Streams & Lambdas"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.subjectName").value("Java"))
                .andReturn();
        long javaLogId = objectMapper.readTree(javaLog.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/student/study-logs")
                        .header("Authorization", "Bearer " + stuToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "studyDate": "2026-12-28",
                                  "subjectName": "DBMS",
                                  "studyHours": 2.00,
                                  "homeworkAssigned": 1,
                                  "homeworkCompleted": 1,
                                  "performanceRating": "Good"
                                }
                                """))
                .andExpect(status().isCreated());

        // Admin adds HTML/CSS (2 hrs) & marks Present for 2026-12-28 (if not already present)
        mockMvc.perform(post("/api/admin/students/" + studentId + "/study-logs")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "studyDate": "2026-12-28",
                                  "subjectName": "HTML/CSS",
                                  "studyHours": 2.00,
                                  "homeworkAssigned": 0,
                                  "homeworkCompleted": 0,
                                  "performanceRating": "Good"
                                }
                                """))
                .andExpect(status().isCreated());

        // Student cannot access Admin student-report endpoint -> 403
        mockMvc.perform(get("/api/admin/students/" + studentId + "/reports/daily?date=2026-12-28")
                        .header("Authorization", "Bearer " + stuToken))
                .andExpect(status().isForbidden());

        // Both Student & Admin Daily Reports return 6.00 hrs, 3 subjects, 2/2 homework, Good performance
        mockMvc.perform(get("/api/student/reports/daily?date=2026-12-28")
                        .header("Authorization", "Bearer " + stuToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.formattedDate").value("28 December 2026"))
                .andExpect(jsonPath("$.totalStudyHours").value(6.0))
                .andExpect(jsonPath("$.subjectsStudied").value(3))
                .andExpect(jsonPath("$.homeworkCompleted").value(2))
                .andExpect(jsonPath("$.homeworkAssigned").value(2))
                .andExpect(jsonPath("$.dailyPerformance").value("Good"))
                .andExpect(jsonPath("$.subjectBreakdown", hasSize(3)));

        mockMvc.perform(get("/api/admin/students/" + studentId + "/reports/daily?date=2026-12-28")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalStudyHours").value(6.0))
                .andExpect(jsonPath("$.subjectsStudied").value(3));

        // Monthly Reports -> 200 OK with working days, attendance %, subject summaries & test results
        mockMvc.perform(get("/api/student/reports/monthly?year=2026&month=12")
                        .header("Authorization", "Bearer " + stuToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monthLabel").value("December 2026"))
                .andExpect(jsonPath("$.workingDays").value(27))
                .andExpect(jsonPath("$.totalStudyHours").value(6.0))
                .andExpect(jsonPath("$.totalHomeworkCompleted").value(2))
                .andExpect(jsonPath("$.testResults", hasSize(1)));

        mockMvc.perform(get("/api/admin/students/" + studentId + "/reports/monthly?year=2026&month=12")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workingDays").value(27));

        // Delete study log -> 204
        mockMvc.perform(delete("/api/student/study-logs/" + javaLogId)
                        .header("Authorization", "Bearer " + stuToken))
                .andExpect(status().isNoContent());
    }

    @Test
    @Order(8)
    @DisplayName("8. Automatic Overdue Fine Application & Student Dashboard / Fines Visibility")
    void testAutomaticOverdueFineAppliesAndShowsToStudent() throws Exception {
        String libToken = loginAndGetToken("librarian@library.edu", "Librarian@2026!");
        String stuToken = loginAndGetToken("student@library.edu", "Student@2026!");

        long studentId = objectMapper.readTree(
                mockMvc.perform(get("/api/student/profile").header("Authorization", "Bearer " + stuToken))
                        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()
        ).get("id").asLong();

        long bookId = objectMapper.readTree(
                mockMvc.perform(get("/api/public/books")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()
        ).get(0).get("id").asLong();

        // Issue book, then expire its due date by 3 days to simulate elapsed loan period
        MvcResult issueRes = mockMvc.perform(post("/api/librarian/issues")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":" + bookId + ",\"studentId\":" + studentId + ",\"remarks\":\"Overdue sync test\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long issueId = objectMapper.readTree(issueRes.getResponse().getContentAsString()).get("id").asLong();

        var issueEntity = bookIssueRepository.findById(issueId).orElseThrow();
        issueEntity.setDueDate(java.time.LocalDate.now().minusDays(3));
        bookIssueRepository.save(issueEntity);

        // Accessing student dashboard or fines auto-syncs overdue status and creates ₹30 pending fine
        mockMvc.perform(get("/api/student/dashboard")
                        .header("Authorization", "Bearer " + stuToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overdueBooksCount").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.pendingFines").value(greaterThanOrEqualTo(30.0)));

        mockMvc.perform(get("/api/student/my-fines")
                        .header("Authorization", "Bearer " + stuToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.bookIssueId==" + issueId + " && @.status=='PENDING')].amount", hasItem(30.0)));

        int fineCountBeforeReturn = fineRepository.findByStudentIdWithDetails(studentId).size();

        // Returning the book must NOT create a duplicate LATE_RETURN fine row
        mockMvc.perform(post("/api/librarian/returns")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"issueId\":" + issueId + ",\"conditionStatus\":\"GOOD\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fineAmount").value(30.0));

        int fineCountAfterReturn = fineRepository.findByStudentIdWithDetails(studentId).size();
        org.junit.jupiter.api.Assertions.assertEquals(fineCountBeforeReturn, fineCountAfterReturn);
    }
}
