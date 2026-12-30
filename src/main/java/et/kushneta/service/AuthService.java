package et.kushneta.service;

import et.kushneta.model.*;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

/** One instance per running application. Pass it to every service that needs a caller. */
public final class AuthService implements AutoCloseable {
    record Account(User user, PasswordHasher.Credential credential) {}

    private final Map<String, Account> accounts = new LinkedHashMap<>();
    final AppState state = new AppState();
    private final Session session = new Session();
    private final AccountStore store;
    private boolean closed;

    /** Isolated in-memory accounts for tests and the sample checkout. */
    public AuthService() {
        store = null;
    }

    public AuthService(Path directory) throws IOException {
        store = new AccountStore(directory);
        store.load(accounts, state);
        state.resumeTrips();
    }

    public static void restoreBackup(Path directory) throws IOException {
        new AccountStore(directory).restoreBackup();
    }

    boolean isPersistent() {
        return store != null;
    }

    void saveChanges() {
        ensureOpen();
        if (store == null || accounts.isEmpty()) return;
        try {
            store.save(accounts.values(), state);
        } catch (IOException failure) {
            // Do not keep using unsaved changes or retry them silently on close.
            closed = true;
            session.logout();
            state.stopAll();
            throw new java.io.UncheckedIOException("Save failed. Reopen the last saved session.", failure);
        }
    }

    static String normalize(String name) {
        return name == null ? "" : name.strip().toLowerCase(Locale.ROOT);
    }

    public boolean needsSetup() {
        ensureOpen();
        return accounts.isEmpty();
    }

    public Dispatcher setupDispatcher(String username, String displayName, char[] password) {
        if (!needsSetup()) throw new IllegalStateException("Dispatcher setup is already complete.");
        return register(new Dispatcher(id(), displayName, normalize(username)), password);
    }

    public Customer registerCustomer(String username, String displayName, char[] password) {
        if (needsSetup()) throw new IllegalStateException("Set up the dispatcher first.");
        session.requireLoggedOut();
        return register(new Customer(id(), displayName, normalize(username)), password);
    }

    public Driver createDriver(String username, String displayName, char[] password, String location) {
        if (!(currentUser() instanceof Dispatcher)) {
            throw new SecurityException("Only the dispatcher can register a driver.");
        }
        return register(new Driver(id(), displayName, normalize(username), location), password);
    }

    private static String id() {
        return UUID.randomUUID().toString();
    }

    private <T extends User> T register(T user, char[] password) {
        String key = user.getUserName();
        if (accounts.containsKey(key)) throw new IllegalArgumentException("Username already taken.");
        Account account = new Account(user, PasswordHasher.create(password));
        accounts.put(key, account);
        try {
            if (store != null) store.save(accounts.values(), state);
        } catch (IOException failure) {
            accounts.remove(key);
            throw new IllegalStateException("Could not save the account.", failure);
        }
        return user;
    }

    public User login(String username, char[] password) {
        ensureOpen();
        session.requireLoggedOut();
        Account account = accounts.get(normalize(username));
        if (account == null || !account.user().isActive() || password == null
                || !PasswordHasher.matches(password, account.credential())) {
            throw new SecurityException("Invalid username or password.");
        }
        session.start(account.user());
        return account.user();
    }

    public User currentUser() {
        ensureOpen();
        return session.requireUser();
    }

    public void logout() {
        saveChanges();
        session.logout();
    }

    void requireCurrent(User caller) {
        if (currentUser() != caller) throw new SecurityException("Account does not match the current session.");
    }

    void requireRegisteredDriver(Driver driver) {
        Account account = driver == null ? null : accounts.get(driver.getUserName());
        if (account == null || account.user() != driver || !driver.isActive()) {
            throw new IllegalArgumentException("An active registered driver is required.");
        }
    }

    public void saveDispatcherChanges(Dispatcher dispatcher) {
        requireCurrent(dispatcher);
        saveChanges();
    }

    public void setDuty(Driver driver, boolean onDuty) {
        requireCurrent(driver);
        if (driver.isBusy() && !onDuty) throw new IllegalStateException("Finish the delivery first.");
        if (onDuty) driver.goOnDuty();
        else driver.goOffDuty();
        saveChanges();
    }

    public List<Driver> drivers() {
        if (!(currentUser() instanceof Dispatcher)) {
            throw new SecurityException("Only the dispatcher can list drivers.");
        }
        return accounts.values().stream().map(Account::user)
                .filter(Driver.class::isInstance).map(Driver.class::cast).toList();
    }

    private void ensureOpen() {
        if (closed) throw new IllegalStateException("Account service closed.");
    }

    @Override
    public void close() throws IOException {
        if (closed) return;
        session.logout();
        closed = true;
        state.stopAll();
        if (store != null && !accounts.isEmpty()) store.save(accounts.values(), state);
    }
}
