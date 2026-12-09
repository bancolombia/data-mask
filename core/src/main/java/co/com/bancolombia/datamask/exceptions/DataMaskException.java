package co.com.bancolombia.datamask.exceptions;

public class DataMaskException extends RuntimeException {
    public DataMaskException(Throwable cause) {
        super(cause);
    }

    public DataMaskException(String message, Throwable cause) {
        super(message, cause);
    }
}
