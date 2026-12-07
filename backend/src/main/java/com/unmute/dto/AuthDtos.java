package com.unmute.dto;

import com.unmute.model.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Request and response bodies for {@code /api/auth}. */
public final class AuthDtos {

    /** Not instantiable: this class only groups the record types below. */
    private AuthDtos() {
    }

    /**
     * Creating an account.
     *
     * @param name     full name, up to 100 characters
     * @param email    email address, unique across accounts
     * @param username 3 to 30 letters, digits, {@code _} or {@code .}; unique across accounts
     * @param password 8 to 72 characters (BCrypt only uses the first 72 bytes)
     */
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

            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters")
            String password) {
    }

    /**
     * Logging in.
     *
     * @param username the account's username
     * @param password the account's password
     */
    public record LoginRequest(
            @NotBlank(message = "Username is required") String username,
            @NotBlank(message = "Password is required") String password) {
    }

    /**
     * Changing your own name and email.
     *
     * @param name  the new full name, up to 100 characters
     * @param email the new email address, not used by another account
     */
    public record UpdateProfileRequest(
            @NotBlank(message = "Name is required")
            @Size(max = 100, message = "Name must be at most 100 characters")
            String name,

            @NotBlank(message = "Email is required")
            @Email(message = "Email is not valid")
            @Size(max = 254, message = "Email is too long")
            String email) {
    }

    /**
     * Changing your own password.
     *
     * @param currentPassword the password you have now, to prove it's you
     * @param newPassword     the new password, 8 to 72 characters
     */
    public record ChangePasswordRequest(
            @NotBlank(message = "Enter your current password") String currentPassword,

            @NotBlank(message = "Enter a new password")
            @Size(min = 8, max = 72, message = "New password must be 8 to 72 characters")
            String newPassword) {
    }

    /**
     * What the API returns for a user: never includes the password.
     *
     * @param id       the account's id
     * @param name     full name
     * @param email    email address
     * @param username username
     * @param role     "speaker" or "listener"
     */
    public record UserResponse(Long id, String name, String email, String username, String role) {

        /**
         * Builds the response for an account.
         *
         * @param user the account
         * @return its public details
         */
        public static UserResponse from(User user) {
            return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getUsername(), user.getRole());
        }
    }

    /**
     * The body of every error the API returns.
     *
     * @param message what went wrong, written to be shown to the person
     */
    public record ErrorResponse(String message) {
    }
}
