import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Scanner;

// ============================================================
//  EXTENSIBLE NOTIFICATION DISPATCH ENGINE  -  ALL IN ONE FILE
//  Sends alerts via Email, SMS, Slack and WhatsApp (simulated).
//  New channels plug in WITHOUT touching the core sender code.
//
//  How each SOLID principle is followed:
//   S - Single Responsibility : Message, Contact, Channel,
//       Formatter, Logger and Service each do ONE job.
//   O - Open/Closed           : add a channel = write ONE new class
//       + register it. NotificationService never changes.
//       (See TelegramChannel at the bottom - plugged in live
//        from menu option 4, zero core code modified.)
//   L - Liskov Substitution   : every channel can replace any other
//       through the NotificationChannel interface safely.
//   I - Interface Segregation : small interfaces - a channel only
//       implements send(); formatting and logging are separate.
//   D - Dependency Inversion  : NotificationService depends on the
//       NotificationChannel ABSTRACTION, not on Email/SMS classes.
//       Channels are passed in from outside (Dependency Injection).
//
//  Run:  javac NotificationEngine.java
//        java NotificationEngine
//
//  Note: sending is SIMULATED (printed on screen). Real Email/SMS/
//  WhatsApp sending needs provider accounts and API keys, which
//  the problem statement does not give.
// ============================================================

enum Priority { LOW, NORMAL, HIGH, URGENT }

// ---------------- The message being sent (SRP: data only) ----------------
class NotificationMessage {
    private String title;
    private String body;
    private Priority priority;

    public NotificationMessage(String title, String body, Priority priority) {
        if (title == null || title.isBlank())
            throw new IllegalArgumentException("Title cannot be empty");
        if (body == null || body.isBlank())
            throw new IllegalArgumentException("Message body cannot be empty");
        this.title = title;
        this.body = body;
        this.priority = (priority == null) ? Priority.NORMAL : priority;
    }

    public String getTitle() { return title; }
    public String getBody() { return body; }
    public Priority getPriority() { return priority; }
}

// ---------------- Who receives it, on every channel ----------------
class Contact {
    private String name;
    private String email;
    private String phone;      // SMS
    private String slack;      // #channel or @user
    private String whatsapp;
    private String telegram;   // used only if Telegram channel is plugged in

    public Contact(String name, String email, String phone,
                   String slack, String whatsapp, String telegram) {
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.slack = slack;
        this.whatsapp = whatsapp;
        this.telegram = telegram;
    }

    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getSlack() { return slack; }
    public String getWhatsapp() { return whatsapp; }
    public String getTelegram() { return telegram; }
}

// ---------------- Result of one delivery attempt ----------------
class DeliveryResult {
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");

    private String channel;
    private String recipient;
    private boolean success;
    private String detail;
    private String time;

    public DeliveryResult(String channel, String recipient, boolean success, String detail) {
        this.channel = channel;
        this.recipient = recipient;
        this.success = success;
        this.detail = detail;
        this.time = LocalDateTime.now().format(TIME);
    }

    public String getChannel() { return channel; }
    public boolean isSuccess() { return success; }

    @Override
    public String toString() {
        return String.format("[%s] %-9s -> %-24s %s  %s",
                time, channel, recipient,
                success ? "DELIVERED" : "FAILED   ", detail);
    }
}

// ---------------- Small, focused interfaces (ISP) ----------------
interface NotificationChannel {
    String name();
    DeliveryResult send(NotificationMessage message, Contact contact);
}

interface MessageFormatter {
    String format(NotificationMessage message, String channelName);
}

interface NotificationLogger {
    void log(DeliveryResult result);
    List<DeliveryResult> history();
}

// ---------------- Formatter + Logger implementations ----------------
class SimpleFormatter implements MessageFormatter {
    @Override
    public String format(NotificationMessage m, String channelName) {
        String tag = (m.getPriority() == Priority.HIGH || m.getPriority() == Priority.URGENT)
                ? "[" + m.getPriority() + "] " : "";
        return tag + m.getTitle() + " - " + m.getBody();
    }
}

class InMemoryLogger implements NotificationLogger {
    private final List<DeliveryResult> results = new ArrayList<>();

    @Override public void log(DeliveryResult result) { results.add(result); }
    @Override public List<DeliveryResult> history() {
        return Collections.unmodifiableList(results);
    }
}

// ---------------- Shared channel behaviour ----------------
// Template method: validate -> format -> deliver.
// Each child class only says HOW to validate and HOW to deliver.
abstract class BaseChannel implements NotificationChannel {
    protected final MessageFormatter formatter;   // injected, not created here

    protected BaseChannel(MessageFormatter formatter) {
        this.formatter = formatter;
    }

    protected abstract String recipientOf(Contact contact);
    protected abstract String validate(String recipient); // null = OK, else error
    protected abstract String deliver(String text, NotificationMessage m, Contact c);

