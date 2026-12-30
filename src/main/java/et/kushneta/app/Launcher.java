package et.kushneta.app;

import et.kushneta.ui.KushnetaApp;
import et.kushneta.routing.RoadGraph;
import javafx.application.Application;

// Run this class in IntelliJ. Main still contains the console exercises.
public class Launcher {
    public static RoadGraph starterMap() {
        return Main.createDemoMap();
    }

    public static void main(String[] args) {
        Application.launch(KushnetaApp.class, args);
    }
}
