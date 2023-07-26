package oap.tools.maven.deptree.processors.exceptions;

public class XmlProcessingException extends RuntimeException {
    public XmlProcessingException(Exception cause) {
        super(cause);
    }

    public XmlProcessingException(String message, Exception cause) {
        super(message, cause);
    }
}
