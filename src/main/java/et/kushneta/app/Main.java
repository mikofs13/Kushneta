package et.kushneta.app;

import et.kushneta.dispatch.*;
import et.kushneta.simulation.DeliverySimulator;
import et.kushneta.storage.RoadMapStore;
import et.kushneta.storage.RestaurantStore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import et.kushneta.model.*;
import et.kushneta.routing.DijkstraRouter;
import et.kushneta.routing.RoadGraph;
import et.kushneta.routing.Route;
import et.kushneta.service.OrderService;
import et.kushneta.service.DeliveryReport;
import java.time.LocalDate;
import et.kushneta.service.PricingService;
import et.kushneta.service.AuthService;

import java.math.BigDecimal;
import java.util.List;

public class Main {

    public static void testMenuItem(){
        MenuItem burger = new MenuItem("M0001", "Burger", new BigDecimal("25.1"), 400, 20,true);
        System.out.println("Name: " + burger.getName());
        System.out.println("ID: " + burger.getId());
        System.out.println("Available: " + burger.isAvailable());

        burger.restock(5);
        System.out.println(burger.getStockQuantity());
        System.out.println("Can I order " + 24  + " burgers? " +burger.isOrderable(24));
        burger.reduceStock(10);
        System.out.println(burger.getStockQuantity());

    }

    public static void testOrderLine(){
        MenuItem burger = new MenuItem("M0001", "Burger", new BigDecimal("25.1"), 400, 20,true);
        System.out.println("Name: " + burger.getName());

        OrderLine o1 = new OrderLine(burger, 5);
        System.out.println("Total price is " + o1.calculateSubTotal());
        System.out.println("Total weight is " + o1.calculateTotalWeight());

        MenuItem b2 = new MenuItem("MOO2", "Burger", BigDecimal.valueOf(25.1), 400, 5, true);
        OrderLine o2 = new OrderLine(b2, 2);

        System.out.println("Updating burger price");
        b2.updatePrice(BigDecimal.valueOf(30));
        System.out.println("Current Burget price: " + b2.getPrice());

        System.out.println("Original order subtotal: " + o2.calculateSubTotal());

        OrderLine o3 = new OrderLine(b2, 2);
        System.out.println("New Order subtotal: " + o3.calculateSubTotal());


    }

    public static void testRestaurant(){
        Restaurant r1 = new Restaurant("ROO1", "Nuna Cafe","Bole", "0912345678",  true);
        System.out.println("Restaurant is open? " + r1.isOpen());
        System.out.println(r1.getRestaurantName() + " have " + r1.getMenu().size() + " items ");
        System.out.println("Addiing pizza");
        MenuItem p1 = new MenuItem("P001", "Pizza", BigDecimal.valueOf(1200), 800, 30, true);

        r1.addMenuItem(p1);
        System.out.println("Pizza Added \n");
        System.out.println("Adding Juice....");
        MenuItem j1 = new MenuItem("J001", "Avocado Juice", BigDecimal.valueOf(400), 400, 12, true);
        r1.addMenuItem(j1);
        System.out.println("Juice Added");

        for(MenuItem item: r1.getAvailableItems()){
            System.out.println("Name: " + item.getName());
            System.out.println("Price: " + item.getPrice());
            System.out.println("Weight: " + item.getWeightInGrams());
            System.out.println("Stock amount: " + item.getStockQuantity());
            System.out.println("Is available: " + item.isOrderable(2));
        }
        System.out.println("\n");


        MenuItem pizza = r1.findMenuItem("P001");
        System.out.println(pizza.getName());
        r1.closeRestaurant();

        for(MenuItem item: r1.getAvailableItems()){
            System.out.println("Name after close: " + item.getName());
            System.out.println("Price: " + item.getPrice());
            System.out.println("Weight: " + item.getWeightInGrams());
            System.out.println("Is available: " + item.isOrderable(2));
        }

        j1.reduceStock(12);
        System.out.println(r1.findMenuItem("J001").isOrderable(1));


    }

    private static RoadGraph createDemoMap() {
        RoadGraph map = new RoadGraph();
        map.addLocation("Lebu");
        map.addLocation("Mexico");
        map.addLocation("Bole");
        map.addLocation("Megenagna");

        // Fictional distances in metres for practicing shortest paths.
        map.addRoad("Lebu", "Bole", 5000);
        map.addRoad("Lebu", "Mexico", 2000);
        map.addRoad("Mexico", "Bole", 1000);
        map.addRoad("Megenagna", "Lebu", 1000);
        return map;
    }

    private static void testDijkstra() {
        RoadGraph map = createDemoMap();
        DijkstraRouter router = new DijkstraRouter();

        System.out.println("SHORTEST ROUTE FROM LEBU TO BOLE");
        System.out.println("All roads open: " + router.shortestPath(map, "Lebu", "Bole").orElseThrow());

        map.setRoadOpen("Mexico", "Bole", false);
        System.out.println("Mexico-Bole closed: " + router.shortestPath(map, "Lebu", "Bole").orElseThrow());

        map.setRoadOpen("Lebu", "Bole", false);
        if (router.shortestPath(map, "Lebu", "Bole").isEmpty()) {
            System.out.println("Both roads into Bole closed: No route available.");
        }
        System.out.println("Same location: " + router.shortestPath(map, "Lebu", "Lebu").orElseThrow());
    }

