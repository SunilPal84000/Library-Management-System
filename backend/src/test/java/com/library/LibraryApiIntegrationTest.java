package com.library;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
}
