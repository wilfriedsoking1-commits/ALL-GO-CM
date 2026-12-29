package cm.allgo.server;

import cm.allgo.protocol.JsonProtocol.ErrorCode;

/** Exception metier traduite directement en erreur JSON sans fuite technique. */
public final class ServiceException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    private final ErrorCode code;

    public ServiceException(ErrorCode code, String userMessage) {
        super(userMessage);
        this.code = code;
    }

    public ErrorCode getCode() {
        return code;
    }
}
