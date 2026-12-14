package edu.findback.exception;

/** Parent of our custom exceptions, so the UI can catch them all with one catch block. */
public class FindBackException extends Exception {
    public FindBackException(String message) { super(message); }

    /** Wrong email or password. */
    public static class InvalidLoginException extends FindBackException {
        public InvalidLoginException(String message) { super(message); }
    }

    /** Email is already registered. */
    public static class DuplicateEmailException extends FindBackException {
        public DuplicateEmailException(String message) { super(message); }
    }

    /** A claim breaks a rule (own item, duplicate claim, already returned...). */
    public static class InvalidClaimException extends FindBackException {
        public InvalidClaimException(String message) { super(message); }
    }
}