    private static void testPricing() {
        RoadGraph map = createDemoMap();
        DijkstraRouter router = new DijkstraRouter();
        Route route = router.shortestPath(map, "Lebu", "Bole").orElseThrow();
        long metres = route.getTotalMetres();
        BigDecimal food = BigDecimal.valueOf(2800);

        System.out.println("Delivery route: " + route);
        System.out.println("Food subtotal: " + food + " ETB");
        for (DeliveryType type : DeliveryType.values()) {
            BigDecimal fee = PricingService.calculateDeliveryFee(metres, type);
            System.out.printf("%s: fee %.2f ETB, total %.2f ETB%n", type, fee, food.add(fee));
        }
        System.out.println("Travel from pickup: " + PricingService.estimateMinutes(metres) + " min");

        Route pickup = router.shortestPath(map, "Megenagna", "Lebu").orElseThrow();
        printDriverTrip(new Motorcycle("V002", "MOTO-002"), pickup, route);

        map.setRoadOpen("Mexico", "Bole", false);
        Route detour = router.shortestPath(map, "Lebu", "Bole").orElseThrow();
        System.out.println("\nWith Mexico-Bole closed: " + detour);
        System.out.printf("Standard fee: %.2f ETB, travel from pickup: %d min%n",
                PricingService.calculateDeliveryFee(detour.getTotalMetres(), DeliveryType.STANDARD),
                PricingService.estimateMinutes(detour.getTotalMetres()));
    }

    private static void printDriverTrip(Vehicle vehicle, Route pickup, Route delivery) {
        long totalMetres = pickup.getTotalMetres() + delivery.getTotalMetres();
        System.out.println("Pickup route: " + pickup);
        System.out.printf("Both legs: %d m, %d min, operating cost %.2f ETB%n",
                totalMetres, PricingService.estimateMinutes(totalMetres),
                PricingService.calculateOperatingCost(vehicle, totalMetres));
    }

    private static void testAutoSave() throws IOException, InterruptedException {
        Path directory = Files.createTempDirectory("kushneta-autosave-");
        char[] password = java.util.UUID.randomUUID().toString().toCharArray();
        try {
            try (AuthService auth = new AuthService(directory)) {
                prepareDemoOrders(auth, password);
                Dispatcher dispatcher = (Dispatcher) auth.currentUser();
                new OrderService(auth).setRoadOpen(dispatcher, "Mexico", "Bole", false);
            }

            // No setup or manual loading on the second launch.
            try (AuthService auth = new AuthService(directory)) {
                OrderService service = new OrderService(auth);
                Customer customer = (Customer) auth.login("abel", password);
                Restaurant cafe = service.restaurants(customer).getFirst();
                MenuItem burger = cafe.findMenuItem("B1");
                System.out.println(cafe.getRestaurantName() + " - burgers left: " + burger.getStockQuantity());
                Cart cart = new Cart(cafe);
                cart.addItem("B1", 1);
                System.out.println("Route after closure: " + service.quote(customer, cart, "Bole", DeliveryType.STANDARD).getRoute());
                System.out.println("Orders restored: " + service.getCustomerHistory(customer).size());
                auth.logout();

                Driver driver = (Driver) auth.login("kaleb", password);
                Order trip = service.getDriverAssignments(driver).getFirst();
                System.out.println("Resumed trip: " + trip.getStatus() + " to " + trip.getDestinationId());
                int before = service.deliveryProgress(driver, trip.getOrderId());
                Thread.sleep(4000); // One percent of this six-minute trip takes 3.6 seconds.
                System.out.println("Progress: " + before + "% -> " + service.deliveryProgress(driver, trip.getOrderId()) + "%");
            }
            System.out.println("Backup created: " + Files.exists(directory.resolve("accounts.bak")));
        } finally {
            cleanDemoDirectory(directory);
        }
    }

    private static void cleanDemoDirectory(Path directory) throws IOException {
        Files.deleteIfExists(directory.resolve("accounts.bak"));
        Files.deleteIfExists(directory.resolve("accounts.bin"));
        Files.deleteIfExists(directory);
    }

    private static void testOrderStorage() throws IOException {
        Path directory = Files.createTempDirectory("kushneta-orders-");
        char[] password = java.util.UUID.randomUUID().toString().toCharArray();
        try {
            try (AuthService auth = new AuthService(directory)) {
                prepareDemoOrders(auth, password);
            }

            // Restart with one finished delivery and one still on the road.
            try (AuthService auth = new AuthService(directory)) {
                OrderService service = new OrderService(auth, createDemoMap());
                Customer customer = (Customer) auth.login("abel", password);
                for (Order order : service.getCustomerHistory(customer)) {
                    System.out.printf("%s: %s, %.2f ETB%n", order.getDestinationId(),
                            order.getStatus(), order.calculateTotalPrice());
                }
                auth.logout();
                Driver driver = (Driver) auth.login("kaleb", password);
                Order trip = service.getDriverAssignments(driver).getFirst();
                System.out.println("Kaleb busy: " + driver.isBusy() + ", route: " + trip.getDeliveryRoute());
                service.completeDelivery(driver, trip.getOrderId());
            }

            // Reopen once more to check the confirmation was saved.
            try (AuthService auth = new AuthService(directory)) {
                OrderService service = new OrderService(auth, createDemoMap());
                Dispatcher dispatcher = (Dispatcher) auth.login("selam", password);
                System.out.println("Completed: " + service.getCompletedDeliveries(dispatcher).size());
                System.out.println("Active: " + service.getActiveDeliveries(dispatcher).size());
                System.out.println("Kaleb busy: " + auth.drivers().getFirst().isBusy());
            }
        } finally {
            cleanDemoDirectory(directory);
        }
    }

