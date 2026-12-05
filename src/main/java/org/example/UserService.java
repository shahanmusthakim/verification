package org.example;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+?[0-9][0-9\\s\\-()]{5,18}[0-9]$");

    private final LibraryUserRepository userRepository;

    @Transactional
    public UserResponse registerUser(CreateUserRequest request) {
        if (request == null) {
            throw new ValidationException("User registration request must not be null");
        }

        String username = requireNotBlank(request.getUsername(), "Username");
        String firstName = requireNotBlank(request.getFirstName(), "First name");
        String lastName = requireNotBlank(request.getLastName(), "Last name");
        String phoneNumber = requireNotBlank(request.getPhoneNumber(), "Phone number");
        String email = requireNotBlank(request.getEmail(), "Email");

        if (!PHONE_PATTERN.matcher(phoneNumber).matches()) {
            throw new ValidationException("Invalid phone number format: " + phoneNumber);
        }
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            throw new ValidationException("Invalid email format: " + email);
        }

        if (userRepository.existsByUsername(username)) {
            throw new DuplicateResourceException("User already exists with username: " + username);
        }

        LibraryUser user = LibraryUser.builder()
                .username(username)
                .firstName(firstName)
                .lastName(lastName)
                .phoneNumber(phoneNumber)
                .email(email)
                .libraryScore(0)
                .build();

        LibraryUser saved = userRepository.save(user);
        log.info("Registered user username='{}'", saved.getUsername());
        return UserResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public UserResponse getUserByUsername(String username) {
        String trimmed = requireNotBlank(username, "Username");
        LibraryUser user = userRepository.findByUsername(trimmed)
                .orElseThrow(() -> new UserNotFoundException("User not found: " + trimmed));
        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers() {
        return userRepository.findAllByOrderByUsernameAsc().stream()
                .map(UserResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public long countUsers() {
        return userRepository.count();
    }

    private String requireNotBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(fieldName + " must not be blank");
        }
        return value.trim();
    }
}
