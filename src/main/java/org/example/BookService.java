package org.example;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class BookService {

    private final BookRepository bookRepository;
    private final LibraryUserRepository userRepository;

    @Transactional
    public BookResponse registerBook(CreateBookRequest request) {
        if (request == null) {
            throw new ValidationException("Book registration request must not be null");
        }

        String isbn = requireNotBlank(request.getIsbn(), "ISBN");
        String name = requireNotBlank(request.getName(), "Book name");
        String author = requireNotBlank(request.getAuthor(), "Author");

        if (request.getNumberOfPages() == null || request.getNumberOfPages() <= 0) {
            throw new ValidationException("Number of pages must be greater than 0");
        }

        if (bookRepository.existsById(isbn)) {
            throw new DuplicateResourceException("Book already exists with ISBN: " + isbn);
        }

        Book book = Book.builder()
                .isbn(isbn)
                .name(name)
                .author(author)
                .status(BookStatus.AVAILABLE)
                .borrowedBy(null)
                .description(request.getDescription() != null && !request.getDescription().isBlank()
                        ? request.getDescription().trim()
                        : null)
                .publishDate(request.getPublishDate())
                .numberOfPages(request.getNumberOfPages())
                .build();

        Book saved = bookRepository.save(book);
        log.info("Registered book isbn='{}'", saved.getIsbn());
        return BookResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public BookResponse getBookByIsbn(String isbn) {
        String trimmedIsbn = requireNotBlank(isbn, "ISBN");
        Book book = bookRepository.findById(trimmedIsbn)
                .orElseThrow(() -> new BookNotFoundException("Book not found with ISBN: " + trimmedIsbn));
        return BookResponse.from(book);
    }

    @Transactional(readOnly = true)
    public List<BookResponse> searchBooks(String query) {
        List<Book> books = (query == null || query.isBlank())
                ? bookRepository.findAllByOrderByNameAsc()
                : bookRepository.searchByNameOrAuthor(query.trim());
        return books.stream().map(BookResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<BookResponse> getBooksByStatus(BookStatus status) {
        return bookRepository.findByStatusOrderByNameAsc(status).stream()
                .map(BookResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BookResponse> getBooksByBorrower(String username) {
        String trimmed = requireNotBlank(username, "Username");
        return bookRepository.findByBorrowedByOrderByNameAsc(trimmed).stream()
                .map(BookResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public long countBooks() {
        return bookRepository.count();
    }

    @Transactional(readOnly = true)
    public long countByStatus(BookStatus status) {
        return bookRepository.countByStatus(status);
    }

    @Transactional
    public BookResponse reserveBook(String isbn, String username) {
        String trimmedIsbn = requireNotBlank(isbn, "ISBN");
        String trimmedUsername = requireNotBlank(username, "Username");

        if (!userRepository.existsByUsername(trimmedUsername)) {
            throw new UserNotFoundException("User not found: " + trimmedUsername);
        }

        int updatedRows = bookRepository.reserveIfAvailable(trimmedIsbn, trimmedUsername);
        if (updatedRows == 0) {
            if (!bookRepository.existsById(trimmedIsbn)) {
                throw new BookNotFoundException("Book not found with ISBN: " + trimmedIsbn);
            }
            throw new BookNotAvailableException("Book with ISBN " + trimmedIsbn + " is already borrowed");
        }

        Book updatedBook = bookRepository.findById(trimmedIsbn)
                .orElseThrow(() -> new BookNotFoundException("Book not found with ISBN: " + trimmedIsbn));
        log.info("Reserved book isbn='{}' for username='{}'", trimmedIsbn, trimmedUsername);
        return BookResponse.from(updatedBook);
    }

    @Transactional
    public BookResponse returnBook(String isbn) {
        String trimmedIsbn = requireNotBlank(isbn, "ISBN");

        Book book = bookRepository.findById(trimmedIsbn)
                .orElseThrow(() -> new BookNotFoundException("Book not found with ISBN: " + trimmedIsbn));

        if (book.getStatus() != BookStatus.BORROWED || book.getBorrowedBy() == null) {
            throw new BookNotAvailableException("Book with ISBN " + trimmedIsbn + " is not currently borrowed");
        }

        String borrowerUsername = book.getBorrowedBy();
        int updatedRows = bookRepository.returnIfBorrowed(trimmedIsbn);
        if (updatedRows == 0) {
            throw new BookNotAvailableException("Book with ISBN " + trimmedIsbn + " is not currently borrowed");
        }

        int scoreRows = userRepository.incrementLibraryScore(borrowerUsername);
        if (scoreRows == 0) {
            log.warn("Borrower username='{}' not found while incrementing score for book isbn='{}'",
                    borrowerUsername, trimmedIsbn);
        }

        Book updatedBook = bookRepository.findById(trimmedIsbn)
                .orElseThrow(() -> new BookNotFoundException("Book not found with ISBN: " + trimmedIsbn));
        log.info("Returned book isbn='{}' from username='{}'", trimmedIsbn, borrowerUsername);
        return BookResponse.from(updatedBook);
    }

    private String requireNotBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(fieldName + " must not be blank");
        }
        return value.trim();
    }
}
