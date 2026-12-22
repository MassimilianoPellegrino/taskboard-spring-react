package it.massi.taskboard.admin;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import it.massi.taskboard.user.UserResponse;
import it.massi.taskboard.user.UserService;

/**
 * The role check is in {@code SecurityConfig}, on {@code /api/admin/**}. An admin is made by hand in the
 * database: {@code UPDATE users SET role = 'ADMIN' WHERE username = '...'}.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final UserService userService;

    public AdminController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/users")
    public List<UserResponse> findAllUsers() {
        return userService.findAll();
    }
}