    private static void prepareDemoOrders(AuthService auth, char[] password) {
        OrderService service = new OrderService(auth, createDemoMap());
        Dispatcher dispatcher = auth.setupDispatcher("selam", "Selam", password);
        Customer customer = auth.registerCustomer("abel", "Abel", password);
        auth.login("selam", password);
        Restaurant cafe = new Restaurant("R001", "Buna Cafe", "Lebu", "0911111111", true);
        MenuItem burger = new MenuItem("B1", "Burger", BigDecimal.valueOf(300), 500, 10, true);
        cafe.addMenuItem(burger);
        service.addRestaurant(dispatcher, cafe);
        auth.logout();
        auth.login("abel", password);
        Cart cart = new Cart(cafe);
        cart.addItem("B1", 2);
        Order first = service.placeOrder(customer, service.quote(customer, cart, "Bole", DeliveryType.STANDARD));
        cart.addItem("B1", 1);
        Order second = service.placeOrder(customer, service.quote(customer, cart, "Mexico", DeliveryType.EXPRESS));
        burger.updatePrice(BigDecimal.valueOf(400));
        auth.logout();

        auth.login("selam", password);
        Driver kaleb = auth.createDriver("kaleb", "Kaleb", password, "Lebu");
        kaleb.assignVehicle(new Motorcycle("V001", "MOTO-001"));
        kaleb.goOnDuty();
        for (Order order : List.of(first, second)) {
            String id = order.getOrderId();
            service.assignDriver(dispatcher, id, kaleb);
            auth.logout();
            auth.login("kaleb", password);
            service.pickUp(kaleb, id);
            service.startTransit(kaleb, id);
            if (order == first) service.completeDelivery(kaleb, id);
            auth.logout();
            auth.login("selam", password);
        }
    }

    private static void testDriverStorage() throws IOException {
        Path directory = Files.createTempDirectory("kushneta-drivers-");
        char[] password = java.util.UUID.randomUUID().toString().toCharArray();
        try {
            // Closing the first session saves the drivers and their vehicles.
            try (AuthService auth = new AuthService(directory)) {
                auth.setupDispatcher("selam", "Selam", password);
                auth.login("selam", password);
                Driver kaleb = auth.createDriver("kaleb", "Kaleb", password, "Lebu");
                Driver hana = auth.createDriver("hana", "Hana", password, "Mexico");
                Driver abel = auth.createDriver("abel", "Abel", password, "Bole");
                auth.createDriver("sara", "Sara", password, "Lebu");

                kaleb.assignVehicle(new Motorcycle("V001", "MOTO-001"));
                kaleb.goOnDuty();
                kaleb.updateLocation("Megenagna");
                hana.assignVehicle(new Bicycle("V002", "BIKE-002"));
                abel.assignVehicle(new Car("V003", "CAR-003"));
                abel.getVehicle().disable();
            }

            // Open the same file in a fresh session.
            try (AuthService restored = new AuthService(directory)) {
                restored.login("selam", password);
                for (Driver driver : restored.drivers()) {
                    System.out.printf("%s at %s, on duty: %s, ", driver.getDisplayName(),
                            driver.getCurrentLocationId(), driver.isOnDuty());
                    if (driver.hasVehicle()) {
                        Vehicle vehicle = driver.getVehicle();
                        System.out.printf("%s %s, enabled: %s%n", vehicle.getClass().getSimpleName(),
                                vehicle.getRegistrationNumber(), vehicle.isAvailable());
                    } else {
                        System.out.println("no vehicle");
                    }
                }
            }
        } finally {
            cleanDemoDirectory(directory);
        }
    }

