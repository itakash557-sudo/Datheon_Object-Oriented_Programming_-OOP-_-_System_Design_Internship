import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.function.Supplier;

// ============================================================
//  ORDER MANAGEMENT PIPELINE  -  ALL IN ONE FILE
//  Factory + Singleton + Observer design patterns
//
//  The 3 patterns in this project:
//   1. SINGLETON  - DatabaseManager: only ONE instance exists for
//      the whole app. It holds the config (store name, tax rate)
//      and the order database. Everyone shares the same object.
//      Menu option 6 proves it (same hashCode every time).
//   2. FACTORY    - PaymentFactory creates the right payment
//      handler (CreditCard / UPI / PayPal / Crypto). The pipeline
//      only asks the factory; it never uses "new CreditCard...".
//   3. OBSERVER   - When an order status changes, all registered
//      listeners are notified automatically: Logistics packs and
//      ships, Invoicing makes the bill, Email informs customer.
//
//  Order flow: PLACED -> PAID -> PACKED -> SHIPPED -> DELIVERED
//              (CANCELLED allowed before shipping)
//
//  Run:  javac OrderPipeline.java
//        java OrderPipeline
//
//  Note: payment is SIMULATED. Real payment needs a payment
//  gateway account and API keys, which the problem statement
//  does not give. Tax rate 18% GST is an assumed config value.
// ============================================================

enum OrderStatus { PLACED, PAID, PACKED, SHIPPED, DELIVERED, CANCELLED }

// ============================================================
//  PATTERN 1: SINGLETON - Database / Config Manager
//  Private constructor + one static instance + getInstance().
//  Nobody can create a second copy, even by mistake.
// ============================================================
class DatabaseManager {
    private static DatabaseManager instance;   // the ONE instance

    // ---- Config (shared by the whole app) ----
    private String storeName = "TechKart Store";
    private double taxRate = 0.18;             // 18% GST (assumed)
    private String currency = "Rs.";

    // ---- "Database" tables ----
    private final Map<String, Order> orders = new LinkedHashMap<>();
    private final List<String> eventLog = new ArrayList<>();
    private int orderSequence = 1000;

    private DatabaseManager() {
        System.out.println("[Singleton] DatabaseManager created (this prints only ONCE).");
    }

    // Thread-safe lazy creation: first caller creates it,
    // every later caller gets the SAME object.
    public static synchronized DatabaseManager getInstance() {
        if (instance == null) {
            instance = new DatabaseManager();
        }
        return instance;
    }

    public String getStoreName() { return storeName; }
    public double getTaxRate() { return taxRate; }
    public String getCurrency() { return currency; }

    public void setTaxRate(double taxRate) {
        if (taxRate < 0 || taxRate > 1)
            throw new IllegalArgumentException("Tax rate must be between 0 and 1");
        this.taxRate = taxRate;
    }

    public String nextOrderId() { return "ORD-" + (++orderSequence); }

    public void saveOrder(Order order) { orders.put(order.getId(), order); }
    public Order findOrder(String id) { return orders.get(id.trim().toUpperCase()); }
    public List<Order> allOrders() { return new ArrayList<>(orders.values()); }

    public void logEvent(String event) { eventLog.add(event); }
    public List<String> eventLog() { return Collections.unmodifiableList(eventLog); }

    public String money(double amount) {
        return currency + String.format("%,.2f", amount);
    }
}

// ============================================================
//  PATTERN 2: FACTORY - polymorphic payment handlers
// ============================================================
class PaymentResult {
    private boolean success;
    private String transactionId;
    private String detail;

    public PaymentResult(boolean success, String transactionId, String detail) {
        this.success = success;
        this.transactionId = transactionId;
        this.detail = detail;
    }

    public boolean isSuccess() { return success; }
    public String getTransactionId() { return transactionId; }
    public String getDetail() { return detail; }
}

interface PaymentHandler {
    String methodName();
    PaymentResult pay(double amount, String paymentDetail);
}

abstract class BasePayment implements PaymentHandler {
    private static int txnSequence = 5000;

