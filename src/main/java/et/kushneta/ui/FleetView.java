package et.kushneta.ui;

import et.kushneta.model.*;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import java.util.List;
import java.util.UUID;
import static et.kushneta.ui.Ui.*;

class FleetView {
    private final KushnetaApp app;
    private final Dispatcher dispatcher;

    FleetView(KushnetaApp app, Dispatcher dispatcher) {
        this.app = app;
        this.dispatcher = dispatcher;
    }

    void show() {
        TextField name = new TextField();
        TextField username = new TextField();
        PasswordField password = new PasswordField();
        var location = choices(app.orders.locations());
        VBox form = panel(heading("New driver"), row(field("Full name", name), field("Username", username),
                field("Password", password), field("Location", location)), primary("Create driver", () -> {
            app.auth.createDriver(username.getText(), name.getText().strip(), password.getText().toCharArray(), location.getValue());
            show();
        }));
        VBox drivers = panel(heading("Drivers"), note("Drivers sign in to go on duty."));
        for (Driver driver : app.auth.drivers()) {
            String status = driver.isBusy() ? "Delivering" : driver.isOnDuty() ? "On duty" : "Off duty";
            drivers.getChildren().addAll(new Separator(), new Label(driver.getDisplayName() + " ("
                    + driver.getUserName() + ")  •  " + driver.getCurrentLocationId() + "  •  " + status));
            if (driver.hasVehicle()) {
                Vehicle vehicle = driver.getVehicle();
                drivers.getChildren().add(note(vehicle.getClass().getSimpleName() + "  •  "
                        + vehicle.getRegistrationNumber() + "  •  " + vehicle.getCapacityGrams() + " g capacity"));
                if (!driver.isBusy()) drivers.getChildren().add(row(
                        button(vehicle.isAvailable() ? "Disable vehicle" : "Enable vehicle", () -> {
                            if (vehicle.isAvailable()) vehicle.disable();
                            else vehicle.enable();
                            save();
                        }), button("Unlink vehicle", () -> {
                            driver.removeVehicle();
                            save();
                        })));
            } else {
                var kind = choices(List.of("Bicycle", "Motorcycle", "Car"));
                TextField plate = new TextField();
                plate.setPromptText("Registration number");
                drivers.getChildren().add(row(kind, plate, button("Assign vehicle", () -> {
                    String registration = required(plate, "a registration number");
                    for (Driver other : app.auth.drivers()) {
                        if (other.hasVehicle() && other.getVehicle().getRegistrationNumber().equalsIgnoreCase(registration)) {
                            throw new IllegalArgumentException("That vehicle is already assigned.");
                        }
                    }
                    String id = UUID.randomUUID().toString();
                    Vehicle vehicle = switch (kind.getValue()) {
                        case "Bicycle" -> new Bicycle(id, registration);
                        case "Motorcycle" -> new Motorcycle(id, registration);
                        default -> new Car(id, registration);
                    };
                    driver.assignVehicle(vehicle);
                    save();
                })));
            }
        }
        app.page(form, drivers);
    }

    private void save() {
        app.auth.saveDispatcherChanges(dispatcher);
        show();
    }
}
