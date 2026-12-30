package et.kushneta.ui;

import et.kushneta.app.Launcher;
import et.kushneta.model.*;
import et.kushneta.service.*;
import javafx.animation.*;
import javafx.application.Application;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.util.Duration;
import java.io.IOException;
import java.nio.file.*;
import java.util.Arrays;
import static et.kushneta.ui.Ui.*;

public class KushnetaApp extends Application {
    AuthService auth;
    OrderService orders;
    private final BorderPane window = new BorderPane();
    private final Timeline timer = new Timeline();
    private HBox navigation;

    @Override
    public void start(Stage stage) throws IOException {
        Path folder = Path.of(System.getProperty("user.home"), ".kushneta");
        try {
            auth = new AuthService(folder);
        } catch (IOException error) {
            if (!Files.exists(folder.resolve("accounts.bak"))) {
                warning("Cannot open your saved project. " + error.getMessage());
                return;
            }
            Alert recover = new Alert(Alert.AlertType.CONFIRMATION,
                    "Cannot open the saved project. Restore the previous backup? The original file will be kept.");
            if (recover.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
            AuthService.restoreBackup(folder);
            auth = new AuthService(folder);
        }
        orders = new OrderService(auth, Launcher.starterMap());
        Scene scene = new Scene(window, 980, 660);
        scene.getStylesheets().add(getClass().getResource("/kushneta.css").toExternalForm());
        stage.setTitle("Kushneta Deliveries");
        stage.setMinWidth(840);
        stage.setMinHeight(560);
        stage.setScene(scene);
        login(false);
        stage.show();
    }

    private void login(boolean register) {
        timer.stop();
        timer.getKeyFrames().clear();
        navigation = null;
        window.setTop(null);
        boolean setup = auth.needsSetup();
        boolean create = setup || register;
        String title = setup ? "Create dispatcher account" : register ? "Register as a customer" : "Sign in";
        TextField name = new TextField();
        TextField username = new TextField();
        PasswordField password = new PasswordField();
        VBox form = panel(heading("Kushneta Deliveries"), note(setup
                ? "First use • Set up the dispatcher who manages deliveries." : title));
        form.setMaxSize(370, Region.USE_PREF_SIZE);
        if (create) form.getChildren().add(field("Full name", name));
        Button submit = primary(title, () -> {
            char[] secret = password.getText().toCharArray();
            try {
                String id = required(username, "a username");
                if (setup) auth.setupDispatcher(id, required(name, "your name"), secret);
                if (register) auth.registerCustomer(id, required(name, "your name"), secret);
                dashboard(auth.login(id, secret));
            } finally {
                Arrays.fill(secret, '\0');
                password.clear();
            }
        });
        submit.setMaxWidth(Double.MAX_VALUE);
        submit.setDefaultButton(true);
        form.getChildren().addAll(field("Username", username), field("Password", password), submit);
        if (!setup) {
            Button change = button(register ? "Back to sign in" : "Create customer account", () -> login(!register));
            change.setMaxWidth(Double.MAX_VALUE);
            form.getChildren().add(change);
        }
        window.setCenter(new StackPane(form));
    }

    private void dashboard(User user) {
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        HBox header = row(heading("Kushneta Deliveries"), space,
                new Label(user.getDisplayName() + "  /  " + user.getRole()), button("Sign out", () -> {
                    auth.logout();
                    login(false);
                }));
        navigation = row();
        VBox top = new VBox(14, header, navigation);
        top.getStyleClass().add("header");
        window.setTop(top);
        if (user instanceof Customer customer) new CustomerView(this, customer).open();
        if (user instanceof Dispatcher dispatcher) new DispatcherView(this, dispatcher).open();
        if (user instanceof Driver driver) new DriverView(this, driver).open();
    }

    void tab(String name, Runnable show) {
        int index = navigation.getChildren().size();
        Button tab = button(name, () -> {
            for (Node item : navigation.getChildren()) item.getStyleClass().remove("primary");
            navigation.getChildren().get(index).getStyleClass().add("primary");
            show.run();
        });
        navigation.getChildren().add(tab);
        if (index == 0) tab.fire();
    }

    void page(Node... content) {
        timer.stop();
        timer.getKeyFrames().clear();
        VBox body = new VBox(16, content);
        body.getStyleClass().add("body");
        ScrollPane scroll = new ScrollPane(body);
        scroll.setFitToWidth(true);
        window.setCenter(scroll);
    }

    void updateProgress(Runnable update) {
        update.run();
        timer.getKeyFrames().setAll(new KeyFrame(Duration.seconds(1), event -> update.run()));
        timer.setCycleCount(Animation.INDEFINITE);
        timer.play();
    }

    @Override
    public void stop() {
        timer.stop();
        if (auth != null) {
            try { auth.close(); }
            catch (IOException error) { warning("Could not save changes. " + error.getMessage()); }
        }
    }
}