    protected PaymentResult success(String detail) {
        return new PaymentResult(true, "TXN-" + (++txnSequence), detail);
    }
    protected PaymentResult failure(String detail) {
        return new PaymentResult(false, "-", detail);
    }
}

class CreditCardPayment extends BasePayment {
    @Override public String methodName() { return "CreditCard"; }
    @Override public PaymentResult pay(double amount, String cardNumber) {
        String digits = cardNumber == null ? "" : cardNumber.replaceAll("[\\s-]", "");
        if (!digits.matches("\\d{16}"))
            return failure("Invalid card number (need 16 digits)");
        String masked = "**** **** **** " + digits.substring(12);
        return success("Card " + masked + " charged (simulated)");
    }
}

class UpiPayment extends BasePayment {
    @Override public String methodName() { return "UPI"; }
    @Override public PaymentResult pay(double amount, String upiId) {
        if (upiId == null || !upiId.matches("^[\\w.\\-]{2,}@[a-zA-Z]{2,}$"))
            return failure("Invalid UPI id (example: name@okhdfc)");
        return success("UPI collect request approved by " + upiId + " (simulated)");
    }
}

class PayPalPayment extends BasePayment {
    @Override public String methodName() { return "PayPal"; }
    @Override public PaymentResult pay(double amount, String email) {
        if (email == null || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))
            return failure("Invalid PayPal email address");
        return success("PayPal payment from " + email + " (simulated)");
    }
}

class CryptoPayment extends BasePayment {
    @Override public String methodName() { return "Crypto"; }
    @Override public PaymentResult pay(double amount, String wallet) {
        if (wallet == null || wallet.trim().length() < 26)
            return failure("Invalid crypto wallet address (too short)");
        String w = wallet.trim();
        String masked = w.substring(0, 6) + "..." + w.substring(w.length() - 4);
        return success("Crypto received from wallet " + masked + " (simulated)");
    }
}

// The Factory: callers ask for a handler by name and get the right
// object. Adding a new payment method = one new class + one line
// in this registry. Callers never change.
class PaymentFactory {
    private static final Map<String, Supplier<PaymentHandler>> REGISTRY = new LinkedHashMap<>();

    static {
        REGISTRY.put("CREDITCARD", CreditCardPayment::new);
        REGISTRY.put("UPI", UpiPayment::new);
        REGISTRY.put("PAYPAL", PayPalPayment::new);
        REGISTRY.put("CRYPTO", CryptoPayment::new);
    }

    public static PaymentHandler create(String type) {
        Supplier<PaymentHandler> supplier = REGISTRY.get(type.trim().toUpperCase());
        if (supplier == null)
            throw new IllegalArgumentException("Unknown payment method: " + type
                    + ". Available: " + REGISTRY.keySet());
        return supplier.get();
    }

    public static List<String> availableMethods() {
        return new ArrayList<>(REGISTRY.keySet());
    }
}

// ============================================================
//  PATTERN 3: OBSERVER - order status listeners
//  The Order (subject) does not know WHO is listening.
//  It just broadcasts; each listener reacts in its own way.
// ============================================================
class OrderEvent {
    private Order order;
    private OrderStatus oldStatus;
    private OrderStatus newStatus;

    public OrderEvent(Order order, OrderStatus oldStatus, OrderStatus newStatus) {
        this.order = order;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
    }

    public Order getOrder() { return order; }
    public OrderStatus getOldStatus() { return oldStatus; }
    public OrderStatus getNewStatus() { return newStatus; }
}

interface OrderObserver {
    String listenerName();
    void onOrderStatusChanged(OrderEvent event);
}

class LogisticsListener implements OrderObserver {
    @Override public String listenerName() { return "Logistics"; }
    @Override public void onOrderStatusChanged(OrderEvent e) {
        String msg = switch (e.getNewStatus()) {
            case PAID -> "Warehouse: pick and pack " + e.getOrder().getItem();
            case PACKED -> "Courier booked, parcel ready for pickup";
            case SHIPPED -> "Parcel handed to courier, tracking started";
            case DELIVERED -> "Delivery confirmed, close shipment";
            case CANCELLED -> "Stop packing / recall parcel if dispatched";
            default -> "New order received in warehouse queue";
        };
        announce(msg);
    }
    private void announce(String msg) {
        System.out.println("   [Logistics] " + msg);
        DatabaseManager.getInstance().logEvent("[Logistics] " + msg);
    }
}

