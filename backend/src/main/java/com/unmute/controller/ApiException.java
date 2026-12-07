package com.unmute.controller;

import org.springframework.http.HttpStatus;

/** An error the API reports as {@code {"message": ...}} with the given status. */
public class ApiException extends RuntimeException {

    /** The HTTP status to answer with. */
    private final HttpStatus status;

    /**
     * Creates an error.
     *
     * @param status  the HTTP status to answer with
     * @param message what went wrong, shown to the person as is
     */
    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    /**
     * The HTTP status to answer with.
     *
     * @return the status
     */
    public HttpStatus getStatus() {
        return status;
    }

    /**
     * A 404 for a session that doesn't exist, or that the caller may not see. The two are
     * answered the same, so nobody can probe for other people's sessions.
     *
     * @return the error
     */
    public static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Session not found");
    }

    /**
     * A 409: the request clashes with the current state, such as accepting a request someone else took.
     *
     * @param message what went wrong
     * @return the error
     */
    public static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, message);
    }

    /**
     * A 400: the request itself isn't acceptable.
     *
     * @param message what went wrong
     * @return the error
     */
    public static ApiException badRequest(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }

    /**
     * A 403: the caller's kind of account may not do this.
     *
     * @param message what went wrong
     * @return the error
     */
    public static ApiException forbidden(String message) {
        return new ApiException(HttpStatus.FORBIDDEN, message);
    }
}
