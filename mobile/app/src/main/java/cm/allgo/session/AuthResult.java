package cm.allgo.session;

/** Résultat d'une inscription ou d'une connexion. */
public final class AuthResult {

    public enum Status {
        SUCCESS, INVALID_INPUT, INVALID_CREDENTIALS, EMAIL_EXISTS, ERROR
    }

    private final Status status;
    private final String message;

    private AuthResult(Status status, String message) {
        this.status = status;
        this.message = message;
    }

    public static AuthResult success() {
        return new AuthResult(Status.SUCCESS, null);
    }

    public static AuthResult invalidInput(String message) {
        return new AuthResult(Status.INVALID_INPUT, message);
    }

    public static AuthResult invalidCredentials(String message) {
        return new AuthResult(Status.INVALID_CREDENTIALS, message);
    }

    public static AuthResult emailExists(String message) {
        return new AuthResult(Status.EMAIL_EXISTS, message);
    }

    public static AuthResult error(String message) {
        return new AuthResult(Status.ERROR, message);
    }

    public Status getStatus() {
        return status;
    }

    public String getMessage() {
        return message;
    }

    public boolean isSuccess() {
        return status == Status.SUCCESS;
    }
}
