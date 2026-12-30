package et.kushneta.service;

import et.kushneta.model.*;
import et.kushneta.routing.RoadGraph;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

public class AuthServiceTest {
    private static final char[] PASSWORD = "demo123".toCharArray();

    public static void main(String[] args) throws IOException {
        Path directory = Files.createTempDirectory("kushneta-auth");
        Path file = directory.resolve("accounts.bin");
        try {
            var first = PasswordHasher.create(PASSWORD);
            var second = PasswordHasher.create(PASSWORD);
            check(!Arrays.equals(first.salt(), second.salt()) && !Arrays.equals(first.hash(), second.hash()));
            String driverId;
            try (AuthService auth = new AuthService(directory)) {
                OrderService orders = new OrderService(auth, new RoadGraph());
                check(auth.needsSetup());
                reject(() -> auth.registerCustomer("user", "Test", PASSWORD));
                reject(() -> auth.setupDispatcher("admin", "Selam", "  ".toCharArray()));
                Dispatcher admin = auth.setupDispatcher("admin", "Selam", PASSWORD);
                reject(() -> auth.setupDispatcher("admin2", "Admin", PASSWORD));
                Customer customer = auth.registerCustomer(" Abel ", "Abel", PASSWORD);
                reject(() -> auth.registerCustomer("ABEL", "Other", PASSWORD));
                reject(() -> auth.login("missing", PASSWORD));
                reject(() -> auth.login("abel", "incorrect".toCharArray()));
                reject(() -> orders.getCustomerHistory(customer));
                check(auth.login("ABEL", PASSWORD) == customer);
                reject(() -> auth.login("admin", PASSWORD));
                reject(() -> auth.createDriver("driver", "Kaleb", PASSWORD, "Bole"));
                reject(auth::drivers);
                reject(() -> orders.getPendingOrders(admin));
                reject(() -> orders.getCustomerHistory(new Customer(customer.getUserId(), "Abel", "abel")));
                check(auth.currentUser() == customer);
                customer.deactivate();
                reject(auth::currentUser);
                reject(() -> auth.login("abel", PASSWORD));
                customer.activate();
                auth.login("admin", PASSWORD);
                Driver driver = auth.createDriver("driver", "Kaleb", PASSWORD, "Bole");
                driverId = driver.getUserId();
                check(auth.drivers().contains(driver));
                auth.logout();
                reject(() -> orders.getPendingOrders(admin));
                check(auth.login("driver", PASSWORD) == driver);
                reject(() -> auth.createDriver("other", "Other", PASSWORD, "Bole"));
            }
            check(!Files.readString(file, StandardCharsets.ISO_8859_1).contains(new String(PASSWORD)));
            try (AuthService restored = new AuthService(directory)) {
                check(!restored.needsSetup());
                reject(restored::currentUser);
                check(restored.login("driver", PASSWORD) instanceof Driver driver
                        && driver.getUserId().equals(driverId) && driver.getCurrentLocationId().equals("Bole"));
                restored.logout();
                check(restored.login("abel", PASSWORD).getRole() == Role.CUSTOMER);
                restored.logout();
                check(restored.login("admin", PASSWORD).getRole() == Role.DISPATCHER);
            }
            Files.writeString(file, "damaged");
            expectUnavailable(directory);
            check(Files.readString(file).equals("damaged"));
            System.out.println("All authentication checks passed.");
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(directory.resolve("accounts.bak"));
            Files.deleteIfExists(directory);
        }
    }

    private static void expectUnavailable(Path directory) throws IOException {
        try (AuthService unexpected = new AuthService(directory)) {
            throw new AssertionError("Opened invalid store: " + unexpected.needsSetup());
        } catch (IOException expected) {
            // Refuse to reopen or reset the account database.
        }
    }

    private static void reject(Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException | IllegalStateException | SecurityException expected) {
            return;
        }
        throw new AssertionError("Expected rejection.");
    }

    private static void check(boolean condition) {
        if (!condition) throw new AssertionError("Authentication check failed.");
    }
}
