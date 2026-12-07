package com.unmute.dto;

import com.unmute.model.User;
import jakarta.validation.constraints.AssertTrue;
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
     * @param password    8 to 72 characters (BCrypt only uses the first 72 bytes)
     * @param acceptTerms must be true: the person agrees to the Terms and the Privacy policy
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
            String password,

            @AssertTrue(message = "Please agree to the Terms and the Privacy policy")
            boolean acceptTerms) {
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
     * Continuing as a guest, without an account.
     *
     * @param acceptTerms must be true: the person agrees to the Terms and the Privacy policy
     */
    public record GuestRequest(
            @AssertTrue(message = "Please agree to the Terms and the Privacy policy") boolean acceptTerms) {
    }

    /**
     * Asking for a password reset link.
     *
     * @param email the account's email address
     */
    public record ForgotPasswordRequest(
            @NotBlank(message = "Enter your email address")
            @Email(message = "Email is not valid")
            String email) {
    }

    /**
     * Setting a new password with a reset link.
     *
     * @param token       the token from the emailed link
     * @param newPassword the new password, 8 to 72 characters
     */
    public record ResetPasswordRequest(
            @NotBlank(message = "This reset link is incomplete") String token,

            @NotBlank(message = "Enter a new password")
            @Size(min = 8, max = 72, message = "New password must be 8 to 72 characters")
            String newPassword) {
    }

    /**
     * What the API returns for a user: never includes the password.
     *
     * @param id              the account's id
     * @param name            full name
     * @param email           email address; null for guests
     * @param username        username
     * @param role            "speaker" or "listener"
     * @param guest           true for guest accounts
     * @param admin           true for admins, who review reports and approve companions
     * @param companionStatus companions only: "pending", "approved" or "declined"; null for others
     * @param pledged         companions only: whether they've taken the companion pledge
     * @param emailAlerts     companions only: whether they're emailed when asked for while away
     */
    public record UserResponse(Long id, String name, String email, String username, String role,
                               boolean guest, boolean admin, String companionStatus, boolean pledged,
                               boolean emailAlerts) {

        /**
         * Builds the response for an account that isn't an admin.
         *
         * @param user the account
         * @return its public details
         */
        public static UserResponse from(User user) {
            return from(user, false);
        }

        /**
         * Builds the response for an account.
         *
         * @param user  the account
         * @param admin whether it's an admin
         * @return its public details
         */
        public static UserResponse from(User user, boolean admin) {
            String status = null;
            if (user.isListener()) {
                status = user.isApprovedCompanion() ? "approved"
                        : user.getCompanionStatus().name().toLowerCase(java.util.Locale.ROOT);
            }
            return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getUsername(),
                    user.getRole(), user.isGuest(), admin, status, user.getPledgedAt() != null,
                    Boolean.TRUE.equals(user.getEmailAlerts()));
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
