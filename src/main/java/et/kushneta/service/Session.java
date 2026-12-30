package et.kushneta.service;

import et.kushneta.model.User;

/** One login at a time. This state is never written to disk. */
final class Session {
    private User current;

    void requireLoggedOut() {
        if (current != null && !current.isActive()) logout();
        if (current != null) throw new IllegalStateException("Log out before switching accounts.");
    }

    void start(User user) {
        requireLoggedOut();
        current = user;
    }

    User requireUser() {
        if (current == null || !current.isActive()) {
            logout();
            throw new SecurityException("Please sign in with an active account.");
        }
        return current;
    }

    void logout() {
        current = null;
    }
}
