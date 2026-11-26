package cm.allgo.network;

/** Résultat d'un appel réseau, ramené sur le thread UI par ApiClient. */
public final class ApiResult {

    public enum Kind {
        OK, ERROR, TIMEOUT, INVALID_RESPONSE
    }

    private final Kind kind;
    private final String label;
    private final String data;

    private ApiResult(Kind kind, String label, String data) {
        this.kind = kind;
        this.label = label;
        this.data = data;
    }

    public static ApiResult ok(String dataJson) {
        return new ApiResult(Kind.OK, "Succès", dataJson == null ? "{}" : dataJson);
    }

    public static ApiResult error(String code, String message) {
        String safeCode = (code == null || code.isEmpty()) ? "UNKNOWN" : code;
        String safeMessage = (message == null || message.isEmpty()) ? "Erreur serveur" : message;
        return new ApiResult(Kind.ERROR, "Erreur " + safeCode + " : " + safeMessage, null);
    }

    public static ApiResult timeout() {
        return new ApiResult(Kind.TIMEOUT,
                "Délai dépassé : serveur injoignable (mode démonstration)", null);
    }

    public static ApiResult invalidResponse(String reason) {
        String safeReason = (reason == null || reason.isEmpty()) ? "réponse illisible" : reason;
        return new ApiResult(Kind.INVALID_RESPONSE,
                "Réponse serveur invalide : " + safeReason, null);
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
}
