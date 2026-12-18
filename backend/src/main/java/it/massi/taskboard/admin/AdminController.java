package it.massi.taskboard.admin;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import it.massi.taskboard.user.UserResponse;
import it.massi.taskboard.user.UserService;

/**
 * Endpoints for administrators only, under {@code /api/admin}.
 * <p>
 * The rule is in {@code SecurityConfig} ({@code hasRole("ADMIN")} on {@code /api/admin/**}):
 * every new method here is protected without writing anything.
 * An admin is made by hand in the database: {@code UPDATE users SET role = 'ADMIN' WHERE username = '...'}.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final UserService userService;

    /**
     * Receives the service from Spring.
     *
     * @param userService the user service
     */
    public AdminController(UserService userService) {
        this.userService = userService;
    }

    /**
     * {@code GET /api/admin/users}.
     *
     * @return 200 with all the users (403 for a user without the ADMIN role)
     */
    @GetMapping("/users")
    public List<UserResponse> findAllUsers() {
        return userService.findAll();
    }
}