    @Override
    public final DeliveryResult send(NotificationMessage message, Contact contact) {
        String recipient = recipientOf(contact);
        String error = validate(recipient);
        if (error != null) {
            return new DeliveryResult(name(), String.valueOf(recipient), false, error);
        }
        String text = formatter.format(message, name());
        String detail = deliver(text, message, contact);
        return new DeliveryResult(name(), recipient, true, detail);
    }

    protected static boolean isPhone(String s) {
        if (s == null) return false;
        String digits = s.replaceAll("[+\\s-]", "");
        return digits.matches("\\d{10,15}");
    }
}

// ---------------- The 4 channels from the problem ----------------
class EmailChannel extends BaseChannel {
    public EmailChannel(MessageFormatter f) { super(f); }
    @Override public String name() { return "Email"; }
    @Override protected String recipientOf(Contact c) { return c.getEmail(); }
    @Override protected String validate(String email) {
        if (email == null || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))
            return "Invalid email address";
        return null;
    }
    @Override protected String deliver(String text, NotificationMessage m, Contact c) {
        System.out.println("   [Email]    To: " + c.getEmail() + " | Subject: " + m.getTitle());
        System.out.println("              " + text);
        return "Email sent (simulated)";
    }
}

class SmsChannel extends BaseChannel {
    public SmsChannel(MessageFormatter f) { super(f); }
    @Override public String name() { return "SMS"; }
    @Override protected String recipientOf(Contact c) { return c.getPhone(); }
    @Override protected String validate(String phone) {
        return isPhone(phone) ? null : "Invalid mobile number (need 10-15 digits)";
    }
    @Override protected String deliver(String text, NotificationMessage m, Contact c) {
        String sms = text.length() > 160 ? text.substring(0, 157) + "..." : text;
        System.out.println("   [SMS]      To: " + c.getPhone() + " | " + sms);
        return "SMS sent (simulated, " + sms.length() + " chars)";
    }
}

class SlackChannel extends BaseChannel {
    public SlackChannel(MessageFormatter f) { super(f); }
    @Override public String name() { return "Slack"; }
    @Override protected String recipientOf(Contact c) { return c.getSlack(); }
    @Override protected String validate(String slack) {
        if (slack == null || !(slack.startsWith("#") || slack.startsWith("@")) || slack.length() < 2)
            return "Slack target must start with # (channel) or @ (user)";
        return null;
    }
    @Override protected String deliver(String text, NotificationMessage m, Contact c) {
        System.out.println("   [Slack]    " + c.getSlack() + " | " + text);
        return "Slack message posted (simulated)";
    }
}

class WhatsAppChannel extends BaseChannel {
    public WhatsAppChannel(MessageFormatter f) { super(f); }
    @Override public String name() { return "WhatsApp"; }
    @Override protected String recipientOf(Contact c) { return c.getWhatsapp(); }
    @Override protected String validate(String number) {
        return isPhone(number) ? null : "Invalid WhatsApp number (need 10-15 digits)";
    }
    @Override protected String deliver(String text, NotificationMessage m, Contact c) {
        System.out.println("   [WhatsApp] To: " + c.getWhatsapp() + " | " + text);
        return "WhatsApp message sent (simulated)";
    }
}

// ============================================================
//  PLUG-IN PROOF (Open/Closed Principle):
//  This Telegram channel was added WITHOUT changing even one
//  line of NotificationService below. New channel = new class
//  + registerChannel(). That is the whole point of the design.
// ============================================================
class TelegramChannel extends BaseChannel {
    public TelegramChannel(MessageFormatter f) { super(f); }
    @Override public String name() { return "Telegram"; }
    @Override protected String recipientOf(Contact c) { return c.getTelegram(); }
    @Override protected String validate(String username) {
        if (username == null || !username.startsWith("@") || username.length() < 3)
            return "Telegram username must start with @";
        return null;
    }
    @Override protected String deliver(String text, NotificationMessage m, Contact c) {
        System.out.println("   [Telegram] To: " + c.getTelegram() + " | " + text);
        return "Telegram message sent (simulated)";
    }
}

// ---------------- Core service (DIP + Dependency Injection) ----------------
// It knows ONLY the NotificationChannel interface. It does not know
// Email, SMS, Slack or WhatsApp exist - so it never needs editing
// when a channel is added or removed.
class NotificationService {
    private final List<NotificationChannel> channels;
    private final NotificationLogger logger;

    // Dependency Injection: channels + logger are GIVEN to the service,
    // the service does not create them itself.
    public NotificationService(List<NotificationChannel> channels, NotificationLogger logger) {
        this.channels = new ArrayList<>(channels);
        this.logger = logger;
    }

