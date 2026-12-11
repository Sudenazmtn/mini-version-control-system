package minivcs.core;

/**
 * An operation could not be carried out, for a reason the user can act on (unknown branch,
 * unrecorded changes, damaged repository, ...). The message is meant to be shown as it is.
 */
public class VcsException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public VcsException(String message) {
        super(message);
    }
}
