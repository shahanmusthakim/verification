package org.example;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequiredArgsConstructor
public class LibraryWebController {

    private final BookService bookService;
    private final UserService userService;

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("totalBooks", bookService.countBooks());
        model.addAttribute("availableBooks", bookService.countByStatus(BookStatus.AVAILABLE));
        model.addAttribute("borrowedBooks", bookService.countByStatus(BookStatus.BORROWED));
        model.addAttribute("totalUsers", userService.countUsers());
        return "index";
    }

    @GetMapping("/books")
    public String listBooks(@RequestParam(required = false) String query, Model model) {
        List<BookResponse> books = bookService.searchBooks(query);
        model.addAttribute("books", books);
        model.addAttribute("query", query != null ? query : "");
        return "books";
    }

    @GetMapping("/books/add")
    public String showAddBookForm(Model model) {
        if (!model.containsAttribute("bookForm")) {
            model.addAttribute("bookForm", new CreateBookRequest());
        }
        return "add-book";
    }

    @PostMapping("/books/add")
    public String addBook(
            @Valid @ModelAttribute("bookForm") CreateBookRequest bookForm,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("errorMessage", "Please correct the highlighted book fields.");
            return "add-book";
        }
        try {
            BookResponse saved = bookService.registerBook(bookForm);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Book \"" + saved.name() + "\" (ISBN: " + saved.isbn() + ") added successfully.");
            return "redirect:/books";
        } catch (DuplicateResourceException | ValidationException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            return "add-book";
        }
    }

    @GetMapping("/books/reserve")
    public String showReserveForm(
            @RequestParam(required = false) String isbn,
            @RequestParam(required = false) String username,
            Model model
    ) {
        model.addAttribute("isbn", isbn != null ? isbn : "");
        model.addAttribute("username", username != null ? username : "");
        model.addAttribute("availableBooks", bookService.getBooksByStatus(BookStatus.AVAILABLE));
        return "reserve-book";
    }

    @PostMapping("/books/reserve")
    public String reserveBook(
            @RequestParam(required = false) String isbn,
            @RequestParam(required = false) String username,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        try {
            BookResponse updated = bookService.reserveBook(isbn, username);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Book \"" + updated.name() + "\" reserved for " + updated.borrowedBy() + ".");
            return "redirect:/books";
        } catch (ValidationException | BookNotFoundException | UserNotFoundException | BookNotAvailableException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("isbn", isbn != null ? isbn : "");
            model.addAttribute("username", username != null ? username : "");
            model.addAttribute("availableBooks", bookService.getBooksByStatus(BookStatus.AVAILABLE));
            return "reserve-book";
        }
    }

    @GetMapping("/books/return")
    public String showReturnForm(@RequestParam(required = false) String isbn, Model model) {
        model.addAttribute("isbn", isbn != null ? isbn : "");
        model.addAttribute("borrowedBooks", bookService.getBooksByStatus(BookStatus.BORROWED));
        return "return-book";
    }

    @PostMapping("/books/return")
    public String returnBook(
            @RequestParam(required = false) String isbn,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        try {
            BookResponse updated = bookService.returnBook(isbn);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Book \"" + updated.name() + "\" returned successfully.");
            return "redirect:/books";
        } catch (ValidationException | BookNotFoundException | BookNotAvailableException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("isbn", isbn != null ? isbn : "");
            model.addAttribute("borrowedBooks", bookService.getBooksByStatus(BookStatus.BORROWED));
            return "return-book";
        }
    }

    @GetMapping("/users/register")
    public String showRegisterUserForm(Model model) {
        if (!model.containsAttribute("userForm")) {
            model.addAttribute("userForm", new CreateUserRequest());
        }
        return "register-user";
    }

    @PostMapping("/users/register")
    public String registerUser(
            @Valid @ModelAttribute("userForm") CreateUserRequest userForm,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("errorMessage", "Please correct the highlighted user fields.");
            return "register-user";
        }
        try {
            UserResponse created = userService.registerUser(userForm);
            redirectAttributes.addFlashAttribute("successMessage",
                    "User \"" + created.username() + "\" registered successfully.");
            redirectAttributes.addAttribute("username", created.username());
            return "redirect:/users/profile";
        } catch (DuplicateResourceException | ValidationException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            return "register-user";
        }
    }

    @GetMapping("/users/profile")
    public String userProfile(@RequestParam(required = false) String username, Model model) {
        populateUserProfileModel(username, model);
        return "user-profile";
    }

    @GetMapping("/users/{username}")
    public String userProfileByPath(@PathVariable String username, Model model) {
        populateUserProfileModel(username, model);
        return "user-profile";
    }

    private void populateUserProfileModel(String username, Model model) {
        String trimmed = username != null ? username.trim() : "";
        model.addAttribute("searchedUsername", trimmed);
        model.addAttribute("allUsers", userService.getAllUsers());

        if (!trimmed.isEmpty()) {
            try {
                UserResponse user = userService.getUserByUsername(trimmed);
                model.addAttribute("userProfile", user);
                model.addAttribute("borrowedBooks", bookService.getBooksByBorrower(user.username()));
            } catch (UserNotFoundException | ValidationException ex) {
                model.addAttribute("errorMessage", ex.getMessage());
            }
        }
    }
}
