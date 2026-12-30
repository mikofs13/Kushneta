package et.kushneta.routing;

// One direction of travel from a location to a neighbour.
public class Road {
    private final String destination;
    private final int metres;
    private boolean open = true;

    Road(String destination, int metres) {
        if (metres < 0) {
            throw new IllegalArgumentException("Road distance cannot be negative.");
        }
        this.destination = destination;
        this.metres = metres;
    }

    public String getDestination() {
        return destination;
    }

    public int getMetres() {
        return metres;
    }

    public boolean isOpen() {
        return open;
    }

    void setOpen(boolean open) {
        this.open = open;
    }
}