    // Plug in a new channel at runtime - core code stays untouched (OCP).
    public boolean registerChannel(NotificationChannel channel) {
        for (NotificationChannel c : channels) {
            if (c.name().equalsIgnoreCase(channel.name())) return false;
        }
        channels.add(channel);
        return true;
    }

    public List<NotificationChannel> channels() {
        return Collections.unmodifiableList(channels);
    }

    public List<DeliveryResult> sendToAll(NotificationMessage message, Contact contact) {
        List<DeliveryResult> results = new ArrayList<>();
        for (NotificationChannel channel : channels) {   // polymorphism
            DeliveryResult r = channel.send(message, contact);
            logger.log(r);
            results.add(r);
        }
        return results;
    }

    public DeliveryResult sendVia(String channelName, NotificationMessage message, Contact contact) {
        for (NotificationChannel channel : channels) {
            if (channel.name().equalsIgnoreCase(channelName)) {
                DeliveryResult r = channel.send(message, contact);
                logger.log(r);
                return r;
            }
        }
        DeliveryResult r = new DeliveryResult(channelName, "-", false, "Channel not registered");
        logger.log(r);
        return r;
    }
}

// ---------------- Interactive demo application ----------------
public class NotificationEngine {

    private static final Scanner sc = new Scanner(System.in);
    private static NotificationService service;
    private static InMemoryLogger logger;
    private static MessageFormatter formatter;

    public static void main(String[] args) {
        // ---- Dependency Injection happens HERE, in one place ----
        formatter = new SimpleFormatter();
        logger = new InMemoryLogger();
        List<NotificationChannel> channels = new ArrayList<>();
        channels.add(new EmailChannel(formatter));
        channels.add(new SmsChannel(formatter));
        channels.add(new SlackChannel(formatter));
        channels.add(new WhatsAppChannel(formatter));
        service = new NotificationService(channels, logger);
        // --------------------------------------------------------

        banner();
        boolean running = true;
        while (running) {
            menu();
            int choice = readInt("Enter your choice: ");
            System.out.println();
            switch (choice) {
                case 1 -> quickDemo();
                case 2 -> customBroadcast();
                case 3 -> sendViaOneChannel();
                case 4 -> plugInTelegram();
                case 5 -> viewChannels();
                case 6 -> viewHistory();
                case 7 -> deliveryReport();
                case 0 -> {
                    running = false;
                    System.out.println("Thank you for using the Notification Engine. Goodbye!");
                }
                default -> System.out.println("Invalid choice. Please enter a number from 0 to 7.");
            }
            System.out.println();
        }
    }

    private static void banner() {
        System.out.println("==============================================================");
        System.out.println("        NOTIFICATION DISPATCH ENGINE");
        System.out.println("        Email | SMS | Slack | WhatsApp  (+ plug-ins)");
        System.out.println("        SOLID principles + Dependency Injection");
        System.out.println("==============================================================");
    }

    private static void menu() {
        System.out.println("--------------------------------------------------------------");
        System.out.println("  1. Quick demo - sample alert to ALL channels");
        System.out.println("  2. Custom alert to ALL channels (your input)");
        System.out.println("  3. Send via ONE channel");
        System.out.println("  4. Plug in NEW channel (Telegram) - Open/Closed demo");
        System.out.println("  5. View registered channels");
        System.out.println("  6. Delivery history");
        System.out.println("  7. Delivery report");
        System.out.println("  0. Exit");
        System.out.println("--------------------------------------------------------------");
    }

    // ---------- 1. Quick demo ----------
    private static void quickDemo() {
        Contact demo = new Contact("Asha", "asha@example.com", "9876543210",
                "#general", "9876543210", "@asha");
        NotificationMessage msg = new NotificationMessage(
                "Server Alert", "CPU usage crossed 90% on production server.", Priority.HIGH);
        System.out.println("Sending sample alert to all " + service.channels().size() + " channels...");
        printResults(service.sendToAll(msg, demo));
    }

    // ---------- 2. Custom broadcast ----------
    private static void customBroadcast() {
        System.out.println("Press Enter to accept the sample value in [brackets].");
        String name = readText("Contact name [Asha]: ", "Asha");
        String email = readText("Email [asha@example.com]: ", "asha@example.com");
        String phone = readText("Mobile for SMS [9876543210]: ", "9876543210");
        String slack = readText("Slack channel/user [#general]: ", "#general");
        String whatsapp = readText("WhatsApp number [9876543210]: ", "9876543210");
        String telegram = "@asha";
        if (isRegistered("Telegram")) {
            telegram = readText("Telegram username [@asha]: ", "@asha");
        }
        String title = readText("Alert title: ", null);
        String body = readText("Alert message: ", null);
        Priority priority = readPriority();

        try {
            Contact contact = new Contact(name, email, phone, slack, whatsapp, telegram);
            NotificationMessage msg = new NotificationMessage(title, body, priority);
            System.out.println("\nDispatching to all channels...");
            printResults(service.sendToAll(msg, contact));
        } catch (IllegalArgumentException e) {
            System.out.println("Could not send: " + e.getMessage());
        }
    }

