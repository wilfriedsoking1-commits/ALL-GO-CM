package cm.allgo.network;

/** Résultat d'un appel réseau, ramené sur le thread UI par ApiClient. */
public final class ApiResult {

    public enum Kind {
        OK, ERROR, TIMEOUT, INVALID_RESPONSE
    }

    private final Kind kind;
    private final String label;
    private final String data;
    private final String code;
    private final String message;

    private ApiResult(Kind kind, String label, String data, String code, String message) {
        this.kind = kind;
        this.label = label;
        this.data = data;
        this.code = code;
        this.message = message;
    }

    public static ApiResult ok(String dataJson) {
        return new ApiResult(Kind.OK, "Succès", dataJson == null ? "{}" : dataJson, null, null);
    }

    public static ApiResult error(String code, String message) {
        String safeCode = (code == null || code.isEmpty()) ? "UNKNOWN" : code;
        String safeMessage = (message == null || message.isEmpty()) ? "Erreur serveur" : message;
        return new ApiResult(Kind.ERROR,
                "Erreur " + safeCode + " : " + safeMessage, null, safeCode, safeMessage);
    }

    public static ApiResult timeout() {
        return new ApiResult(Kind.TIMEOUT,
                "Délai dépassé : serveur injoignable", null, null, null);
    }

    public static ApiResult invalidResponse(String reason) {
        String safeReason = (reason == null || reason.isEmpty()) ? "réponse illisible" : reason;
        return new ApiResult(Kind.INVALID_RESPONSE,
                "Réponse serveur invalide : " + safeReason, null, null, null);
    }

    public Kind getKind() {
        return kind;
    }

    public boolean isOk() {
        return kind == Kind.OK;
    }

    /** Libellé français, prêt à être affiché. */
    public String getLabel() {
        return label;
    }

    /** Données JSON brutes de la réponse ; null sauf quand isOk() est vrai. */
    public String getData() {
        return data;
    }

    /** Code d'erreur du serveur (UNAUTHENTICATED, RATE_LIMITED, BAD_REQUEST…). */
    public String getCode() {
        return code;
    }

    /** Message d'erreur du serveur, sans le préfixe du libellé. */
    public String getMessage() {
        return message;
    }
}
