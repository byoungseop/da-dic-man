package dadic.auth.service;

import dadic.user.row.UserRow;

public record LoginResult(Outcome outcome, String message, UserRow user) {

    public enum Outcome {
        SUCCESS, BLANK, CAPTCHA, INVALID, LOCKED, REJECTED
    }

    public boolean success() {
        return outcome == Outcome.SUCCESS;
    }

    static LoginResult fail(Outcome outcome, String message) {
        return new LoginResult(outcome, message, null);
    }
}