class InvoicingListener implements OrderObserver {
    @Override public String listenerName() { return "Invoicing"; }
    @Override public void onOrderStatusChanged(OrderEvent e) {
        DatabaseManager db = DatabaseManager.getInstance();
        String msg = switch (e.getNewStatus()) {
            case PAID -> "Invoice INV-" + e.getOrder().getId() + " generated for "
                    + db.money(e.getOrder().getTotal()) + " (incl. tax)";
            case DELIVERED -> "Invoice marked as completed";
            case CANCELLED -> "Credit note issued, refund of "
                    + db.money(e.getOrder().getTotal()) + " initiated";
            default -> null;   // invoicing does not care about other stages
        };
        if (msg != null) {
            System.out.println("   [Invoicing] " + msg);
            db.logEvent("[Invoicing] " + msg);
        }
    }
}

class EmailListener implements OrderObserver {
    @Override public String listenerName() { return "Email"; }
    @Override public void onOrderStatusChanged(OrderEvent e) {
        String msg = "Email to " + e.getOrder().getCustomer()
                + ": Your order " + e.getOrder().getId()
                + " is now " + e.getNewStatus() + " (simulated)";
        System.out.println("   [Email]     " + msg);
        DatabaseManager.getInstance().logEvent("[Email] " + msg);
    }
}

// ============================================================
//  ORDER - the subject that observers watch
// ============================================================
class Order {
    private String id;
    private String customer;
    private String item;
    private int quantity;
    private double unitPrice;
    private double total;          // quantity * price + tax
    private String paymentMethod;
    private String transactionId;
    private OrderStatus status;

    private final List<OrderObserver> observers = new ArrayList<>();

    public Order(String id, String customer, String item, int quantity, double unitPrice) {
        if (customer == null || customer.isBlank())
            throw new IllegalArgumentException("Customer name cannot be empty");
        if (item == null || item.isBlank())
            throw new IllegalArgumentException("Item name cannot be empty");
        if (quantity <= 0)
            throw new IllegalArgumentException("Quantity must be more than 0");
        if (unitPrice <= 0)
            throw new IllegalArgumentException("Price must be more than 0");
        this.id = id;
        this.customer = customer;
        this.item = item;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        double subtotal = quantity * unitPrice;
        this.total = subtotal + subtotal * DatabaseManager.getInstance().getTaxRate();
        this.status = OrderStatus.PLACED;
    }

    // ---- Observer registration ----
    public void addObserver(OrderObserver observer) { observers.add(observer); }
    public void removeObserver(OrderObserver observer) { observers.remove(observer); }

    private void notifyObservers(OrderStatus oldStatus, OrderStatus newStatus) {
        OrderEvent event = new OrderEvent(this, oldStatus, newStatus);
        for (OrderObserver observer : observers) {
            observer.onOrderStatusChanged(event);
        }
    }

    // ---- Status flow with validation ----
    public void markPaid(String paymentMethod, String transactionId) {
        this.paymentMethod = paymentMethod;
        this.transactionId = transactionId;
        changeStatus(OrderStatus.PAID);
    }

    public OrderStatus nextStatus() {
        return switch (status) {
            case PLACED -> OrderStatus.PAID;
            case PAID -> OrderStatus.PACKED;
            case PACKED -> OrderStatus.SHIPPED;
            case SHIPPED -> OrderStatus.DELIVERED;
            default -> null;   // DELIVERED / CANCELLED = finished
        };
    }

    public void advance() {
        OrderStatus next = nextStatus();
        if (next == null)
            throw new IllegalStateException("Order " + id + " is already " + status);
        if (next == OrderStatus.PAID)
            throw new IllegalStateException("Order " + id + " must be paid first");
        changeStatus(next);
    }

