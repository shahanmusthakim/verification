package org.example;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BookRepository extends JpaRepository<Book, String> {

    List<Book> findAllByOrderByNameAsc();

    List<Book> findByStatusOrderByNameAsc(BookStatus status);

    List<Book> findByBorrowedByOrderByNameAsc(String borrowedBy);

    long countByStatus(BookStatus status);

    @Query("""
        SELECT b FROM Book b
        WHERE LOWER(b.name) LIKE LOWER(CONCAT('%', :query, '%'))
           OR LOWER(b.author) LIKE LOWER(CONCAT('%', :query, '%'))
        ORDER BY b.name ASC
        """)
    List<Book> searchByNameOrAuthor(@Param("query") String query);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        UPDATE Book b
        SET b.status = org.example.BookStatus.BORROWED, b.borrowedBy = :username
        WHERE b.isbn = :isbn AND b.status = org.example.BookStatus.AVAILABLE
        """)
    int reserveIfAvailable(@Param("isbn") String isbn, @Param("username") String username);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        UPDATE Book b
        SET b.status = org.example.BookStatus.AVAILABLE, b.borrowedBy = null
        WHERE b.isbn = :isbn AND b.status = org.example.BookStatus.BORROWED
        """)
    int returnIfBorrowed(@Param("isbn") String isbn);
}
