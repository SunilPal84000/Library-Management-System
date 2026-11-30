package com.library.lms.controller;

import com.library.lms.dto.BookDtos;
import com.library.lms.service.BookService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Books & Categories", description = "Catalog management and search APIs")
public class BookController {

    private final BookService bookService;

    public BookController(BookService bookService) {
        this.bookService = bookService;
    }

    // ─── Public Catalog ──────────────────────────────────────────────

    @GetMapping("/public/books")
    @Operation(summary = "Search catalog by keyword, category, or availability")
    public ResponseEntity<List<BookDtos.BookResponse>> searchBooks(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(defaultValue = "false") boolean availableOnly) {
        return ResponseEntity.ok(bookService.searchBooks(q, categoryId, availableOnly));
    }

    @GetMapping("/public/books/{id}")
    @Operation(summary = "Retrieve specific book details")
    public ResponseEntity<BookDtos.BookResponse> getBookById(@PathVariable Long id) {
        return ResponseEntity.ok(bookService.getBookById(id));
    }

    @GetMapping("/public/categories")
    @Operation(summary = "Get list of all book categories")
    public ResponseEntity<List<BookDtos.CategoryResponse>> getAllCategories() {
        return ResponseEntity.ok(bookService.getAllCategories());
    }

    // ─── Staff Operations (Admin & Librarian) ────────────────────────

    @PostMapping("/librarian/books")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Create a new book entry")
    public ResponseEntity<BookDtos.BookResponse> createBook(@Valid @RequestBody BookDtos.BookRequest req) {
        return ResponseEntity.status(201).body(bookService.createBook(req));
    }

    @PutMapping("/librarian/books/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Update an existing book's details or quantity")
    public ResponseEntity<BookDtos.BookResponse> updateBook(@PathVariable Long id, @Valid @RequestBody BookDtos.BookRequest req) {
        return ResponseEntity.ok(bookService.updateBook(id, req));
    }

    @DeleteMapping("/librarian/books/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Delete a book if no copies are issued")
    public ResponseEntity<Void> deleteBook(@PathVariable Long id) {
        bookService.deleteBook(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/librarian/categories")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Create a new category")
    public ResponseEntity<BookDtos.CategoryResponse> createCategory(@Valid @RequestBody BookDtos.CategoryRequest req) {
        return ResponseEntity.status(201).body(bookService.createCategory(req));
    }

    @PutMapping("/librarian/categories/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Update category information")
    public ResponseEntity<BookDtos.CategoryResponse> updateCategory(@PathVariable Long id, @Valid @RequestBody BookDtos.CategoryRequest req) {
        return ResponseEntity.ok(bookService.updateCategory(id, req));
    }

    @DeleteMapping("/librarian/categories/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Delete category if no books belong to it")
    public ResponseEntity<Void> deleteCategory(@PathVariable Long id) {
        bookService.deleteCategory(id);
        return ResponseEntity.noContent().build();
    }
}