    public void cancel() {
        if (status == OrderStatus.SHIPPED || status == OrderStatus.DELIVERED)
            throw new IllegalStateException("Cannot cancel: order already " + status);
        if (status == OrderStatus.CANCELLED)
            throw new IllegalStateException("Order already cancelled");
        changeStatus(OrderStatus.CANCELLED);
    }

    private void changeStatus(OrderStatus newStatus) {
        OrderStatus oldStatus = this.status;
        this.status = newStatus;
        System.out.println(">> Order " + id + ": " + oldStatus + " -> " + newStatus);
        DatabaseManager.getInstance().logEvent(
                "Order " + id + ": " + oldStatus + " -> " + newStatus);
        notifyObservers(oldStatus, newStatus);   // broadcast to all listeners
    }

    public String getId() { return id; }
    public String getCustomer() { return customer; }
    public String getItem() { return item; }
    public int getQuantity() { return quantity; }
    public double getTotal() { return total; }
    public OrderStatus getStatus() { return status; }
    public String getPaymentMethod() { return paymentMethod; }

    @Override
    public String toString() {
        DatabaseManager db = DatabaseManager.getInstance();
        return String.format("%-9s %-14s %-20s x%-3d %-13s %-11s %s",
                id, customer, item, quantity, db.money(total), status,
                paymentMethod == null ? "-" : paymentMethod + " (" + transactionId + ")");
    }
}

// ============================================================
//  PIPELINE - connects Factory + Singleton + Observer
// ============================================================
class OrderPipelineService {
    private final DatabaseManager db = DatabaseManager.getInstance();  // Singleton
    private final List<OrderObserver> defaultObservers = new ArrayList<>();

    public OrderPipelineService() {
        defaultObservers.add(new LogisticsListener());
        defaultObservers.add(new InvoicingListener());
        defaultObservers.add(new EmailListener());
    }

    public Order placeOrder(String customer, String item, int quantity, double unitPrice,
                            String paymentType, String paymentDetail) {
        Order order = new Order(db.nextOrderId(), customer, item, quantity, unitPrice);
        for (OrderObserver observer : defaultObservers) {
            order.addObserver(observer);          // Observer wiring
        }

        // Factory creates the handler - pipeline never uses "new" for payments
        PaymentHandler handler = PaymentFactory.create(paymentType);
        System.out.println("Processing " + handler.methodName() + " payment of "
                + db.money(order.getTotal()) + " ...");
        PaymentResult result = handler.pay(order.getTotal(), paymentDetail);

        if (!result.isSuccess()) {
            System.out.println("Payment FAILED: " + result.getDetail());
            System.out.println("Order " + order.getId() + " was NOT placed.");
            return null;
        }
        System.out.println("Payment SUCCESS: " + result.getDetail()
                + " | Txn: " + result.getTransactionId());
        db.saveOrder(order);                       // Singleton database
        order.markPaid(handler.methodName(), result.getTransactionId());
        return order;
    }
}

// ============================================================
//  Interactive demo application
// ============================================================
public class OrderPipeline {

    private static final Scanner sc = new Scanner(System.in);
    private static final DatabaseManager db = DatabaseManager.getInstance();
    private static final OrderPipelineService pipeline = new OrderPipelineService();

    public static void main(String[] args) {
        banner();
        loadDemoOrders();

        boolean running = true;
        while (running) {
            menu();
            int choice = readInt("Enter your choice: ");
            System.out.println();
            switch (choice) {
                case 1 -> placeOrder();
                case 2 -> viewOrders();
                case 3 -> advanceOrder();
                case 4 -> cancelOrder();
                case 5 -> viewEventLog();
                case 6 -> singletonProof();
                case 7 -> changeTaxRate();
                case 8 -> report();
                case 0 -> {
                    running = false;
                    System.out.println("Thank you for using the Order Pipeline. Goodbye!");
                }
                default -> System.out.println("Invalid choice. Please enter a number from 0 to 8.");
            }
            System.out.println();
        }
    }

    private static void banner() {
        System.out.println("==============================================================");
        System.out.println("        ORDER MANAGEMENT PIPELINE");
        System.out.println("        " + db.getStoreName() + "  |  Tax (GST): "
                + (int) (db.getTaxRate() * 100) + "%");
        System.out.println("        Factory + Singleton + Observer patterns");
        System.out.println("==============================================================");
    }