    // ---------- 3. One channel ----------
    private static void sendViaOneChannel() {
        viewChannels();
        int pick = readInt("Choose channel number: ");
        List<NotificationChannel> list = service.channels();
        if (pick < 1 || pick > list.size()) {
            System.out.println("Invalid channel number.");
            return;
        }
        String channel = list.get(pick - 1).name();
        String recipient = readText("Recipient for " + channel + " " + recipientHint(channel) + ": ", null);
        String title = readText("Alert title: ", null);
        String body = readText("Alert message: ", null);
        Priority priority = readPriority();

        // Build a contact with only this channel's address filled.
        Contact contact = switch (channel) {
            case "Email" -> new Contact("", recipient, "", "", "", "");
            case "SMS" -> new Contact("", "", recipient, "", "", "");
            case "Slack" -> new Contact("", "", "", recipient, "", "");
            case "WhatsApp" -> new Contact("", "", "", "", recipient, "");
            default -> new Contact("", "", "", "", "", recipient); // Telegram etc.
        };
        try {
            DeliveryResult r = service.sendVia(channel,
                    new NotificationMessage(title, body, priority), contact);
            System.out.println(r);
        } catch (IllegalArgumentException e) {
            System.out.println("Could not send: " + e.getMessage());
        }
    }

    private static String recipientHint(String channel) {
        return switch (channel) {
            case "Email" -> "(e.g. asha@example.com)";
            case "SMS", "WhatsApp" -> "(e.g. 9876543210)";
            case "Slack" -> "(e.g. #general or @asha)";
            default -> "(e.g. @asha)";
        };
    }

    // ---------- 4. Plug in a new channel live ----------
    private static void plugInTelegram() {
        if (isRegistered("Telegram")) {
            System.out.println("Telegram channel is already plugged in.");
            return;
        }
        boolean added = service.registerChannel(new TelegramChannel(formatter));
        System.out.println(added
                ? "Telegram channel plugged in successfully!\n"
                  + "Notice: NotificationService code was NOT changed - this is the\n"
                  + "Open/Closed Principle. Now try option 1 or 2 again: the alert\n"
                  + "will go to 5 channels instead of 4."
                : "Could not plug in Telegram channel.");
    }

    private static boolean isRegistered(String name) {
        for (NotificationChannel c : service.channels()) {
            if (c.name().equalsIgnoreCase(name)) return true;
        }
        return false;
    }

    // ---------- 5 / 6 / 7. Views ----------
    private static void viewChannels() {
        System.out.println("Registered channels (" + service.channels().size() + "):");
        int i = 1;
        for (NotificationChannel c : service.channels()) {
            System.out.println("  " + i++ + ". " + c.name());
        }
    }

    private static void viewHistory() {
        if (logger.history().isEmpty()) {
            System.out.println("No notifications sent yet. Try option 1.");
            return;
        }
        System.out.println("--- Delivery History ---");
        for (DeliveryResult r : logger.history()) System.out.println(r);
    }

    private static void deliveryReport() {
        if (logger.history().isEmpty()) {
            System.out.println("No notifications sent yet. Try option 1.");
            return;
        }
        System.out.println("--- Delivery Report ---");
        int totalOk = 0, totalFail = 0;
        for (NotificationChannel c : service.channels()) {
            int ok = 0, fail = 0;
            for (DeliveryResult r : logger.history()) {
                if (r.getChannel().equalsIgnoreCase(c.name())) {
                    if (r.isSuccess()) ok++; else fail++;
                }
            }
            totalOk += ok;
            totalFail += fail;
            System.out.printf("  %-10s delivered: %-3d failed: %-3d%n", c.name(), ok, fail);
        }
        System.out.println("  ----------------------------------");
        System.out.println("  TOTAL      delivered: " + totalOk + "   failed: " + totalFail);
    }

    private static void printResults(List<DeliveryResult> results) {
        System.out.println("--- Delivery results ---");
        int ok = 0;
        for (DeliveryResult r : results) {
            System.out.println(r);
            if (r.isSuccess()) ok++;
        }
        System.out.println(ok + " of " + results.size() + " channels delivered.");
    }

    // ---------- Input helpers (crash-proof) ----------
    private static Priority readPriority() {
        int p = readInt("Priority: 1.LOW 2.NORMAL 3.HIGH 4.URGENT [2]: ", 2);
        return switch (p) {
            case 1 -> Priority.LOW;
            case 3 -> Priority.HIGH;
            case 4 -> Priority.URGENT;
            default -> Priority.NORMAL;
        };
    }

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
}
