# Kushneta Deliveries

## Run the desktop app

Open this folder in IntelliJ, select JDK 25 and reload the Maven project. Run
[`Launcher.java`](src/main/java/et/kushneta/app/Launcher.java) without program arguments.
With Maven on your path you can also run `mvn javafx:run`. The first build needs
internet access to download JavaFX. The app uses local files after setup.

## Try one delivery

1. Create the dispatcher on first launch or sign in with your existing dispatcher.
2. In **Restaurants**, add a cafe in Bole and a burger priced at 300 ETB, weighing 400 g, with 10 in stock.
3. In **Drivers**, create a driver in Bole and assign a bicycle with a unique registration number.
4. Sign out. Sign in as the driver, choose **Go on duty**, then sign out again.
5. Choose **Create customer account**. Add two burgers, choose Lebu and standard delivery, and review the order. With the starter roads open, the total is 660 ETB. Choose **Place order**.
6. Sign in as the dispatcher. In **Orders**, compare nearest driver and lowest cost, then confirm the assignment.
7. Sign in as the driver. Confirm pickup, start delivery and confirm delivery on arrival.
8. Check **My orders** as the customer and **Reports** as the dispatcher.

## Project files

- `ui/KushnetaApp.java` opens the window and handles login and navigation.
- The other view classes build forms with JavaFX controls. `src/main/resources/kushneta.css` sets colors and spacing.
- `Main.java` still runs the console exercises. Try the argument `autosave` for a temporary restart demonstration.

The desktop app and the account console share the user's `.kushneta` folder.
Run one at a time. The starter map uses fictional distances. A trip uses real elapsed
time and keeps progressing after logout. The driver confirms delivery manually.
