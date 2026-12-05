package org.example;

import java.time.LocalDate;

public record BookResponse(
        String isbn,
        String name,
        String author,
        BookStatus status,
        String borrowedBy,
        String description,
        LocalDate publishDate,
        Integer numberOfPages
) {
    public static BookResponse from(Book book) {
        return new BookResponse(
                book.getIsbn(),
                book.getName(),
                book.getAuthor(),
                book.getStatus(),
                book.getBorrowedBy(),
                book.getDescription(),
                book.getPublishDate(),
                book.getNumberOfPages()
        );
    }
}
