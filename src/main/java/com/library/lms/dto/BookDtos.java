package com.library.lms.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public class BookDtos {

    public record CategoryRequest(
            @NotBlank(message = "Category name is required")
            @Size(max = 100, message = "Category name must not exceed 100 characters")
            String name,

            @Size(max = 255, message = "Description must not exceed 255 characters")
            String description
    ) {}

    public record CategoryResponse(
            Long id,
            String name,
            String description,
            LocalDateTime createdAt
    ) {}

    public record BookRequest(
            @NotBlank(message = "ISBN is required")
            @Size(max = 30, message = "ISBN must not exceed 30 characters")
            String isbn,

            @NotBlank(message = "Title is required")
            @Size(max = 200, message = "Title must not exceed 200 characters")
            String title,

            @NotBlank(message = "Author is required")
            @Size(max = 150, message = "Author must not exceed 150 characters")
            String author,

            @Size(max = 150, message = "Publisher must not exceed 150 characters")
            String publisher,

            Integer publicationYear,

            @NotNull(message = "Category ID is required")
            Long categoryId,

            @Min(value = 1, message = "Quantity must be at least 1")
            int quantity,

            @Size(max = 60, message = "Shelf location must not exceed 60 characters")
            String shelfLocation,

            @Size(max = 500, message = "Cover image URL must not exceed 500 characters")
            String coverImageUrl,

            @Size(max = 1000, message = "Description must not exceed 1000 characters")
            String description
    ) {}

    public record BookResponse(
            Long id,
            String isbn,
            String title,
            String author,
            String publisher,
            Integer publicationYear,
            Long categoryId,
            String categoryName,
            int quantity,
            int availableQuantity,
            String shelfLocation,
            String coverImageUrl,
            String description,
            LocalDateTime createdAt
    ) {}
}
