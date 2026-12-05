package org.example;

public record UserResponse(
        Long id,
        String username,
        String firstName,
        String lastName,
        String phoneNumber,
        String email,
        int libraryScore
) {
    public static UserResponse from(LibraryUser user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getFirstName(),
                user.getLastName(),
                user.getPhoneNumber(),
                user.getEmail(),
                user.getLibraryScore()
        );
    }
}
