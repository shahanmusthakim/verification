package org.example;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface LibraryUserRepository extends JpaRepository<LibraryUser, Long> {

    Optional<LibraryUser> findByUsername(String username);

    boolean existsByUsername(String username);

    List<LibraryUser> findAllByOrderByUsernameAsc();

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE LibraryUser u SET u.libraryScore = u.libraryScore + 1 WHERE u.username = :username")
    int incrementLibraryScore(@Param("username") String username);
}
