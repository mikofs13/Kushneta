package et.kushneta.ui;

import et.kushneta.model.*;
import et.kushneta.service.PricingService;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import static et.kushneta.ui.Ui.*;

class DriverView {
    private final KushnetaApp app;
    private final Driver driver;

    DriverView(KushnetaApp app, Driver driver) {
        this.app = app;
        this.driver = driver;
    }

    void open() {
        app.tab("My delivery", this::show);
    }

    private void show() {
        String vehicle = driver.hasVehicle() ? driver.getVehicle().getRegistrationNumber() : "No vehicle";
        VBox status = panel(heading(driver.isOnDuty() ? "On duty" : "Off duty"),
                note("Location: " + driver.getCurrentLocationId() + "  •  " + vehicle));
        if (!driver.isBusy() || !driver.isOnDuty()) {
            status.getChildren().add(button(driver.isOnDuty() ? "Go off duty" : "Go on duty", () -> {
                app.auth.setDuty(driver, !driver.isOnDuty());
                show();
            }));
        }
        var assignments = app.orders.getDriverAssignments(driver);
        if (assignments.isEmpty()) {
            app.page(status, panel(heading("No current delivery"), note("New assignments appear here when you sign in.")));
            return;
        }
        Order order = assignments.getFirst();
        String id = order.getOrderId();
        Restaurant cafe = app.orders.restaurantFor(driver, id);
        VBox trip = panel(heading(order.getPickupLocationId() + " to " + order.getDestinationId()),
                note(status(order) + "  •  " + orderNumber(order)));
        if (cafe != null) trip.getChildren().add(new Label(cafe.getRestaurantName() + "  •  " + cafe.getContactNumber()));
        for (OrderLine line : order.getOrderLines()) {
            trip.getChildren().add(new Label(line.getQuantity() + " × " + line.getItemName()));
        }
        var route = order.getDeliveryRoute();
        trip.getChildren().add(note("Delivery route: " + route + "  •  " +
                PricingService.estimateMinutes(route.getTotalMetres()) + " min"));
        app.page(status, trip);
        if (!driver.isOnDuty()) return;
        switch (order.getStatus()) {
            case ASSIGNED -> {
                var pickup = app.orders.pickupRoute(driver, id);
                if (pickup.isEmpty()) {
                    trip.getChildren().add(note("Pickup route closed. Contact the dispatcher."));
                    return;
                }
                trip.getChildren().addAll(note("Pickup route: " + pickup.get()),
                        primary("Confirm pickup", () -> { app.orders.pickUp(driver, id); show(); }));
            }
            case PICKED_UP -> trip.getChildren().add(primary("Start delivery", () -> {
                app.orders.startTransit(driver, id);
                show();
            }));
            case IN_TRANSIT -> {
                ProgressBar bar = new ProgressBar();
                bar.setMaxWidth(Double.MAX_VALUE);
                Label progress = new Label();
                trip.getChildren().addAll(bar, progress, primary("Confirm delivery", () -> {
                    app.orders.completeDelivery(driver, id);
                    show();
                }));
                app.updateProgress(() -> {
                    int percent = app.orders.deliveryProgress(driver, id);
                    bar.setProgress(percent / 100.0);
                    progress.setText(percent == 100 ? "Awaiting driver confirmation" : percent + "% of estimated travel time");
                });
            }
            default -> { }
        }
    }
}
