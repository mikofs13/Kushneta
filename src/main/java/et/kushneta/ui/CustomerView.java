package et.kushneta.ui;

import et.kushneta.model.*;
import et.kushneta.model.MenuItem;
import et.kushneta.service.OrderService;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.List;
import static et.kushneta.ui.Ui.*;

class CustomerView {
    private final KushnetaApp app;
    private final Customer customer;
    private Cart cart;
    private final VBox menu = new VBox(10);
    private final VBox basket = new VBox(10);
    private final ComboBox<Restaurant> restaurants;
    private final ComboBox<String> destination;
    private final ComboBox<DeliveryType> type;

    CustomerView(KushnetaApp app, Customer customer) {
        this.app = app;
        this.customer = customer;
        restaurants = choices(app.orders.restaurants(customer),
                r -> r.getRestaurantName() + "  /  " + r.getLocationId());
        destination = choices(app.orders.locations());
        type = choices(List.of(DeliveryType.STANDARD, DeliveryType.EXPRESS),
                t -> t == DeliveryType.STANDARD ? "Standard" : "Express");
    }

    void open() {
        restaurants.setOnAction(e -> selectRestaurant());
        selectRestaurant();
        app.tab("Order food", this::shop);
        app.tab("My orders", this::history);
    }

    private void selectRestaurant() {
        if (restaurants.getValue() == null) return;
        cart = new Cart(restaurants.getValue());
        for (String location : app.orders.locations()) {
            if (!location.equals(cart.getRestaurant().getLocationId())) {
                destination.setValue(location);
                break;
            }
        }
        refresh();
    }

    private void shop() {
        if (cart == null) {
            app.page(panel(heading("No restaurants open"), note("Please check again later.")));
            return;
        }
        VBox left = panel(heading("Menu"), field("Restaurant", restaurants), menu);
        VBox right = panel(heading("Your cart"), basket);
        left.setPrefWidth(460);
        right.setPrefWidth(360);
        HBox columns = row(left, right);
        columns.setAlignment(javafx.geometry.Pos.TOP_LEFT);
        app.page(columns);
    }

    private void refresh() {
        menu.getChildren().clear();
        for (MenuItem item : cart.getRestaurant().getAvailableItems()) {
            VBox details = new VBox(3, new Label(item.getName()), note(item.getPrice() + " ETB  •  " +
                    item.getWeightInGrams() + " g  •  " + item.getStockQuantity() + " left"));
            HBox.setHgrow(details, Priority.ALWAYS);
            menu.getChildren().add(row(details, button("Add", () -> {
                cart.addItem(item.getId(), 1);
                refresh();
            })));
        }
        if (menu.getChildren().isEmpty()) menu.getChildren().add(note("No items available."));
        restaurants.setDisable(!cart.isEmpty());
        basket.getChildren().clear();
        if (cart.isEmpty()) {
            basket.getChildren().add(note("Add a menu item to get started."));
            return;
        }
        for (OrderLine line : cart.createOrderLines()) {
            String id = line.getItemId();
            basket.getChildren().add(row(button("−", () -> {
                if (line.getQuantity() == 1) cart.removeItem(id);
                else cart.updateQuantity(id, line.getQuantity() - 1);
                refresh();
            }), new Label(String.valueOf(line.getQuantity())), button("+", () -> {
                cart.addItem(id, 1);
                refresh();
            }), note(line.getItemName() + "  •  " + line.calculateSubTotal() + " ETB")));
        }
        basket.getChildren().addAll(new Separator(), new Label("Food subtotal: " + cart.calculateSubtotal() + " ETB"),
                field("Deliver to", destination), field("Delivery type", type),
                row(primary("Review order", () -> review(destination.getValue(), type.getValue())),
                        button("Clear cart", () -> { cart.clear(); refresh(); })));
    }

    private void review(String destination, DeliveryType type) {
        OrderService.Quote quote = app.orders.quote(customer, cart, destination, type);
        Alert dialog = new Alert(Alert.AlertType.CONFIRMATION);
        dialog.setTitle("Review order");
        dialog.setHeaderText(cart.getRestaurant().getRestaurantName() + " to " + destination);
        StringBuilder receipt = new StringBuilder();
        for (OrderLine line : quote.getLines()) {
            receipt.append(line.getQuantity()).append(" × ").append(line.getItemName())
                    .append("   ").append(line.calculateSubTotal()).append(" ETB\n");
        }
        dialog.setContentText(receipt + "\n" + type + " delivery: " + quote.getDeliveryFee()
                + " ETB\nTotal: " + quote.getTotalPrice() + " ETB\n\n" + quote.getRoute()
                + "\nEstimated travel: " + quote.getEstimatedMinutes() + " min");
        ButtonType place = new ButtonType("Place order");
        dialog.getButtonTypes().setAll(place, ButtonType.CANCEL);
        if (dialog.showAndWait().orElse(ButtonType.CANCEL) == place) {
            app.orders.placeOrder(customer, quote);
            refresh();
            new Alert(Alert.AlertType.INFORMATION, "Order placed. See My orders for updates.").showAndWait();
        }
    }

    private void history() {
        VBox list = new VBox(12);
        for (Order order : app.orders.getCustomerHistory(customer).reversed()) {
            Restaurant cafe = app.orders.restaurantFor(customer, order.getOrderId());
            String name = cafe == null ? order.getPickupLocationId() : cafe.getRestaurantName();
            VBox receipt = panel(heading(name + " to " + order.getDestinationId()),
                    note(status(order) + "  •  " + order.getDeliveryType() + "  •  " + orderNumber(order)));
            for (OrderLine line : order.getOrderLines()) {
                receipt.getChildren().add(new Label(line.getQuantity() + " × " + line.getItemName()
                        + "   " + line.calculateSubTotal() + " ETB"));
            }
            receipt.getChildren().add(new Label("Delivery: " + order.getDeliveryFee() +
                    " ETB     Total: " + order.calculateTotalPrice() + " ETB"));
            list.getChildren().add(receipt);
        }
        if (list.getChildren().isEmpty()) list.getChildren().add(note("No orders yet."));
        app.page(heading("My orders"), list);
    }
}