    private static void loadDemoOrders() {
        System.out.println("Loading 2 demo orders...");
        pipeline.placeOrder("Asha", "Wireless Headphones", 1, 2999, "UPI", "asha@okhdfc");
        pipeline.placeOrder("Ravi", "Mechanical Keyboard", 2, 3499, "CreditCard", "4111 1111 1111 1111");
        System.out.println();
    }

    private static void menu() {
        System.out.println("--------------------------------------------------------------");
        System.out.println("  1. Place new order (choose payment method)");
        System.out.println("  2. View all orders");
        System.out.println("  3. Advance order status (PACKED -> SHIPPED -> DELIVERED)");
        System.out.println("  4. Cancel order");
        System.out.println("  5. Event log (observer notifications)");
        System.out.println("  6. Singleton proof");
        System.out.println("  7. Change tax rate (singleton config)");
        System.out.println("  8. Sales report");
        System.out.println("  0. Exit");
        System.out.println("--------------------------------------------------------------");
    }

    // ---------- 1. Place order ----------
    private static void placeOrder() {
        System.out.println("Press Enter to accept the sample value in [brackets].");
        String customer = readText("Customer name [Meera]: ", "Meera");
        String item = readText("Item name [Smart Watch]: ", "Smart Watch");
        int quantity = readInt("Quantity [1]: ", 1);
        double price = readAmount("Unit price (Rs.) [4999]: ", 4999.0);

        List<String> methods = PaymentFactory.availableMethods();
        System.out.println("Payment methods (created by PaymentFactory):");
        for (int i = 0; i < methods.size(); i++) {
            System.out.println("  " + (i + 1) + ". " + methods.get(i));
        }
        int pick = readInt("Choose payment method [2 = UPI]: ", 2);
        if (pick < 1 || pick > methods.size()) {
            System.out.println("Invalid payment method.");
            return;
        }
        String type = methods.get(pick - 1);
        String detail = readText(paymentHint(type) + ": ", sampleDetail(type));

        try {
            Order order = pipeline.placeOrder(customer, item, quantity, price, type, detail);
            if (order != null) {
                System.out.println("Order placed successfully:");
                System.out.println("  " + order);
            }
        } catch (IllegalArgumentException e) {
            System.out.println("Could not place order: " + e.getMessage());
        }
    }

    private static String paymentHint(String type) {
        return switch (type) {
            case "CREDITCARD" -> "Card number (16 digits) [4111 1111 1111 1111]";
            case "UPI" -> "UPI id [meera@okaxis]";
            case "PAYPAL" -> "PayPal email [meera@example.com]";
            default -> "Crypto wallet address [0x1234567890abcdef1234567890]";
        };
    }

    private static String sampleDetail(String type) {
        return switch (type) {
            case "CREDITCARD" -> "4111 1111 1111 1111";
            case "UPI" -> "meera@okaxis";
            case "PAYPAL" -> "meera@example.com";
            default -> "0x1234567890abcdef1234567890";
        };
    }

    // ---------- 2. View ----------
    private static void viewOrders() {
        if (db.allOrders().isEmpty()) {
            System.out.println("No orders yet.");
            return;
        }
        System.out.printf("%-9s %-14s %-20s %-5s %-13s %-11s %s%n",
                "ORDER", "CUSTOMER", "ITEM", "QTY", "TOTAL", "STATUS", "PAYMENT");
        System.out.println("----------------------------------------------------------------------");
        for (Order o : db.allOrders()) System.out.println(o);
    }

    // ---------- 3 / 4. Advance & cancel ----------
    private static Order askOrder() {
        viewOrders();
        String id = readText("Enter order id (e.g. ORD-1001): ", null);
        Order order = db.findOrder(id);
        if (order == null) System.out.println("Order not found: " + id);
        return order;
    }

    private static void advanceOrder() {
        Order order = askOrder();
        if (order == null) return;
        try {
            order.advance();   // observers are notified automatically
        } catch (IllegalStateException e) {
            System.out.println(e.getMessage());
        }
    }

