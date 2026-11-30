package com.promise.core.web;

/** Errors the API reports on purpose. */
public final class ApiExceptions {

    private ApiExceptions() {
    }

    /** Missing, or not visible to the caller. Both look the same on purpose. */
    public static class NotFound extends RuntimeException {
        public NotFound() {
            super("Not found");
        }
    }

    /** The claim changed since the caller read it. */
    public static class Conflict extends RuntimeException {
        public Conflict(String message) {
            super(message);
        }
    }

    /** Understood, but against a business rule. */
    public static class RuleViolation extends RuntimeException {
        private final String code;

        public RuleViolation(String code, String message) {
            super(message);
            this.code = code;
        }

        public String code() {
            return code;
        }
    }
}
