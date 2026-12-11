package minivcs.cli;

/** The command was typed wrongly (missing or unknown argument). The usage line is shown after it. */
public class UsageException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public UsageException(String message) {
        super(message);
    }
}
