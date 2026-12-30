package et.kushneta.ui;

import et.kushneta.model.*;
import et.kushneta.model.MenuItem;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import java.math.BigDecimal;
import java.util.UUID;
import static et.kushneta.ui.Ui.*;

class CatalogView {
    private final KushnetaApp app;
    private final Dispatcher dispatcher;

    CatalogView(KushnetaApp app, Dispatcher dispatcher) {
        this.app = app;
        this.dispatcher = dispatcher;
    }

    void show() {
        TextField name = new TextField();
        TextField phone = new TextField();
        var location = choices(app.orders.locations());
        VBox create = panel(heading("Add restaurant"), row(field("Name", name), field("Location", location),
                field("Phone", phone)), primary("Add restaurant", () -> {
            Restaurant cafe = new Restaurant(UUID.randomUUID().toString(), name.getText().strip(),
                    location.getValue(), phone.getText().strip(), true);
            app.orders.addRestaurant(dispatcher, cafe);
            menu(cafe);
        }));
        VBox list = panel(heading("Restaurants"));
        for (Restaurant cafe : app.orders.restaurants(dispatcher)) {
            list.getChildren().add(row(button("Manage menu", () -> menu(cafe)),
                    new Label(cafe.getRestaurantName() + "  •  " + cafe.getLocationId() + "  •  "
                            + (cafe.isOpen() ? "Open" : "Closed"))));
        }
        if (list.getChildren().size() == 1) list.getChildren().add(note("Add your first restaurant below."));
        app.page(list, create);
    }

    private void menu(Restaurant cafe) {
        VBox list = panel(heading(cafe.getRestaurantName()), row(button("All restaurants", this::show),
                button(cafe.isOpen() ? "Close restaurant" : "Open restaurant", () -> {
                    if (cafe.isOpen()) cafe.closeRestaurant();
                    else cafe.openRestaurant();
                    save(cafe);
                })));
        for (MenuItem item : cafe.getMenu()) {
            TextField price = new TextField(item.getPrice().toString());
            TextField extra = new TextField("0");
            price.setPrefColumnCount(7);
            extra.setPrefColumnCount(5);
            CheckBox enabled = new CheckBox("Available");
            enabled.setSelected(item.isAvailable());
            list.getChildren().addAll(new Separator(), new Label(item.getName() + "  •  " + item.getWeightInGrams()
                    + " g  •  Stock: " + item.getStockQuantity()), row(field("Price (ETB)", price),
                    field("Add stock", extra), enabled, button("Save changes", () -> {
                int count = Integer.parseInt(extra.getText().strip());
                if (count < 0 || count > Integer.MAX_VALUE - item.getStockQuantity()) {
                    throw new IllegalArgumentException("Enter a valid restock quantity.");
                }
                item.updatePrice(new BigDecimal(price.getText().strip()));
                if (count > 0) item.restock(count);
                item.setAvailable(enabled.isSelected());
                save(cafe);
            })));
        }
        TextField name = new TextField();
        TextField price = new TextField();
        TextField weight = new TextField();
        TextField stock = new TextField();
        for (TextField input : new TextField[]{price, weight, stock}) input.setPrefColumnCount(8);
        VBox create = panel(heading("New menu item"), row(field("Item name", name), field("Price (ETB)", price),
                field("Weight (g)", weight), field("Stock", stock)), primary("Add item", () -> {
            MenuItem item = new MenuItem(UUID.randomUUID().toString(), name.getText().strip(),
                    new BigDecimal(price.getText().strip()), Integer.parseInt(weight.getText().strip()),
                    Integer.parseInt(stock.getText().strip()), true);
            cafe.addMenuItem(item);
            save(cafe);
        }));
        app.page(create, list);
    }

    private void save(Restaurant cafe) {
        app.auth.saveDispatcherChanges(dispatcher);
        menu(cafe);
    }
}
