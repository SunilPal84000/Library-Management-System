package com.library.service;

import com.library.dto.BookDtos;
import com.library.entity.Book;
import com.library.entity.Category;
import com.library.exception.BadRequestException;
import com.library.exception.ResourceNotFoundException;
import com.library.repository.BookIssueRepository;
import com.library.repository.BookRepository;
import com.library.repository.CategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class BookService {

    private final BookRepository bookRepository;
    private final CategoryRepository categoryRepository;
    private final BookIssueRepository bookIssueRepository;

    public BookService(BookRepository bookRepository, CategoryRepository categoryRepository,
                       BookIssueRepository bookIssueRepository) {
        this.bookRepository = bookRepository;
        this.categoryRepository = categoryRepository;
        this.bookIssueRepository = bookIssueRepository;
    }

    // ─── Categories ──────────────────────────────────────────────────

    public List<BookDtos.CategoryResponse> getAllCategories() {
        return categoryRepository.findAll().stream().map(this::toCategoryResponse).toList();
    }

    public BookDtos.CategoryResponse getCategoryById(Long id) {
        return categoryRepository.findById(id)
                .map(this::toCategoryResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + id));
    }

    @Transactional
    public BookDtos.CategoryResponse createCategory(BookDtos.CategoryRequest req) {
        if (categoryRepository.existsByNameIgnoreCase(req.name().trim())) {
            throw new BadRequestException("Category '" + req.name() + "' already exists.");
        }
        Category category = new Category();
        category.setName(req.name().trim());
        category.setDescription(req.description());
        return toCategoryResponse(categoryRepository.save(category));
    }

    @Transactional
    public BookDtos.CategoryResponse updateCategory(Long id, BookDtos.CategoryRequest req) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + id));

        categoryRepository.findByNameIgnoreCase(req.name().trim())
                .filter(c -> !c.getId().equals(id))
                .ifPresent(c -> { throw new BadRequestException("Category name '" + req.name() + "' is already in use."); });

        category.setName(req.name().trim());
        category.setDescription(req.description());
        return toCategoryResponse(categoryRepository.save(category));
    }

    @Transactional
    public void deleteCategory(Long id) {
        if (!categoryRepository.existsById(id)) {
            throw new ResourceNotFoundException("Category not found with id: " + id);
        }
        if (bookRepository.existsByCategoryId(id)) {
            throw new BadRequestException("Cannot delete category containing books. Please reassign or delete books first.");
        }
        categoryRepository.deleteById(id);
    }

    // ─── Books ───────────────────────────────────────────────────────

    public List<BookDtos.BookResponse> searchBooks(String query, Long categoryId, boolean availableOnly) {
        return bookRepository.searchBooks(query, categoryId, availableOnly)
                .stream().map(this::toBookResponse).toList();
    }

    public BookDtos.BookResponse getBookById(Long id) {
        return bookRepository.findById(id)
                .map(this::toBookResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found with id: " + id));
    }

    @Transactional
    public BookDtos.BookResponse createBook(BookDtos.BookRequest req) {
        if (bookRepository.existsByIsbn(req.isbn().trim())) {
            throw new BadRequestException("A book with ISBN '" + req.isbn() + "' already exists.");
        }
        Category category = categoryRepository.findById(req.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + req.categoryId()));

        Book book = new Book();
        book.setIsbn(req.isbn().trim());
        book.setTitle(req.title().trim());
        book.setAuthor(req.author().trim());
        book.setPublisher(req.publisher());
        book.setPublicationYear(req.publicationYear());
        book.setCategory(category);
        book.setQuantity(req.quantity());
        book.setAvailableQuantity(req.quantity());
        book.setShelfLocation(req.shelfLocation());
        book.setCoverImageUrl(req.coverImageUrl());
        book.setDescription(req.description());

        return toBookResponse(bookRepository.save(book));
    }

    @Transactional
    public BookDtos.BookResponse updateBook(Long id, BookDtos.BookRequest req) {
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found with id: " + id));

        bookRepository.findByIsbn(req.isbn().trim())
                .filter(b -> !b.getId().equals(id))
                .ifPresent(b -> { throw new BadRequestException("ISBN '" + req.isbn() + "' is already in use by another book."); });

        Category category = categoryRepository.findById(req.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + req.categoryId()));

        int issuedCopies = book.getQuantity() - book.getAvailableQuantity();
        int newAvailable = req.quantity() - issuedCopies;
        if (newAvailable < 0) {
            throw new BadRequestException("Cannot set total quantity to " + req.quantity() + " because " + issuedCopies + " copies are currently issued.");
        }

        book.setIsbn(req.isbn().trim());
        book.setTitle(req.title().trim());
        book.setAuthor(req.author().trim());
        book.setPublisher(req.publisher());
        book.setPublicationYear(req.publicationYear());
        book.setCategory(category);
        book.setQuantity(req.quantity());
        book.setAvailableQuantity(newAvailable);
        book.setShelfLocation(req.shelfLocation());
        book.setCoverImageUrl(req.coverImageUrl());
        book.setDescription(req.description());

        return toBookResponse(bookRepository.save(book));
    }

    @Transactional
    public void deleteBook(Long id) {
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found with id: " + id));

        int issuedCopies = book.getQuantity() - book.getAvailableQuantity();
        if (issuedCopies > 0) {
            throw new BadRequestException("Cannot delete book because " + issuedCopies + " copies are currently issued.");
        }
        if (bookIssueRepository.existsByBookId(id)) {
            throw new BadRequestException("Cannot delete book because it has historical circulation records.");
        }
        bookRepository.delete(book);
    }

    // ─── Mappers ─────────────────────────────────────────────────────

    public BookDtos.CategoryResponse toCategoryResponse(Category c) {
        return new BookDtos.CategoryResponse(c.getId(), c.getName(), c.getDescription(), c.getCreatedAt());
    }

    public BookDtos.BookResponse toBookResponse(Book b) {
        return new BookDtos.BookResponse(
                b.getId(), b.getIsbn(), b.getTitle(), b.getAuthor(), b.getPublisher(),
                b.getPublicationYear(), b.getCategory().getId(), b.getCategory().getName(),
                b.getQuantity(), b.getAvailableQuantity(), b.getShelfLocation(),
                b.getCoverImageUrl(), b.getDescription(), b.getCreatedAt()
        );
    }
}
