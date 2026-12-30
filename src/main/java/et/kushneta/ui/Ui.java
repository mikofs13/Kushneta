package et.kushneta.ui;

import et.kushneta.model.Order;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.function.Function;

// Small helpers for controls shared by the screens.
class Ui {
    static String orderNumber(Order order) {
        String id = order.getOrderId();
        return id.substring(0, Math.min(12, id.length()));
    }

    static String status(Order order) {
        return switch (order.getStatus()) {
            case PENDING -> "Waiting for a driver";
            case ASSIGNED -> "Driver assigned";
            case PICKED_UP -> "Picked up";
            case IN_TRANSIT -> "On the way";
            case DELIVERED -> "Delivered";
        };
    }

    static Label heading(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("heading");
        return label;
    }

    static Label note(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.getStyleClass().add("note");
        return label;
    }

    static HBox row(Node... children) {
        HBox box = new HBox(10, children);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    static VBox panel(Node... children) {
        VBox box = new VBox(12, children);
        box.getStyleClass().add("panel");
        box.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    static VBox field(String label, Control input) {
        return new VBox(5, new Label(label), input);
    }

    static Button button(String text, Runnable action) {
        Button button = new Button(text);
        button.setOnAction(event -> {
            try {
                action.run();
            } catch (UncheckedIOException error) {
                new Alert(Alert.AlertType.ERROR, error.getMessage()).showAndWait();
                Platform.exit();
            } catch (NumberFormatException error) {
                warning("Check the numbers you entered.");
            } catch (IllegalStateException | IllegalArgumentException | SecurityException error) {
                warning(error.getMessage());
            }
        });
        return button;
    }

    static Button primary(String text, Runnable action) {
        Button button = button(text, action);
        button.getStyleClass().add("primary");
        return button;
    }

    static void warning(String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING, message);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    static <T> ComboBox<T> choices(List<T> items, Function<T, String> display) {
        ComboBox<T> box = new ComboBox<>();
        box.setConverter(new javafx.util.StringConverter<>() {
            public String toString(T item) { return item == null ? "" : display.apply(item); }
            public T fromString(String text) { return null; }
        });
        box.getItems().addAll(items);
        box.setMaxWidth(Double.MAX_VALUE);
        box.getSelectionModel().selectFirst();
        return box;
    }

    static ComboBox<String> choices(List<String> items) {
        return choices(items, name -> name);
    }

    static String required(TextField input, String label) {
        String value = input.getText().strip();
        if (value.isEmpty()) throw new IllegalArgumentException("Enter " + label + ".");
        return value;
    }
}
