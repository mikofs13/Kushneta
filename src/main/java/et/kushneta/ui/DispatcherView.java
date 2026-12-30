package et.kushneta.ui;

import et.kushneta.dispatch.*;
import et.kushneta.model.*;
import et.kushneta.service.DeliveryReport;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.time.LocalDate;
import java.util.List;
import static et.kushneta.ui.Ui.*;

class DispatcherView {
    private final KushnetaApp app;
    private final Dispatcher dispatcher;

    DispatcherView(KushnetaApp app, Dispatcher dispatcher) {
        this.app = app;
        this.dispatcher = dispatcher;
    }

    void open() {
        app.tab("Orders", this::orders);
        app.tab("Restaurants", new CatalogView(app, dispatcher)::show);
        app.tab("Drivers", new FleetView(app, dispatcher)::show);
        app.tab("Roads", this::roads);
        app.tab("Reports", this::reports);
    }

    private void orders() {
        VBox pending = panel(heading("Pending orders"));
        List<Order> waiting = app.orders.getPendingOrders(dispatcher);
        if (waiting.isEmpty()) {
            pending.getChildren().add(note("No orders waiting. Manage menus in Restaurants and vehicles in Drivers."));
        } else {
            var choice = choices(waiting, o -> o.getDeliveryType() + "  •  " + o.getPickupLocationId()
                    + " to " + o.getDestinationId() + "  •  " + orderNumber(o));
            var strategy = choices(List.of("Nearest driver", "Lowest cost"));
            VBox result = new VBox(10);
            Runnable update = () -> recommend(choice.getValue(), strategy.getValue(), result);
            choice.setOnAction(e -> update.run());
            strategy.setOnAction(e -> update.run());
            pending.getChildren().addAll(field("Order", choice), field("Choose a driver by", strategy), result);
            update.run();
        }
        VBox active = panel(heading("Active deliveries"));
        var trips = app.orders.getActiveDeliveries(dispatcher);
        if (trips.isEmpty()) active.getChildren().add(note("No active deliveries."));
        app.page(pending, active);
        if (!trips.isEmpty()) app.updateProgress(() -> {
            active.getChildren().clear();
            active.getChildren().add(heading("Active deliveries"));
            for (Order order : trips) {
                String name = app.auth.drivers().stream().filter(d -> d.getUserId().equals(order.getDriverId()))
                        .findFirst().orElseThrow().getDisplayName();
                int percent = app.orders.deliveryProgress(dispatcher, order.getOrderId());
                active.getChildren().add(new Label(name + "  •  " + order.getPickupLocationId() + " to "
                        + order.getDestinationId() + "  •  " + status(order) + "  •  " + percent + "%"));
            }
        });
    }

    private void recommend(Order order, String strategy, VBox result) {
        result.getChildren().clear();
        AssignmentStrategy rule = strategy.equals("Nearest driver") ? new NearestDriver() : new LowestCost();
        Recommendation recommendation = app.orders.recommend(dispatcher, order.getOrderId(), rule);
        result.getChildren().add(note("Order weight: " + order.calculateTotalWeight() + " g"));
        if (recommendation.best().isPresent()) {
            Driver best = recommendation.best().get().driver();
            for (Candidate c : recommendation.ranked()) {
                result.getChildren().add(note(c.driver().getDisplayName() + "  •  Pickup " + c.pickupMetres()
                        + " m  •  Capacity " + c.capacityGrams() + " g  •  Trip cost " + c.cost() + " ETB"));
            }
            result.getChildren().add(primary("Assign to " + best.getDisplayName(), () -> {
                app.orders.assignDriver(dispatcher, order.getOrderId(), best);
                orders();
            }));
        } else {
            result.getChildren().add(new Label("No eligible driver. Order stays pending."));
        }
        for (String reason : recommendation.reasons()) result.getChildren().add(note(reason));
    }

    private void roads() {
        VBox list = panel(heading("Roads"), note("Changes apply to both directions."));
        for (String from : app.orders.locations()) {
            for (var road : app.orders.roadsFrom(dispatcher, from)) {
                String to = road.getDestination();
                if (from.compareTo(to) >= 0) continue;
                list.getChildren().add(row(button(road.isOpen() ? "Close road" : "Open road", () -> {
                    app.orders.setRoadOpen(dispatcher, from, to, !road.isOpen());
                    roads();
                }), new Label(from + " to " + to + "  •  " + road.getMetres() + " m")));
            }
        }
        app.page(list);
    }

    private void reports() {
        DatePicker from = new DatePicker(LocalDate.now());
        DatePicker to = new DatePicker(LocalDate.now());
        from.setEditable(false);
        to.setEditable(false);
        VBox details = new VBox(12);
        Runnable update = () -> {
            DeliveryReport report = app.orders.report(dispatcher, from.getValue(), to.getValue());
            details.getChildren().setAll(new Label("Completed: " + report.completed() + "     Active now: " + report.activeNow()),
                    new Label("Delivery fees: " + report.deliveryFees() + " ETB     Food sales: " + report.foodSales() + " ETB"),
                    new Separator(), heading("Driver workload"));
            for (var driver : report.drivers()) {
                details.getChildren().add(note(driver.name() + "  •  " + driver.completed()
                        + " completed  •  " + driver.activeNow() + " active now"));
            }
        };
        update.run();
        app.page(panel(heading("Delivery report"), row(new Label("From"), from, new Label("To"), to,
                primary("Show report", update)), details));
    }
}