    private static void cancelOrder() {
        Order order = askOrder();
        if (order == null) return;
        try {
            order.cancel();
        } catch (IllegalStateException e) {
            System.out.println(e.getMessage());
        }
    }

    // ---------- 5. Event log ----------
    private static void viewEventLog() {
        if (db.eventLog().isEmpty()) {
            System.out.println("No events yet.");
            return;
        }
        System.out.println("--- Event Log (every observer notification) ---");
        int i = 1;
        for (String event : db.eventLog()) {
            System.out.println(i++ + ". " + event);
        }
    }

    // ---------- 6. Singleton proof ----------
    private static void singletonProof() {
        DatabaseManager a = DatabaseManager.getInstance();
        DatabaseManager b = DatabaseManager.getInstance();
        DatabaseManager c = DatabaseManager.getInstance();
        System.out.println("getInstance() called 3 times:");
        System.out.println("  1st call hashCode: " + System.identityHashCode(a));
        System.out.println("  2nd call hashCode: " + System.identityHashCode(b));
        System.out.println("  3rd call hashCode: " + System.identityHashCode(c));
        System.out.println("  Same object? " + (a == b && b == c)
                + "  <- only ONE DatabaseManager exists in the whole app");
        System.out.println("  Shared config: " + a.getStoreName()
                + ", tax " + (int) (a.getTaxRate() * 100) + "%, orders stored: "
                + a.allOrders().size());
    }

    // ---------- 7. Config change ----------
    private static void changeTaxRate() {
        System.out.println("Current tax rate: " + (int) (db.getTaxRate() * 100) + "%");
        double percent = readAmount("New tax rate in % (e.g. 12): ", null);
        try {
            db.setTaxRate(percent / 100.0);
            System.out.println("Tax rate updated to " + percent
                    + "% in the singleton config. New orders will use this rate.");
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
        }
    }

    // ---------- 8. Report ----------
    private static void report() {
        if (db.allOrders().isEmpty()) {
            System.out.println("No orders yet.");
            return;
        }
        System.out.println("--- Sales Report (" + db.getStoreName() + ") ---");
        double revenue = 0;
        for (OrderStatus status : OrderStatus.values()) {
            int count = 0;
            double total = 0;
            for (Order o : db.allOrders()) {
                if (o.getStatus() == status) {
                    count++;
                    total += o.getTotal();
                }
            }
            if (count > 0) {
                System.out.printf("  %-10s %3d order(s)   %s%n", status, count, db.money(total));
            }
            if (status != OrderStatus.CANCELLED) revenue += total;
        }
        System.out.println("  ----------------------------------");
        System.out.println("  Total orders : " + db.allOrders().size());
        System.out.println("  Revenue (excl. cancelled): " + db.money(revenue));
        System.out.println("  Observer events fired    : " + db.eventLog().size());
    }

    // ---------- Input helpers (crash-proof) ----------
    private static String readLine() {
        if (!sc.hasNextLine()) {
            System.out.println("\nInput ended. Goodbye!");
            System.exit(0);
        }
        return sc.nextLine().trim();
    }

    private static String readText(String prompt, String defaultValue) {
        while (true) {
            System.out.print(prompt);
            String s = readLine();
            if (!s.isEmpty()) return s;
            if (defaultValue != null) return defaultValue;
            System.out.println("Input cannot be empty. Try again.");
        }
    }

    private static int readInt(String prompt) { return readInt(prompt, null); }

    private static int readInt(String prompt, Integer defaultValue) {
        while (true) {
            System.out.print(prompt);
            String s = readLine();
            if (s.isEmpty() && defaultValue != null) return defaultValue;
            try {
                return Integer.parseInt(s);
            } catch (NumberFormatException e) {
                System.out.println("Please enter a whole number.");
            }
        }
    }

    private static double readAmount(String prompt, Double defaultValue) {
        while (true) {
            System.out.print(prompt);
            String s = readLine();
            if (s.isEmpty() && defaultValue != null) return defaultValue;
            try {
                return Double.parseDouble(s);
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid number.");
            }
        }
    }
}
