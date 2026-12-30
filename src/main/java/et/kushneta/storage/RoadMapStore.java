package et.kushneta.storage;

import et.kushneta.routing.Road;
import et.kushneta.routing.RoadGraph;
import java.io.*;
import java.nio.file.*;
import java.util.List;

public class RoadMapStore {
    private static final String FORMAT = "Kushneta-map-v1";

    public static void save(RoadGraph map, Path file) throws IOException {
        Path temp = Files.createTempFile(file.toAbsolutePath().getParent(), "roads-", ".tmp");
        try {
            try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(temp))) {
                write(out, map);
            }
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    public static void write(DataOutputStream out, RoadGraph map) throws IOException {
        out.writeUTF(FORMAT);
        List<String> locations = map.getLocations();
        out.writeInt(locations.size());
        for (String location : locations) out.writeUTF(location);
        for (String from : locations) {
            for (Road road : map.getRoadsFrom(from)) {
                // Each two-way road appears twice. Save it only once.
                if (from.compareTo(road.getDestination()) >= 0) continue;
                out.writeBoolean(true);
                out.writeUTF(from);
                out.writeUTF(road.getDestination());
                out.writeInt(road.getMetres());
                out.writeBoolean(road.isOpen());
            }
        }
        out.writeBoolean(false); // End of roads.
    }

    public static RoadGraph load(Path file) throws IOException {
        try (DataInputStream in = new DataInputStream(Files.newInputStream(file))) {
            RoadGraph map = read(in);
            if (in.read() != -1) throw new IOException("Unexpected data after roads.");
            return map;
        }
    }

    public static RoadGraph read(DataInputStream in) throws IOException {
        RoadGraph map = new RoadGraph();
        try {
            if (!FORMAT.equals(in.readUTF())) throw new IOException("Unsupported map file.");
            int count = in.readInt();
            if (count < 0) throw new IOException("Invalid location count.");
            for (int i = 0; i < count; i++) {
                String location = in.readUTF();
                if (map.hasLocation(location)) throw new IOException("Duplicate location.");
                map.addLocation(location);
            }
            while (in.readBoolean()) {
                String from = in.readUTF();
                String to = in.readUTF();
                map.addRoad(from, to, in.readInt());
                if (!in.readBoolean()) map.setRoadOpen(from, to, false);
            }
            return map;
        } catch (IllegalArgumentException | EOFException error) {
            throw new IOException("Damaged road map.", error);
        }
    }
}
