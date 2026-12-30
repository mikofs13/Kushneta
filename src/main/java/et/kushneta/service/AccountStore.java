package et.kushneta.service;

import et.kushneta.model.*;
import et.kushneta.storage.OrderStore;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Save accounts and their orders together so active assignments stay in sync. */
final class AccountStore {
    private static final String OLD_FORMAT = "Kushneta-accounts-v1-PBKDF2-HMAC-SHA256";
    private static final String DRIVER_FORMAT = "Kushneta-accounts-v2-PBKDF2-HMAC-SHA256";
    private static final String FORMAT = "Kushneta-accounts-v3-PBKDF2-HMAC-SHA256";
    private final Path file;

    AccountStore(Path directory) throws IOException {
        Files.createDirectories(directory);
        file = directory.resolve("accounts.bin");
    }

    void load(Map<String, AuthService.Account> accounts, Map<String, Order> orders) throws IOException {
        if (Files.notExists(file, LinkOption.NOFOLLOW_LINKS)) return;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            String version = in.readUTF();
            boolean oldFormat = OLD_FORMAT.equals(version);
            boolean hasOrders = FORMAT.equals(version);
            if ((!oldFormat && !DRIVER_FORMAT.equals(version) && !hasOrders)
                    || in.readInt() != PasswordHasher.ITERATIONS) {
                throw new IOException("Unsupported account file.");
            }
            int count = in.readInt();
            Map<String, User> usersById = new HashMap<>();
            Set<String> vehicleIds = new HashSet<>();
            int dispatchers = 0;
            for (int i = 0; i < count; i++) {
                Role role = Role.valueOf(in.readUTF());
                String id = in.readUTF();
                String username = in.readUTF();
                String display = in.readUTF();
                if (usersById.containsKey(id) || !username.equals(AuthService.normalize(username)) || accounts.containsKey(username)) {
                    throw new IOException("Invalid account identity.");
                }
                User user = switch (role) {
                    case CUSTOMER -> new Customer(id, display, username);
                    case DISPATCHER -> new Dispatcher(id, display, username);
                    case DRIVER -> new Driver(id, display, username, in.readUTF());
                };
                if (role == Role.DISPATCHER) dispatchers++;
                if (!in.readBoolean()) user.deactivate();
                if (user instanceof Driver driver && !oldFormat) {
                    readDriverDetails(in, driver, vehicleIds);
                }
                byte[] salt = new byte[PasswordHasher.SALT_BYTES];
                byte[] hash = new byte[PasswordHasher.HASH_BYTES];
                in.readFully(salt);
                in.readFully(hash);
                accounts.put(username, new AuthService.Account(user, new PasswordHasher.Credential(salt, hash)));
                usersById.put(id, user);
            }
            if (hasOrders) OrderStore.read(in, orders, usersById);
            if (dispatchers != 1 || in.read() != -1) throw new IOException("Invalid account file.");
        } catch (IllegalArgumentException | EOFException e) {
            throw new IOException("The account file is damaged. Restore a backup.", e);
        }
    }

    void save(Collection<AuthService.Account> accounts, Collection<Order> orders) throws IOException {
        Path temp = Files.createTempFile(file.getParent(), "accounts-", ".tmp");
        try {
            try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(temp)))) {
                out.writeUTF(FORMAT);
                out.writeInt(PasswordHasher.ITERATIONS);
                out.writeInt(accounts.size());
                Set<String> vehicleIds = new HashSet<>();
                for (AuthService.Account account : accounts) {
                    User user = account.user();
                    out.writeUTF(user.getRole().name());
                    out.writeUTF(user.getUserId());
                    out.writeUTF(user.getUserName());
                    out.writeUTF(user.getDisplayName());
                    if (user instanceof Driver driver) out.writeUTF(driver.getCurrentLocationId());
                    out.writeBoolean(user.isActive());
                    if (user instanceof Driver driver) {
                        writeDriverDetails(out, driver, vehicleIds);
                    }
                    out.write(account.credential().salt());
                    out.write(account.credential().hash());
                }
                OrderStore.write(out, orders);
            }
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private void writeDriverDetails(DataOutputStream out, Driver driver, Set<String> vehicleIds) throws IOException {
        out.writeBoolean(driver.isOnDuty());
        out.writeBoolean(driver.hasVehicle());
        if (!driver.hasVehicle()) return;

        Vehicle vehicle = driver.getVehicle();
        if (!vehicleIds.add(vehicle.getVehicleId())) throw new IOException("Vehicle assigned twice.");
        String type = switch (vehicle) {
            case Bicycle bike -> "BICYCLE";
            case Motorcycle motorcycle -> "MOTORCYCLE";
            case Car car -> "CAR";
            default -> throw new IOException("Unknown vehicle type.");
        };
        out.writeUTF(type);
        out.writeUTF(vehicle.getVehicleId());
        out.writeUTF(vehicle.getRegistrationNumber());
        out.writeBoolean(vehicle.isAvailable());
    }

    private void readDriverDetails(DataInputStream in, Driver driver, Set<String> vehicleIds) throws IOException {
        if (in.readBoolean()) {
            if (!driver.isActive()) throw new IOException("Inactive driver cannot be on duty.");
            driver.goOnDuty();
        }
        boolean hasVehicle = in.readBoolean();
        if (!hasVehicle) return;

        String type = in.readUTF();
        String id = in.readUTF();
        String registration = in.readUTF();
        boolean enabled = in.readBoolean();
        if (!vehicleIds.add(id)) throw new IOException("Vehicle assigned twice.");
        Vehicle vehicle = switch (type) {
            case "BICYCLE" -> new Bicycle(id, registration);
            case "MOTORCYCLE" -> new Motorcycle(id, registration);
            case "CAR" -> new Car(id, registration);
            default -> throw new IOException("Unknown vehicle type.");
        };
        driver.assignVehicle(vehicle);
        // A vehicle may have been disabled after it was linked.
        if (!enabled) vehicle.disable();
    }
}
