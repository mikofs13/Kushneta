package et.kushneta.storage;

import et.kushneta.model.MenuItem;
import et.kushneta.model.Restaurant;
import java.io.*;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class RestaurantStore {
    private static final String FORMAT = "Kushneta-restaurants-v1";

    public static void save(List<Restaurant> restaurants, Path file) throws IOException {
        Path temp = Files.createTempFile(file.toAbsolutePath().getParent(), "restaurants-", ".tmp");
        try {
            try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(temp))) {
                write(out, restaurants);
            }
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static void writeRestaurant(DataOutputStream out, Restaurant restaurant) throws IOException {
        out.writeUTF(restaurant.getRestaurantId());
        out.writeUTF(restaurant.getRestaurantName());
        out.writeUTF(restaurant.getLocationId());
        out.writeUTF(restaurant.getContactNumber());
        out.writeBoolean(restaurant.isOpen());

        // Save the full menu, including unavailable and sold-out items.
        List<MenuItem> menu = restaurant.getMenu();
        out.writeInt(menu.size());
        for (MenuItem item : menu) {
            out.writeUTF(item.getId());
            out.writeUTF(item.getName());
            out.writeUTF(item.getPrice().toString());
            out.writeInt(item.getWeightInGrams());
            out.writeInt(item.getStockQuantity());
            out.writeBoolean(item.isAvailable());
        }
    }

    public static void write(DataOutputStream out, List<Restaurant> restaurants) throws IOException {
        out.writeUTF(FORMAT);
        out.writeInt(restaurants.size());
        Set<String> ids = new HashSet<>();
        for (Restaurant restaurant : restaurants) {
            if (!ids.add(restaurant.getRestaurantId())) throw new IOException("Duplicate restaurant ID.");
            writeRestaurant(out, restaurant);
        }
    }

    public static List<Restaurant> load(Path file) throws IOException {
        try (DataInputStream in = new DataInputStream(Files.newInputStream(file))) {
            List<Restaurant> restaurants = read(in);
            if (in.read() != -1) throw new IOException("Unexpected data after restaurants.");
            return restaurants;
        }
    }

    public static List<Restaurant> read(DataInputStream in) throws IOException {
        List<Restaurant> restaurants = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        try {
            if (!FORMAT.equals(in.readUTF())) throw new IOException("Unsupported restaurant file.");
            int count = in.readInt();
            if (count < 0) throw new IOException("Invalid restaurant count.");
            for (int i = 0; i < count; i++) {
                Restaurant restaurant = readRestaurant(in);
                if (!ids.add(restaurant.getRestaurantId())) throw new IOException("Duplicate restaurant ID.");
                restaurants.add(restaurant);
            }
            return restaurants;
        } catch (IllegalArgumentException | EOFException error) {
            throw new IOException("Damaged restaurant file.", error);
        }
    }

    private static Restaurant readRestaurant(DataInputStream in) throws IOException {
        // Read fields in the same order used by writeRestaurant.
        String restaurantId = in.readUTF();
        String restaurantName = in.readUTF();
        String location = in.readUTF();
        String contact = in.readUTF();
        boolean open = in.readBoolean();
        Restaurant restaurant = new Restaurant(restaurantId, restaurantName, location, contact, open);
        int menuSize = in.readInt();
        if (menuSize < 0) throw new IOException("Invalid menu size.");
        for (int i = 0; i < menuSize; i++) {
            String id = in.readUTF();
            String name = in.readUTF();
            BigDecimal price = new BigDecimal(in.readUTF());
            int grams = in.readInt();
            int stock = in.readInt();
            boolean available = in.readBoolean();
            restaurant.addMenuItem(new MenuItem(id, name, price, grams, stock, available));
        }
        return restaurant;
    }
}
