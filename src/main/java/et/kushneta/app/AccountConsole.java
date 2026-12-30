package et.kushneta.app;

import et.kushneta.model.*;
import et.kushneta.service.AuthService;
import java.io.Console;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;

/** Terminal entry point until the JavaFX login screens are available. */
public final class AccountConsole {
    public static void main(String[] args) {
        run();
    }

    static void run() {
        Console console = System.console();
        if (console == null || !console.isTerminal()) {
            System.err.println("Run AccountConsole from a terminal for hidden password entry.");
            return;
        }
        Path directory = Path.of(System.getProperty("user.home"), ".kushneta");
        try (AuthService auth = openSession(console, directory)) {
            User signedIn = null;
            while (true) {
                try {
                    if (auth.needsSetup()) {
                        console.printf("First launch. Create the dispatcher account.%n");
                        register(console, auth, Role.DISPATCHER);
                    } else if (signedIn == null) {
                        String command = read(console, "1 Sign in   2 Register customer   0 Exit");
                        if (command.equals("0")) return;
                        if (command.equals("2")) register(console, auth, Role.CUSTOMER);
                        if (command.equals("1")) {
                            String name = read(console, "Username");
                            char[] password = password(console);
                            try {
                                signedIn = auth.login(name, password);
                            } finally {
                                Arrays.fill(password, '\0');
                            }
                        }
                    } else {
                        console.printf("%s (%s)%n", signedIn.getDisplayName(), signedIn.getRole());
                        String options = signedIn instanceof Dispatcher ? "1 Create driver   2 List drivers   " : "";
                        String command = read(console, options + "9 Log out   0 Exit");
                        if (command.equals("0")) return;
                        if (command.equals("9")) {
                            auth.logout();
                            signedIn = null;
                        } else if (signedIn instanceof Dispatcher) {
                            if (command.equals("1")) register(console, auth, Role.DRIVER);
                            if (command.equals("2")) {
                                for (Driver driver : auth.drivers()) {
                                    console.printf("%s (%s)%n", driver.getDisplayName(), driver.getUserName());
                                }
                            }
                        }
                    }
                } catch (SecurityException | IllegalArgumentException | IllegalStateException error) {
                    console.printf("%s%n", error.getMessage());
                }
            }
        } catch (java.io.EOFException end) {
            console.printf("%nSigned out.%n");
        } catch (IOException | java.io.UncheckedIOException error) {
            System.err.println("Cannot open or save the project: " + error.getMessage());
        }
    }

    private static AuthService openSession(Console console, Path directory) throws IOException {
        try {
            return new AuthService(directory);
        } catch (IOException failure) {
            if (!java.nio.file.Files.isRegularFile(directory.resolve("accounts.bak"))) throw failure;
            console.printf("Cannot read the saved project. %s%n", failure.getMessage());
            String choice = read(console, "Restore the previous save? The current file will be kept separately. (yes/no)");
            if (!choice.equalsIgnoreCase("yes")) throw failure;
            AuthService.restoreBackup(directory);
            return new AuthService(directory);
        }
    }

    private static void register(Console console, AuthService auth, Role role) throws IOException {
        String name = read(console, "Username");
        String display = read(console, "Display name");
        String location = role == Role.DRIVER ? read(console, "Starting location") : null;
        char[] password = password(console);
        try {
            switch (role) {
                case CUSTOMER -> auth.registerCustomer(name, display, password);
                case DISPATCHER -> auth.setupDispatcher(name, display, password);
                case DRIVER -> auth.createDriver(name, display, password, location);
            }
            console.printf("Account created.%n");
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private static String read(Console console, String prompt) throws IOException {
        String value = console.readLine("%s: ", prompt);
        if (value == null) throw new java.io.EOFException();
        return value.strip();
    }

    private static char[] password(Console console) throws IOException {
        char[] value = console.readPassword("Password: ");
        if (value == null) throw new java.io.EOFException();
        return value;
    }
}