    private static void testRestaurantStorage() throws IOException {
        Path file = Files.createTempFile("restaurant-demo-", ".bin");
        try {
            Restaurant cafe = new Restaurant("R001", "Buna Cafe", "Lebu", "0911111111", true);
            cafe.addMenuItem(new MenuItem("B1", "Burger", new BigDecimal("300.50"), 500, 10, true));
            cafe.addMenuItem(new MenuItem("J1", "Juice", BigDecimal.valueOf(80), 250, 4, false));
            cafe.findMenuItem("B1").reduceStock(2);
            Restaurant maya = new Restaurant("R002", "Maya Cafe", "Bole", "0922222222", false);
            maya.addMenuItem(new MenuItem("P1", "Pizza", BigDecimal.valueOf(450), 800, 0, true));

            RestaurantStore.save(List.of(cafe, maya), file);
            List<Restaurant> loaded = RestaurantStore.load(file);
            for (Restaurant restaurant : loaded) {
                System.out.println(restaurant.getRestaurantName() + " - open: " + restaurant.isOpen());
                for (MenuItem item : restaurant.getMenu()) {
                    System.out.printf("  %s: %.2f ETB, stock: %d, enabled: %s%n",
                            item.getName(), item.getPrice(), item.getStockQuantity(), item.isAvailable());
                }
            }
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static void testMapStorage() throws IOException {
        Path file = Files.createTempFile("kushneta-demo-", ".bin");
        try {
            RoadGraph map = createDemoMap();
            map.setRoadOpen("Mexico", "Bole", false);
            RoadMapStore.save(map, file);
            RoadGraph loaded = RoadMapStore.load(file);
            DijkstraRouter router = new DijkstraRouter();
            System.out.println("Reloaded: " + router.shortestPath(loaded, "Lebu", "Bole").orElseThrow());
            loaded.setRoadOpen("Mexico", "Bole", true);
            System.out.println("Reopened road: " + router.shortestPath(loaded, "Lebu", "Bole").orElseThrow());
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static void testReports() {
        AuthService auth = new AuthService();
        OrderService service = new OrderService(auth, createDemoMap());
        char[] password = java.util.UUID.randomUUID().toString().toCharArray();
        Dispatcher dispatcher = auth.setupDispatcher("selam", "Selam", password);
        Customer customer = auth.registerCustomer("abel", "Abel", password);

        auth.login("abel", password);
        Restaurant cafe = new Restaurant("R001", "Buna Cafe", "Lebu", "+25198657943", true);
        cafe.addMenuItem(new MenuItem("B001", "Burger", BigDecimal.valueOf(300), 500, 10, true));
        Cart cart = new Cart(cafe);
        cart.addItem("B001", 2);
        Order order = service.placeOrder(customer, service.quote(customer, cart, "Bole", DeliveryType.STANDARD));
        auth.logout();

        auth.login("selam", password);
        Driver kaleb = auth.createDriver("kaleb", "Kaleb", password, "Lebu");
        auth.createDriver("hana", "Hana", password, "Mexico");
        kaleb.assignVehicle(new Motorcycle("V002", "MOTO-002"));
        kaleb.goOnDuty();
        String id = order.getOrderId();
        service.assignDriver(dispatcher, id, kaleb);
        LocalDate today = LocalDate.now();
        DeliveryReport before = service.report(dispatcher, today, today);
        System.out.println("Before delivery: " + before.activeNow() + " active, " + before.deliveryFees() + " ETB in fees");
        auth.logout();

        auth.login("kaleb", password);
        service.pickUp(kaleb, id);
        service.startTransit(kaleb, id);
        service.completeDelivery(kaleb, id);
        auth.logout();

        auth.login("selam", password);
        DeliveryReport report = service.report(dispatcher, today, today);
        System.out.printf("Today: %d completed, %d active%n", report.completed(), report.activeNow());
        System.out.printf("Delivery fees: %.2f ETB%nFood sales: %.2f ETB%n", report.deliveryFees(), report.foodSales());
        for (DeliveryReport.Workload row : report.drivers()) {
            System.out.printf("%s: %d completed, %d active%n", row.name(), row.completed(), row.activeNow());
        }
        LocalDate yesterday = today.minusDays(1);
        System.out.println("Yesterday: " + service.report(dispatcher, yesterday, yesterday).completed() + " completed");
        auth.logout();
    }

    private static void testSimulation() throws InterruptedException {
        AuthService auth = new AuthService();
        OrderService service = new OrderService(auth, createDemoMap());
        char[] password = java.util.UUID.randomUUID().toString().toCharArray();
        Dispatcher dispatcher = auth.setupDispatcher("selam", "Selam", password);
        Customer customer = auth.registerCustomer("abel", "Abel", password);

        // Place two orders from the same restaurant.
        auth.login("abel", password);
        Restaurant cafe = new Restaurant("R002", "Maya Cafe", "Lebu", "+25198657943", true);
        cafe.addMenuItem(new MenuItem("P001", "Pizza", BigDecimal.valueOf(1200), 800, 30, true));
        Cart cart = new Cart(cafe);
        cart.addItem("P001", 1);
        Order first = service.placeOrder(customer, service.quote(customer, cart, "Bole", DeliveryType.STANDARD));
        cart.addItem("P001", 1);
        Order second = service.placeOrder(customer, service.quote(customer, cart, "Mexico", DeliveryType.STANDARD));
        auth.logout();

        auth.login("selam", password);
        Driver kaleb = auth.createDriver("kaleb", "Kaleb", password, "Lebu");
        Driver hana = auth.createDriver("hana", "Hana", password, "Lebu");
        kaleb.assignVehicle(new Motorcycle("V002", "MOTO-002"));
        hana.assignVehicle(new Bicycle("V003", "BIKE-003"));
        kaleb.goOnDuty();
        hana.goOnDuty();
        service.assignDriver(dispatcher, first.getOrderId(), kaleb);
        service.assignDriver(dispatcher, second.getOrderId(), hana);
        auth.logout();

        // Each driver signs in separately. Both trips keep running after logout.
        try (DeliverySimulator bole = startDemoTrip(auth, service, kaleb, first, password);
             DeliverySimulator mexico = startDemoTrip(auth, service, hana, second, password)) {
            auth.login("selam", password);
            System.out.println("Active trips: " + service.getActiveDeliveries(dispatcher).size());
            while (bole.getProgress() < 100 || mexico.getProgress() < 100) {
                System.out.printf("Bole %d%% | Mexico %d%%%n", bole.getProgress(), mexico.getProgress());
                Thread.sleep(500); // Refresh the console only.
            }
            System.out.println("Bole 100% | Mexico 100% - Awaiting driver confirmation");
            System.out.println("Before confirmation: " + first.getStatus() + " and " + second.getStatus());
            auth.logout();
        }

        auth.login("hana", password);
        service.completeDelivery(hana, second.getOrderId());
        auth.logout();
        auth.login("kaleb", password);
        service.completeDelivery(kaleb, first.getOrderId());
        auth.logout();
        System.out.println("After confirmation: " + first.getStatus() + " and " + second.getStatus());
        System.out.println("Kaleb busy: " + kaleb.isBusy() + " | Hana busy: " + hana.isBusy());
    }

    private static DeliverySimulator startDemoTrip(AuthService auth, OrderService service,
                                                   Driver driver, Order order, char[] password) {
        auth.login(driver.getUserName(), password);
        service.pickUp(driver, order.getOrderId());
        service.startTransit(driver, order.getOrderId());
        // For this demo, one estimated minute takes half a second.
        DeliverySimulator trip = new DeliverySimulator(order, 500);
        auth.logout();
        return trip;
    }

    private static void testDispatch() {
        AuthService auth = new AuthService();
        OrderService service = new OrderService(auth, createDemoMap());
        char[] password = java.util.UUID.randomUUID().toString().toCharArray();
        Dispatcher dispatcher = auth.setupDispatcher("selam", "Selam", password);
        Customer customer = auth.registerCustomer("abel", "Abel", password);

        // One order with a 3 km delivery from Lebu to Bole.
        auth.login("abel", password);
        Restaurant cafe = new Restaurant("R002", "Maya Cafe", "Lebu", "+25198657943", true);
        cafe.addMenuItem(new MenuItem("P001", "Pizza", BigDecimal.valueOf(1200), 800, 30, true));
        Cart cart = new Cart(cafe);
        cart.addItem("P001", 1);
        Order order = service.placeOrder(customer, service.quote(customer, cart, "Bole", DeliveryType.STANDARD));
        String id = order.getOrderId();
        auth.logout();

        auth.login("selam", password);
        Driver kaleb = auth.createDriver("kaleb", "Kaleb", password, "Megenagna");
        kaleb.assignVehicle(new Motorcycle("V002", "MOTO-002"));
        Driver hana = auth.createDriver("hana", "Hana", password, "Mexico");
        hana.assignVehicle(new Bicycle("V003", "BIKE-003"));
        kaleb.goOnDuty();
        hana.goOnDuty();

        Recommendation nearest = service.recommend(dispatcher, id, new NearestDriver());
        Recommendation cheapest = service.recommend(dispatcher, id, new LowestCost());
        for (Candidate candidate : nearest.ranked()) {
            System.out.printf("%s - pickup %d m, trip cost %.2f ETB%n",
                    candidate.driver().getDisplayName(), candidate.pickupMetres(), candidate.cost());
        }
        System.out.println("Nearest: " + nearest.best().orElseThrow().driver().getDisplayName());
        System.out.println("Lowest cost: " + cheapest.best().orElseThrow().driver().getDisplayName());
        System.out.println("Before confirmation: " + order.getStatus());

        kaleb.goOffDuty();
        Recommendation remaining = service.recommend(dispatcher, id, new NearestDriver());
        System.out.println("Nearest with Kaleb off duty: " + remaining.best().orElseThrow().driver().getDisplayName());
        hana.goOffDuty();
        Recommendation none = service.recommend(dispatcher, id, new LowestCost());
        if (none.best().isEmpty()) {
            System.out.println("No match: " + none.reasons() + " - " + order.getStatus());
        }

        // Simulate the dispatcher confirming the lowest-cost choice.
        kaleb.goOnDuty();
        hana.goOnDuty();
        Driver chosen = service.recommend(dispatcher, id, new LowestCost()).best().orElseThrow().driver();
        service.assignDriver(dispatcher, id, chosen);
        System.out.println(order.getStatus() + " to " + chosen.getDisplayName());
        System.out.println("Customer delivery fee: " + order.getDeliveryFee() + " ETB");
        auth.logout();
    }

    private static void testOrderingWorkflow(boolean orderConfirmed) {
        // Demonstration accounts exist only for this run, separate from local accounts.
        AuthService auth = new AuthService();
        OrderService service = new OrderService(auth, createDemoMap());
        char[] demoPassword = java.util.UUID.randomUUID().toString().toCharArray();
        Dispatcher dispatcher = auth.setupDispatcher("selam", "Selam", demoPassword);
        Customer customer = auth.registerCustomer("abel", "Abel", demoPassword);
        auth.login("abel", demoPassword);
        Restaurant cafe = new Restaurant("R002", "Maya Cafe", "Lebu", "+25198657943", true);
        MenuItem pizza = new MenuItem("P001", "Pizza", BigDecimal.valueOf(1200), 800, 30, true);
        MenuItem juice = new MenuItem("J001", "Avocado Juice", BigDecimal.valueOf(400), 200, 12, true);
        cafe.addMenuItem(pizza);
        cafe.addMenuItem(juice);

        Cart cart = new Cart(cafe);
        cart.addItem("P001", 2);
        cart.addItem("J001", 1);
        String destination = "Bole";
        OrderService.Quote quote;
        try {
            quote = service.quote(customer, cart, destination, DeliveryType.EXPRESS);
        } catch (IllegalArgumentException | IllegalStateException error) {
            System.out.println("Cannot quote this order. " + error.getMessage());
            auth.logout();
            java.util.Arrays.fill(demoPassword, '\0');
            return;
        }
        System.out.println("Delivery route: " + quote.getRoute());
        System.out.println("Estimated travel from pickup: " + quote.getEstimatedMinutes() + " min");
        printOrderSummary(cafe, quote.getLines());
        System.out.printf("Delivery fee: %.2f ETB%nTotal payable: %.2f ETB%n",
                quote.getDeliveryFee(), quote.getTotalPrice());
        if (!orderConfirmed) {
            System.out.println("Order cancelled. Inventory is unchanged.");
            printInventory(cafe);
            auth.logout();
            java.util.Arrays.fill(demoPassword, '\0');
            return;
        }

        Order order = service.placeOrder(customer, quote);
        String id = order.getOrderId();
        System.out.println("Order confirmed: " + id + " - " + order.getStatus());
        auth.logout();
        auth.login("selam", demoPassword);
        System.out.println("Pending orders: " + service.getPendingOrders(dispatcher).size());
        printInventory(cafe);

        Driver driver = auth.createDriver("kaleb", "Kaleb", demoPassword, "Megenagna");
        driver.assignVehicle(new Motorcycle("V002", "MOTO-002"));
        auth.logout();
        auth.login("kaleb", demoPassword);
        driver.goOnDuty();
        auth.logout();
        auth.login("selam", demoPassword);
        Route pickup = service.assignDriver(dispatcher, id, driver);
        printDriverTrip(driver.getVehicle(), pickup, order.getDeliveryRoute());
        System.out.printf("%s to %s with %s%n", order.getStatus(), order.getDriverId(), order.getVehicleId());
        auth.logout();
        auth.login("kaleb", demoPassword);
        service.pickUp(driver, id);
        System.out.println(order.getStatus() + " at " + driver.getCurrentLocationId());
        service.startTransit(driver, id);
        System.out.println(order.getStatus() + " to " + order.getDestinationId());
        service.completeDelivery(driver, id);
        System.out.printf("%s at %s on %s%n", order.getStatus(), driver.getCurrentLocationId(), order.getDeliveredAt());
        auth.logout();
        auth.login("selam", demoPassword);
        System.out.printf("Active deliveries: %d   Completed: %d%n",
                service.getActiveDeliveries(dispatcher).size(), service.getCompletedDeliveries(dispatcher).size());

        pizza.updatePrice(BigDecimal.valueOf(1500));
        juice.updatePrice(BigDecimal.valueOf(500));
        auth.logout();
        auth.login("abel", demoPassword);
        java.util.Arrays.fill(demoPassword, '\0');
        System.out.println("Customer history after the menu price change");
        for (Order receipt : service.getCustomerHistory(customer)) {
            System.out.printf("%s   %s   %.2f ETB%n", receipt.getOrderId(), receipt.getStatus(), receipt.calculateTotalPrice());
        }
        auth.logout();
    }

    private static void printOrderSummary(Restaurant restaurant, List<OrderLine> orderLines) {
        BigDecimal foodSubTotal = BigDecimal.ZERO;
        int totalWeight = 0;
        int totalQuantity = 0;


        System.out.println("\nKushneta Deliveries - Order summary");

        System.out.println("Restaurant: " + restaurant.getRestaurantName());
        System.out.println("Location: " + restaurant.getLocationId() + "\n");
        System.out.printf("%-18s %4s %12s %12s%n", "Product", "Qty", "Unit price", "Subtotal");

        for (OrderLine line : orderLines) {
            BigDecimal lineSubtotal = line.calculateSubTotal();
            totalQuantity += line.getQuantity();
            totalWeight += line.calculateTotalWeight();
            foodSubTotal = foodSubTotal.add(lineSubtotal);
            System.out.printf("%-18s %4d %12.2f %12.2f%n",
                    line.getItemName(), line.getQuantity(), line.getUnitPrice(), lineSubtotal);
        }
        System.out.println("Total quantity: " + totalQuantity);
        System.out.println("Total weight: " + totalWeight + " g");
        System.out.printf("Food subtotal: %.2f ETB%n", foodSubTotal);


    }

    private static void printInventory(Restaurant restaurant) {
        System.out.printf("%n%-18s %9s%n", "Product", "Remaining");
        for (MenuItem item : restaurant.getMenu()) {
            System.out.printf("%-18s %9d%n", item.getName(), item.getStockQuantity());
        }
    }

    private static void testUserInheritance() {
        User customer = new Customer("C002", "Abel", "abel");
        User dispatcher = new Dispatcher("D001", "Selam", "selam");
        User driver = new Driver("DR001", "Kaleb", "kaleb", "Bole");

        List<User> users = List.of(customer, dispatcher, driver);
        System.out.println("REGISTERED USERS");
        System.out.printf("%-8s %-12s %-14s %s%n", "ID", "Name", "Role", "Active");
        for (User user : users) {
            System.out.printf("%-8s %-12s %-14s %b%n",
                    user.getUserId(), user.getDisplayName(), user.getRole(), user.isActive());
        }
        System.out.println();
    }

    private static void testDriverBehavior() {
        Driver driver = new Driver("DR001", "Kaleb", "kaleb", "Bole");
        User account = driver;
        System.out.println("DRIVER TEST - " + driver.getDisplayName());
        checkDriverStatus(driver, "Registered", true, false);

        driver.goOnDuty();
        driver.updateLocation("Megenagna");
        checkDriverStatus(driver, "Started shift", true, true);
        driver.goOffDuty();
        checkDriverStatus(driver, "Ended shift", true, false);

        // Calling through User still runs Driver.deactivate().
        driver.goOnDuty();
        account.deactivate();
        checkDriverStatus(driver, "Deactivated during shift", false, false);
        try {
            driver.goOnDuty();
            throw new AssertionError("An inactive driver started a shift.");
        } catch (IllegalStateException expected) {
            System.out.println("Shift rejected: " + expected.getMessage());
        }

        account.activate();
        checkDriverStatus(driver, "Reactivated", true, false);
        System.out.println();
    }

    private static void checkDriverStatus(Driver driver, String step, boolean active, boolean onDuty) {
        System.out.printf("%s at %s: active=%b, on duty=%b%n",
                step, driver.getCurrentLocationId(), driver.isActive(), driver.isOnDuty());
        if (driver.isActive() != active || driver.isOnDuty() != onDuty) {
            throw new AssertionError("Unexpected driver status after " + step);
        }
    }

    private static void testVehiclePolymorphism() {
        Vehicle bicycle = new Bicycle("V001", "BIKE-001");
        Vehicle motorcycle = new Motorcycle("V002", "MOTO-002");
        Vehicle car = new Car("V003", "CAR-003");
        List<Vehicle> vehicles = List.of(bicycle, motorcycle, car);

        BigDecimal distanceKm = BigDecimal.TEN;
        int orderWeight = 12_000;
        System.out.println("VEHICLE COMPARISON");
        System.out.printf("%-14s %12s %16s %15s%n", "Vehicle", "Capacity (g)", "10 km (ETB)", "Can carry 12 kg");
        for (Vehicle vehicle : vehicles) {
            System.out.printf("%-14s %12d %16.2f %15b%n",
                    vehicle.getClass().getSimpleName(), vehicle.getCapacityGrams(),
                    vehicle.calculateOperatingCost(distanceKm), vehicle.canCarry(orderWeight));
        }
        System.out.println();

        checkVehicle(bicycle, 5_000, 20);
        checkVehicle(motorcycle, 20_000, 80);
        checkVehicle(car, 100_000, 150);
    }

    private static void checkVehicle(Vehicle vehicle, int capacity, int expectedCostForTenKm) {
        if (vehicle.getCapacityGrams() != capacity || !vehicle.canCarry(capacity)
                || vehicle.canCarry(capacity + 1) || vehicle.canCarry(0) || vehicle.canCarry(-1)) {
            throw new AssertionError("Unexpected load limit for " + vehicle.getVehicleId());
        }
        vehicle.disable();
        if (vehicle.canCarry(1)) throw new AssertionError("Disabled vehicle accepted a load.");
        vehicle.enable();
        if (!vehicle.canCarry(1)) throw new AssertionError("Re-enabled vehicle rejected a load.");

        BigDecimal cost = vehicle.calculateOperatingCost(BigDecimal.TEN);
        if (cost.compareTo(BigDecimal.valueOf(expectedCostForTenKm)) != 0
                || vehicle.calculateOperatingCost(BigDecimal.ZERO).signum() != 0) {
            throw new AssertionError("Unexpected operating cost for " + vehicle.getVehicleId());
        }
        checkInvalidDistance(vehicle, null);
        checkInvalidDistance(vehicle, BigDecimal.valueOf(-1));
    }

    private static void checkInvalidDistance(Vehicle vehicle, BigDecimal distance) {
        try {
            vehicle.calculateOperatingCost(distance);
            throw new AssertionError("Accepted invalid distance for " + vehicle.getVehicleId());
        } catch (IllegalArgumentException expected) {
            // The vehicle rejected the invalid distance.
        }
    }


    private static void testDriverVehicleAssignment() {
        Vehicle bicycle = new Bicycle("V001", "BIKE-001");
        Vehicle motorcycle = new Motorcycle("V002", "MOTO-002");
        Vehicle car = new Car("V003", "CAR-003");
        Driver driver = new Driver("D001", "Abel", "abel", "Lebu");

        System.out.println("DRIVER AND VEHICLE ASSIGNMENT");
        driver.goOnDuty();
        checkDelivery(driver, "No vehicle", 2_000, false);
        checkRejectedAssignment(driver, null);

        driver.assignVehicle(bicycle);
        checkDelivery(driver, "Bicycle", 2_000, true);
        checkDelivery(driver, "Bicycle", 12_000, false);
        checkRejectedAssignment(driver, motorcycle);

        driver.removeVehicle();
        checkDelivery(driver, "After removal", 2_000, false);
        driver.assignVehicle(motorcycle);
        checkDelivery(driver, "Motorcycle", 12_000, true);
        driver.goOffDuty();
        checkDelivery(driver, "Off duty with motorcycle", 12_000, false);

        driver.goOnDuty();
        motorcycle.disable();
        checkDelivery(driver, "Disabled motorcycle", 12_000, false);
        driver.removeVehicle();
        checkRejectedAssignment(driver, motorcycle);

        driver.assignVehicle(car);
        checkDelivery(driver, "Car before deactivation", 12_000, true);
        driver.deactivate();
        checkDelivery(driver, "Inactive account with car", 12_000, false);
        System.out.println("All driver and vehicle checks passed.");
    }

    private static void checkDelivery(Driver driver, String scenario, int grams, boolean expected) {
        boolean actual = driver.canAcceptDelivery(grams);
        System.out.printf("%-26s %6d g   eligible=%b%n", scenario, grams, actual);
        if (actual != expected) {
            throw new AssertionError(scenario + " at " + grams + " g: expected " + expected);
        }
    }

    private static void checkRejectedAssignment(Driver driver, Vehicle candidate) {
        Vehicle original = driver.getVehicle();
        try {
            driver.assignVehicle(candidate);
            throw new AssertionError("Accepted an invalid vehicle assignment.");
        } catch (IllegalArgumentException | IllegalStateException expected) {
            if (driver.getVehicle() != original) {
                throw new AssertionError("A rejected assignment changed the driver's vehicle.");
            }
            System.out.println("Rejected as expected: " + expected.getMessage());
        }
    }

    private static void testCart() {
        Restaurant cafe = new Restaurant("R002", "Maya Cafe", "Lebu", "+25198657943", true);
        MenuItem pizza = new MenuItem("P001", "Pizza", BigDecimal.valueOf(1200), 800, 30, true);
        MenuItem juice = new MenuItem("J001", "Avocado Juice", BigDecimal.valueOf(400), 200, 12, true);
        MenuItem burger = new MenuItem("B001", "Burger", BigDecimal.valueOf(250), 350, 20, true);
        cafe.addMenuItem(pizza);
        cafe.addMenuItem(juice);
        cafe.addMenuItem(burger);

        expectCartRejection(() -> new Cart(null));
        Cart cart = new Cart(cafe);
        checkCart(cart.isEmpty() && cart.getQuantity("P001") == 0, "New cart");
        expectCartRejection(cart::createOrderLines);
        cart.addItem("P001", 2);
        cart.addItem("P001", 3);
        cart.addItem("J001", 2);
        cart.addItem("B001", 3);

        checkCart(cart.getQuantity("P001") == 5, "Repeated pizza selection");
        checkCart(cart.getDistinctItemCount() == 3 && cart.getTotalQuantity() == 10, "Item counts");
        checkCart(cart.calculateSubtotal().compareTo(BigDecimal.valueOf(7550)) == 0, "Subtotal");
        checkCart(cart.calculateTotalWeight() == 5450, "Weight");
        List<OrderLine> lines = cart.createOrderLines();
        System.out.println("\nKUSHNETA SHOPPING CART");
        System.out.println("Distinct products: " + cart.getDistinctItemCount());
        printOrderSummary(cart.getRestaurant(), lines);

        pizza.updatePrice(BigDecimal.valueOf(1300));
        checkCart(cart.calculateSubtotal().compareTo(BigDecimal.valueOf(8050)) == 0, "Updated prices");
        BigDecimal originalTotal = BigDecimal.ZERO;
        for (OrderLine line : lines) {
            originalTotal = originalTotal.add(line.calculateSubTotal());
        }
        checkCart(originalTotal.compareTo(BigDecimal.valueOf(7550)) == 0, "Saved prices");

        expectCartRejection(() -> cart.addItem("UNKNOWN", 1));
        expectCartRejection(() -> cart.addItem("P001", -1));
        expectCartRejection(() -> cart.updateQuantity("P001", 0));
        cart.updateQuantity("J001", 8);
        expectCartRejection(() -> cart.addItem("J001", 5));
        checkCart(cart.getQuantity("J001") == 8, "Rejected addition must preserve quantity");
        cart.addItem("J001", 4);
        checkCart(cart.getQuantity("J001") == 12, "Exact stock limit");

        juice.setAvailable(false);
        expectCartRejection(cart::createOrderLines);
        cart.removeItem("J001");
        expectCartRejection(() -> cart.addItem("J001", 1));
        expectCartRejection(() -> cart.updateQuantity("J001", 1));
        expectCartRejection(() -> cart.removeItem("J001"));
        checkCart(cart.getDistinctItemCount() == 2, "Remove item");

        cafe.closeRestaurant();
        expectCartRejection(() -> cart.addItem("P001", 1));
        expectCartRejection(() -> cart.updateQuantity("B001", 1));
        expectCartRejection(cart::createOrderLines);
        cart.removeItem("B001");
        checkCart(cart.getTotalQuantity() == 5, "Remove while closed");
        cart.clear();
        checkCart(cart.isEmpty() && cart.calculateSubtotal().signum() == 0, "Clear cart");
        checkCart(pizza.getStockQuantity() == 30 && juice.getStockQuantity() == 12
                && burger.getStockQuantity() == 20, "Inventory must remain unchanged");

        // Simulate a different customer buying the last pizzas before checkout.
        cafe.openRestaurant();
        cart.addItem("P001", 2);
        pizza.reduceStock(29);
        expectCartRejection(cart::createOrderLines);
        checkCart(cart.getQuantity("P001") == 2 && pizza.getStockQuantity() == 1, "Stock changed before checkout");
        System.out.println("All cart checks passed.");
    }

    private static void checkCart(boolean condition, String scenario) {
        if (!condition) throw new AssertionError("Cart check failed: " + scenario);
    }

    private static void expectCartRejection(Runnable operation) {
        try {
            operation.run();
        } catch (IllegalArgumentException | IllegalStateException expected) {
            return;
        }
        throw new AssertionError("Expected the cart operation to be rejected.");
    }

    public static void main(String[] args) throws InterruptedException, IOException {
        if (args.length > 0 && "autosave".equalsIgnoreCase(args[0])) {
            testAutoSave();
            return;
        }
        if (args.length > 0 && "orders".equalsIgnoreCase(args[0])) {
            testOrderStorage();
            return;
        }
        if (args.length > 0 && "drivers".equalsIgnoreCase(args[0])) {
            testDriverStorage();
            return;
        }
        if (args.length > 0 && "restaurants".equalsIgnoreCase(args[0])) {
            testRestaurantStorage();
            return;
        }
        if (args.length > 0 && "storage".equalsIgnoreCase(args[0])) {
            testMapStorage();
            return;
        }
        if (args.length > 0 && "reports".equalsIgnoreCase(args[0])) {
            testReports();
            return;
        }
        if (args.length > 0 && "simulation".equalsIgnoreCase(args[0])) {
            testSimulation();
            return;
        }
        if (args.length > 0 && "dispatch".equalsIgnoreCase(args[0])) {
            testDispatch();
            return;
        }
        if (args.length > 0 && "pricing".equalsIgnoreCase(args[0])) {
            testPricing();
            return;
        }
        if (args.length > 0 && "route".equalsIgnoreCase(args[0])) {
            testDijkstra();
            return;
        }
        if (args.length > 0 && "accounts".equalsIgnoreCase(args[0])) {
            AccountConsole.run();
            return;
        }
        testDriverVehicleAssignment();
        testCart();
        // Pass "cancel" to preview checkout without placing the order.
        testOrderingWorkflow(args.length == 0 || !"cancel".equalsIgnoreCase(args[0]));
    }
}
