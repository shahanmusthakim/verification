package org.example;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/books")
@RequiredArgsConstructor
public class BookRestController {

    private final BookService bookService;

    @PostMapping
    public ResponseEntity<BookResponse> registerBook(@Valid @RequestBody CreateBookRequest request) {
        BookResponse created = bookService.registerBook(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{isbn}")
    public ResponseEntity<BookResponse> getBookByIsbn(@PathVariable String isbn) {
        return ResponseEntity.ok(bookService.getBookByIsbn(isbn));
    }

    @GetMapping
    public ResponseEntity<List<BookResponse>> searchBooks(@RequestParam(required = false) String query) {
        return ResponseEntity.ok(bookService.searchBooks(query));
    }

    @PostMapping("/{isbn}/reserve")
    public ResponseEntity<BookResponse> reserveBook(
            @PathVariable String isbn,
            @Valid @RequestBody ReserveBookRequest request
    ) {
        return ResponseEntity.ok(bookService.reserveBook(isbn, request.getUsername()));
    }

    @PostMapping("/{isbn}/return")
    public ResponseEntity<BookResponse> returnBook(@PathVariable String isbn) {
        return ResponseEntity.ok(bookService.returnBook(isbn));
    }
}
