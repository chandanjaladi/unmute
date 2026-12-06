package com.unmute.dto;

import com.unmute.model.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Request and response bodies for {@code /api/auth}. */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record SignupRequest(
            @NotBlank(message = "Name is required")
            @Size(max = 100, message = "Name must be at most 100 characters")
            String name,

            @NotBlank(message = "Email is required")
            @Email(message = "Email is not valid")
            @Size(max = 254, message = "Email is too long")
            String email,

            @NotBlank(message = "Username is required")
            @Size(min = 3, max = 30, message = "Username must be 3 to 30 characters")
            @Pattern(regexp = "[A-Za-z0-9_.]+", message = "Username may only contain letters, numbers, _ and .")
            String username,

            // BCrypt only uses the first 72 bytes, so cap it there.
            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters")
            String password) {
    }

    public record LoginRequest(
            @NotBlank(message = "Username is required") String username,
            @NotBlank(message = "Password is required") String password) {
    }

    public record UpdateProfileRequest(
            @NotBlank(message = "Name is required")
            @Size(max = 100, message = "Name must be at most 100 characters")
            String name,

            @NotBlank(message = "Email is required")
            @Email(message = "Email is not valid")
            @Size(max = 254, message = "Email is too long")
            String email) {
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "Enter your current password") String currentPassword,

            @NotBlank(message = "Enter a new password")
            @Size(min = 8, max = 72, message = "New password must be 8 to 72 characters")
            String newPassword) {
    }

    /** What the API returns for a user: never includes the password. */
    public record UserResponse(Long id, String name, String email, String username, String role) {
        public static UserResponse from(User user) {
            return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getUsername(), user.getRole());
        }
    }

    public record ErrorResponse(String message) {
    }
}
