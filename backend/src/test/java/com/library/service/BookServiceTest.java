package com.library.service;

import com.library.dto.BookDtos;
import com.library.entity.Book;
import com.library.entity.Category;
import com.library.exception.BadRequestException;
import com.library.exception.ResourceNotFoundException;
import com.library.repository.BookIssueRepository;
import com.library.repository.BookRepository;
import com.library.repository.CategoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookServiceTest {

    @Mock
    private BookRepository bookRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private BookIssueRepository bookIssueRepository;

    @InjectMocks
    private BookService bookService;

    private Category testCategory;
    private Book testBook;

    @BeforeEach
    void setUp() {
        testCategory = new Category();
        testCategory.setId(1L);
        testCategory.setName("Computer Science");

        testBook = new Book();
        testBook.setId(10L);
        testBook.setIsbn("978-0134685991");
        testBook.setTitle("Effective Java");
        testBook.setAuthor("Joshua Bloch");
        testBook.setQuantity(5);
        testBook.setAvailableQuantity(5);
        testBook.setCategory(testCategory);
    }

    @Test
    @DisplayName("Should create book successfully when ISBN is unique")
    void testCreateBook_Success() {
        BookDtos.BookRequest request = new BookDtos.BookRequest(
                "978-0134685991", "Effective Java", "Joshua Bloch", "Addison-Wesley",
                2018, 1L, 5, "Shelf A-1", null, "Best practices"
        );

        when(bookRepository.existsByIsbn("978-0134685991")).thenReturn(false);
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(testCategory));
        when(bookRepository.save(any(Book.class))).thenReturn(testBook);

        BookDtos.BookResponse response = bookService.createBook(request);

        assertNotNull(response);
        assertEquals("Effective Java", response.title());
        assertEquals("978-0134685991", response.isbn());
        verify(bookRepository, times(1)).save(any(Book.class));
    }

    @Test
    @DisplayName("Should throw BadRequestException when ISBN already exists")
    void testCreateBook_DuplicateIsbn_ThrowsException() {
        BookDtos.BookRequest request = new BookDtos.BookRequest(
                "978-0134685991", "Effective Java", "Joshua Bloch", "Addison-Wesley",
                2018, 1L, 5, "Shelf A-1", null, "Best practices"
        );

        when(bookRepository.existsByIsbn("978-0134685991")).thenReturn(true);

        assertThrows(BadRequestException.class, () -> bookService.createBook(request));
        verify(bookRepository, never()).save(any(Book.class));
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when book does not exist")
    void testGetBookById_NotFound() {
        when(bookRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> bookService.getBookById(999L));
    }

    @Test
    @DisplayName("Should prevent deleting book when historical circulation records exist")
    void testDeleteBook_WithIssueHistory_ThrowsException() {
        when(bookRepository.findById(10L)).thenReturn(Optional.of(testBook));
        when(bookIssueRepository.existsByBookId(10L)).thenReturn(true);

        assertThrows(BadRequestException.class, () -> bookService.deleteBook(10L));
        verify(bookRepository, never()).delete(any(Book.class));
    }
}
