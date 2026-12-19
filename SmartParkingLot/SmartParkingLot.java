import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

// ============================================================
//  SMART PARKING LOT  -  Low-Level Design (LLD), ALL IN ONE FILE
//  Multi-floor parking for Motorcycles, Compact Cars,
//  Large SUVs and Electric Vehicles (EV with charging).
//
//  Main classes (clean modularity):
//   Vehicle        - plate number + type
//   ParkingSpot    - one slot, knows which vehicle fits in it
//   ParkingFloor   - one floor, holds many spots
//   Ticket         - entry proof, entry time, fee on exit
//   PricingStrategy- HOW the fee is calculated (dynamic rate)
//   ParkingLot     - allocation algorithm + park / exit logic
//
//  Allocation algorithm (best-fit):
//   Give the SMALLEST suitable spot on the LOWEST floor.
//   Example: a motorcycle gets a motorcycle spot first, so big
//   spots stay free for SUVs. An EV always gets a charging spot.
//
//  Dynamic hourly rate:
//   Base rate by vehicle type + peak-hour multiplier (5-9 PM)
//   + surge multiplier when the lot is more than 80% full
//   + EV charging fee per hour.
//
//  Run:  javac SmartParkingLot.java
//        java SmartParkingLot
//  Menu option 7 runs the built-in test cases.
//
//  Note: rates are assumed values (problem gives none):
//  Motorcycle Rs.20/hr, Compact Rs.50/hr, Large Rs.80/hr,
//  EV Rs.60/hr + Rs.30/hr charging. Time is a simulated clock.
// ============================================================

enum VehicleType { MOTORCYCLE, COMPACT, LARGE, ELECTRIC }

enum SpotType { MOTORCYCLE, COMPACT, LARGE, EV }

// ---------------- Vehicle ----------------
class Vehicle {
    private String plateNumber;
    private VehicleType type;

    public Vehicle(String plateNumber, VehicleType type) {
        if (plateNumber == null || plateNumber.isBlank())
            throw new IllegalArgumentException("Plate number cannot be empty");
        this.plateNumber = plateNumber.trim().toUpperCase();
        this.type = type;
    }

    public String getPlateNumber() { return plateNumber; }
    public VehicleType getType() { return type; }
}

// ---------------- One parking slot ----------------
class ParkingSpot {
    private String id;              // e.g. F1-C3
    private int floor;
    private SpotType type;
    private Vehicle parkedVehicle;  // null = free

    public ParkingSpot(String id, int floor, SpotType type) {
        this.id = id;
        this.floor = floor;
        this.type = type;
    }

    public boolean isFree() { return parkedVehicle == null; }
    public String getId() { return id; }
    public int getFloor() { return floor; }
    public SpotType getType() { return type; }
    public Vehicle getParkedVehicle() { return parkedVehicle; }

    // Which vehicle fits in which spot?
    public boolean canFit(Vehicle vehicle) {
        if (!isFree()) return false;
        return switch (vehicle.getType()) {
            case MOTORCYCLE -> true;                              // fits anywhere
            case COMPACT -> type == SpotType.COMPACT || type == SpotType.LARGE;
            case LARGE -> type == SpotType.LARGE;                 // SUV needs big spot
            case ELECTRIC -> type == SpotType.EV;                 // EV needs charger
        };
    }

    // Smaller rank = smaller spot. Best-fit picks the smallest suitable.
    public int sizeRank() {
        return switch (type) {
            case MOTORCYCLE -> 1;
            case COMPACT -> 2;
            case EV -> 3;
            case LARGE -> 4;
        };
    }

    public void park(Vehicle vehicle) { this.parkedVehicle = vehicle; }
    public void vacate() { this.parkedVehicle = null; }
}

// ---------------- One floor ----------------
class ParkingFloor {
    private int floorNumber;
    private List<ParkingSpot> spots = new ArrayList<>();

    public ParkingFloor(int floorNumber) { this.floorNumber = floorNumber; }

    public void addSpot(ParkingSpot spot) { spots.add(spot); }
    public int getFloorNumber() { return floorNumber; }
    public List<ParkingSpot> getSpots() { return spots; }

    public long freeCount() {
        return spots.stream().filter(ParkingSpot::isFree).count();
    }
}

// ---------------- Ticket ----------------
class Ticket {
    private String id;
    private Vehicle vehicle;
    private ParkingSpot spot;
    private double entryHour;    // simulated clock, e.g. 9.5 = 9:30 AM
    private double exitHour = -1;
    private double fee = 0;

    public Ticket(String id, Vehicle vehicle, ParkingSpot spot, double entryHour) {
        this.id = id;
        this.vehicle = vehicle;
        this.spot = spot;
        this.entryHour = entryHour;
    }

    public String getId() { return id; }
    public Vehicle getVehicle() { return vehicle; }
    public ParkingSpot getSpot() { return spot; }
    public double getEntryHour() { return entryHour; }
    public boolean isActive() { return exitHour < 0; }
    public double getFee() { return fee; }

    public void close(double exitHour, double fee) {
        this.exitHour = exitHour;
        this.fee = fee;
    }

    public static String formatTime(double hour) {
        int h = (int) hour % 24;
        int m = (int) Math.round((hour - Math.floor(hour)) * 60);
        if (m == 60) { m = 0; h = (h + 1) % 24; }
        String ampm = h < 12 ? "AM" : "PM";
        int display = h % 12 == 0 ? 12 : h % 12;
        return String.format("%d:%02d %s", display, m, ampm);
    }

    @Override
    public String toString() {
        return "Ticket " + id + " | " + vehicle.getPlateNumber()
                + " (" + vehicle.getType() + ") | Spot " + spot.getId()
                + " (Floor " + spot.getFloor() + ") | Entry " + formatTime(entryHour)
                + (isActive() ? " | ACTIVE"
                              : " | Exit " + formatTime(exitHour)
                                + " | Fee Rs." + String.format("%,.2f", fee));
    }
}

// ---------------- Pricing (Strategy pattern) ----------------
interface PricingStrategy {
    double calculateFee(Ticket ticket, double exitHour, double occupancyRatio);
    String describe(VehicleType type, double exitHour, double occupancyRatio);
}

class DynamicHourlyPricing implements PricingStrategy {
    private double baseRate(VehicleType type) {
        return switch (type) {
            case MOTORCYCLE -> 20;
            case COMPACT -> 50;
            case LARGE -> 80;
            case ELECTRIC -> 60;
        };
    }

    private boolean isPeak(double hour) {
        double h = hour % 24;
        return h >= 17 && h < 21;    // 5 PM - 9 PM
    }

    @Override
    public double calculateFee(Ticket ticket, double exitHour, double occupancyRatio) {
        double parkedHours = Math.max(0, exitHour - ticket.getEntryHour());
        long billableHours = Math.max(1, (long) Math.ceil(parkedHours)); // min 1 hour

        double rate = baseRate(ticket.getVehicle().getType());
        if (isPeak(exitHour)) rate *= 1.5;          // peak-hour dynamic rate
        if (occupancyRatio > 0.80) rate *= 1.25;   // surge when lot is almost full

        double fee = rate * billableHours;
        if (ticket.getVehicle().getType() == VehicleType.ELECTRIC) {
            fee += 30 * billableHours;              // EV charging fee
        }
        return fee;
    }

    @Override
    public String describe(VehicleType type, double exitHour, double occupancyRatio) {
        double rate = baseRate(type);
        StringBuilder sb = new StringBuilder("Base Rs." + (int) rate + "/hr");
        if (isPeak(exitHour)) { rate *= 1.5; sb.append(" x1.5 peak-hour"); }
        if (occupancyRatio > 0.80) { rate *= 1.25; sb.append(" x1.25 surge (>80% full)"); }
        sb.append(" = Rs.").append(String.format("%.2f", rate)).append("/hr");
        if (type == VehicleType.ELECTRIC) sb.append(" + Rs.30/hr charging");
        return sb.toString();
    }
}

// ---------------- The parking lot (allocation algorithm) ----------------
class ParkingLot {
    private List<ParkingFloor> floors = new ArrayList<>();
    private Map<String, Ticket> activeTickets = new LinkedHashMap<>();
    private PricingStrategy pricing;
    private int ticketSequence = 1000;
    private double totalRevenue = 0;

    public ParkingLot(PricingStrategy pricing) {
        this.pricing = pricing;
    }

    public void addFloor(ParkingFloor floor) { floors.add(floor); }
    public List<ParkingFloor> getFloors() { return floors; }
    public double getTotalRevenue() { return totalRevenue; }

    public int totalSpots() {
        int total = 0;
        for (ParkingFloor f : floors) total += f.getSpots().size();
        return total;
    }

    public int occupiedSpots() {
        int occupied = 0;
        for (ParkingFloor f : floors)
            for (ParkingSpot s : f.getSpots())
                if (!s.isFree()) occupied++;
        return occupied;
    }

    public double occupancyRatio() {
        return totalSpots() == 0 ? 0 : (double) occupiedSpots() / totalSpots();
    }

    // Best-fit allocation: lowest floor, smallest suitable spot.
    public ParkingSpot findSpot(Vehicle vehicle) {
        ParkingSpot best = null;
        for (ParkingFloor floor : floors) {
            for (ParkingSpot spot : floor.getSpots()) {
                if (!spot.canFit(vehicle)) continue;
                if (best == null
                        || spot.getFloor() < best.getFloor()
                        || (spot.getFloor() == best.getFloor()
                            && spot.sizeRank() < best.sizeRank())) {
                    best = spot;
                }
            }
        }
        return best;
    }

    public Ticket park(Vehicle vehicle, double entryHour) {
        for (Ticket t : activeTickets.values()) {
            if (t.getVehicle().getPlateNumber().equals(vehicle.getPlateNumber()))
                throw new IllegalStateException(
                        "Vehicle " + vehicle.getPlateNumber() + " is already parked ("
                        + t.getId() + ")");
        }
        ParkingSpot spot = findSpot(vehicle);
        if (spot == null) return null;    // lot full for this vehicle type
        spot.park(vehicle);
        Ticket ticket = new Ticket("TKT-" + (++ticketSequence), vehicle, spot, entryHour);
        activeTickets.put(ticket.getId(), ticket);
        return ticket;
    }

    public Ticket exit(String ticketIdOrPlate, double exitHour) {
        Ticket ticket = findActiveTicket(ticketIdOrPlate);
        if (ticket == null) return null;
        double fee = pricing.calculateFee(ticket, exitHour, occupancyRatio());
        ticket.close(exitHour, fee);
        ticket.getSpot().vacate();
        activeTickets.remove(ticket.getId());
        totalRevenue += fee;
        return ticket;
    }

    public Ticket findActiveTicket(String ticketIdOrPlate) {
        String key = ticketIdOrPlate.trim().toUpperCase();
        Ticket byId = activeTickets.get(key);
        if (byId != null) return byId;
        for (Ticket t : activeTickets.values()) {
            if (t.getVehicle().getPlateNumber().equals(key)) return t;
        }
        return null;
    }

    public List<Ticket> activeTickets() {
        return new ArrayList<>(activeTickets.values());
    }

    public PricingStrategy getPricing() { return pricing; }

    // Standard demo lot: 3 floors x (2 bike + 4 compact + 2 large + 2 EV)
    public static ParkingLot createDemoLot() {
        ParkingLot lot = new ParkingLot(new DynamicHourlyPricing());
        for (int f = 1; f <= 3; f++) {
            ParkingFloor floor = new ParkingFloor(f);
            for (int i = 1; i <= 2; i++)
                floor.addSpot(new ParkingSpot("F" + f + "-M" + i, f, SpotType.MOTORCYCLE));
            for (int i = 1; i <= 4; i++)
                floor.addSpot(new ParkingSpot("F" + f + "-C" + i, f, SpotType.COMPACT));
            for (int i = 1; i <= 2; i++)
                floor.addSpot(new ParkingSpot("F" + f + "-L" + i, f, SpotType.LARGE));
            for (int i = 1; i <= 2; i++)
                floor.addSpot(new ParkingSpot("F" + f + "-E" + i, f, SpotType.EV));
            lot.addFloor(floor);
        }
        return lot;
    }
}

// ============================================================
//  Interactive demo application
// ============================================================
public class SmartParkingLot {

    private static final Scanner sc = new Scanner(System.in);
    private static ParkingLot lot;
    private static double clockHour = 9.0;   // simulated clock starts 9:00 AM

    public static void main(String[] args) {
        lot = ParkingLot.createDemoLot();
        banner();
        loadDemoVehicles();

        boolean running = true;
        while (running) {
            menu();
            int choice = readInt("Enter your choice: ");
            System.out.println();
            switch (choice) {
                case 1 -> parkVehicle();
                case 2 -> exitVehicle();
                case 3 -> viewLotMap();
                case 4 -> searchVehicle();
                case 5 -> advanceClock();
                case 6 -> pricingReport();
                case 7 -> runTestCases();
                case 0 -> {
                    running = false;
                    System.out.println("Thank you for using Smart Parking Lot. Goodbye!");
                }
                default -> System.out.println("Invalid choice. Please enter a number from 0 to 7.");
            }
            System.out.println();
        }
    }

    private static void banner() {
        System.out.println("==============================================================");
        System.out.println("        SMART PARKING LOT  -  Low-Level Design");
        System.out.println("        3 floors | 30 spots | Bike / Compact / SUV / EV");
        System.out.println("        Best-fit allocation + dynamic hourly pricing");
        System.out.println("==============================================================");
    }

    private static void loadDemoVehicles() {
        System.out.println("Parking 3 demo vehicles at " + Ticket.formatTime(clockHour) + "...");
        printTicket(lot.park(new Vehicle("TN01AB1234", VehicleType.COMPACT), clockHour));
        printTicket(lot.park(new Vehicle("TN02CD5678", VehicleType.ELECTRIC), clockHour));
        printTicket(lot.park(new Vehicle("TN03EF9012", VehicleType.MOTORCYCLE), clockHour));
        System.out.println();
    }

    private static void printTicket(Ticket t) {
        if (t != null) System.out.println("  " + t);
    }

    private static void menu() {
        System.out.println("--------------------------------------------------------------");
        System.out.println("  Time now: " + Ticket.formatTime(clockHour)
                + "   |   Occupied: " + lot.occupiedSpots() + "/" + lot.totalSpots()
                + " spots");
        System.out.println("  1. Park vehicle");
        System.out.println("  2. Exit vehicle (pay fee)");
        System.out.println("  3. View parking lot map");
        System.out.println("  4. Search vehicle");
        System.out.println("  5. Advance time (simulate hours passing)");
        System.out.println("  6. Pricing & occupancy report");
        System.out.println("  7. Run test cases");
        System.out.println("  0. Exit");
        System.out.println("--------------------------------------------------------------");
    }

    // ---------- 1. Park ----------
    private static void parkVehicle() {
        System.out.println("Vehicle type: 1.Motorcycle  2.Compact Car  3.Large SUV  4.Electric (EV)");
        int pick = readInt("Choose type [2]: ", 2);
        VehicleType type = switch (pick) {
            case 1 -> VehicleType.MOTORCYCLE;
            case 3 -> VehicleType.LARGE;
            case 4 -> VehicleType.ELECTRIC;
            default -> VehicleType.COMPACT;
        };
        String plate = readText("Plate number [TN10XY9999]: ", "TN10XY9999");
        try {
            Ticket ticket = lot.park(new Vehicle(plate, type), clockHour);
            if (ticket == null) {
                System.out.println("Sorry, no suitable spot free for " + type + ". Lot is full for this type.");
            } else {
                System.out.println("Vehicle parked. Keep your ticket:");
                System.out.println("  " + ticket);
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.out.println(e.getMessage());
        }
    }

    // ---------- 2. Exit ----------
    private static void exitVehicle() {
        if (lot.activeTickets().isEmpty()) {
            System.out.println("No vehicles parked.");
            return;
        }
        for (Ticket t : lot.activeTickets()) System.out.println("  " + t);
        String key = readText("Enter ticket id or plate number: ", null);
        Ticket before = lot.findActiveTicket(key);
        if (before == null) {
            System.out.println("No active ticket found for: " + key);
            return;
        }
        String rateInfo = lot.getPricing().describe(
                before.getVehicle().getType(), clockHour, lot.occupancyRatio());
        Ticket closed = lot.exit(key, clockHour);
        double hours = Math.max(0, clockHour - closed.getEntryHour());
        System.out.println("Vehicle exited:");
        System.out.println("  " + closed);
        System.out.println("  Parked for " + String.format("%.1f", hours) + " hour(s) | Rate: " + rateInfo);
        System.out.println("  Spot " + closed.getSpot().getId() + " is now FREE.");
    }

    // ---------- 3. Map ----------
    private static void viewLotMap() {
        System.out.println("--- Parking Lot Map  ( . = free, X = occupied ) ---");
        for (ParkingFloor floor : lot.getFloors()) {
            System.out.println("Floor " + floor.getFloorNumber()
                    + "  (" + floor.freeCount() + " free)");
            for (ParkingSpot s : floor.getSpots()) {
                System.out.printf("  %-7s %-11s %s%n", s.getId(), s.getType(),
                        s.isFree() ? ". FREE"
                                   : "X " + s.getParkedVehicle().getPlateNumber()
                                     + " (" + s.getParkedVehicle().getType() + ")");
            }
        }
    }

    // ---------- 4. Search ----------
    private static void searchVehicle() {
        String plate = readText("Plate number to search: ", null);
        Ticket t = lot.findActiveTicket(plate);
        if (t == null) {
            System.out.println("Vehicle " + plate.toUpperCase() + " is not parked here.");
        } else {
            System.out.println("Found: " + t);
        }
    }

    // ---------- 5. Clock ----------
    private static void advanceClock() {
        double hours = readAmount("Advance time by how many hours? [2]: ", 2.0);
        if (hours <= 0) {
            System.out.println("Hours must be more than 0.");
            return;
        }
        clockHour += hours;
        System.out.println("Time is now " + Ticket.formatTime(clockHour)
                + ". Exit a vehicle to see the fee for the parked duration.");
        if (clockHour % 24 >= 17 && clockHour % 24 < 21) {
            System.out.println("Peak hours (5-9 PM): dynamic rate x1.5 is active.");
        }
    }

    // ---------- 6. Report ----------
    private static void pricingReport() {
        System.out.println("--- Pricing & Occupancy Report ---");
        System.out.println("Time: " + Ticket.formatTime(clockHour)
                + " | Occupied: " + lot.occupiedSpots() + "/" + lot.totalSpots()
                + " (" + (int) (lot.occupancyRatio() * 100) + "%)");
        for (VehicleType type : VehicleType.values()) {
            System.out.printf("  %-11s %s%n", type,
                    lot.getPricing().describe(type, clockHour, lot.occupancyRatio()));
        }
        System.out.println("  Total revenue collected: Rs."
                + String.format("%,.2f", lot.getTotalRevenue()));
    }

    // ---------- 7. Built-in test cases ----------
    private static void runTestCases() {
        System.out.println("--- Running Test Cases (separate test lot) ---");
        int passed = 0, total = 0;

        // Small test lot: 1 floor, 1 compact + 1 large + 1 EV spot
        ParkingLot test = new ParkingLot(new DynamicHourlyPricing());
        ParkingFloor floor = new ParkingFloor(1);
        floor.addSpot(new ParkingSpot("F1-C1", 1, SpotType.COMPACT));
        floor.addSpot(new ParkingSpot("F1-L1", 1, SpotType.LARGE));
        floor.addSpot(new ParkingSpot("F1-E1", 1, SpotType.EV));
        test.addFloor(floor);

        // Test 1: compact car gets compact spot (best-fit, saves large spot)
        total++;
        Ticket t1 = test.park(new Vehicle("TEST01", VehicleType.COMPACT), 9.0);
        passed += check("Compact car gets compact spot (best-fit)",
                t1 != null && t1.getSpot().getType() == SpotType.COMPACT);

        // Test 2: large SUV gets large spot
        total++;
        Ticket t2 = test.park(new Vehicle("TEST02", VehicleType.LARGE), 9.0);
        passed += check("Large SUV gets large spot",
                t2 != null && t2.getSpot().getType() == SpotType.LARGE);

        // Test 3: EV gets charging spot
        total++;
        Ticket t3 = test.park(new Vehicle("TEST03", VehicleType.ELECTRIC), 9.0);
        passed += check("EV gets EV charging spot",
                t3 != null && t3.getSpot().getType() == SpotType.EV);

        // Test 4: lot full for compact -> rejected (null ticket)
        total++;
        Ticket t4 = test.park(new Vehicle("TEST04", VehicleType.COMPACT), 9.0);
        passed += check("Full lot rejects new vehicle", t4 == null);

        // Test 5: duplicate plate rejected
        total++;
        boolean duplicateBlocked = false;
        try {
            test.park(new Vehicle("TEST01", VehicleType.MOTORCYCLE), 9.0);
        } catch (IllegalStateException e) {
            duplicateBlocked = true;
        }
        passed += check("Same vehicle cannot park twice", duplicateBlocked);

        // Test 6: fee = 3 hours x Rs.50 = Rs.150 (normal hours, lot not >80% at exit check uses occupancy before exit)
        total++;
        Ticket closed = test.exit(t1.getId(), 12.0);
        // occupancy 3/3 = 100% > 80%, so surge x1.25 applies: 50 x 1.25 x 3 = 187.50
        passed += check("Fee with surge (100% full): Rs.187.50",
                closed != null && Math.abs(closed.getFee() - 187.50) < 0.01);

        // Test 7: exit frees the spot, next vehicle can park
        total++;
        Ticket t5 = test.park(new Vehicle("TEST05", VehicleType.COMPACT), 12.0);
        passed += check("Exited spot becomes free for next vehicle", t5 != null);

        // Test 8: peak-hour fee: SUV parked 9 AM -> 6 PM = 9 hrs,
        // exit in peak hours: 80 x 1.5 peak x 1.25 surge x 9 = Rs.1350
        total++;
        Ticket closedSuv = test.exit(t2.getId(), 18.0);
        passed += check("Peak + surge fee for SUV (9 hrs): Rs.1350.00",
                closedSuv != null && Math.abs(closedSuv.getFee() - 1350.00) < 0.01);

        System.out.println("----------------------------------------");
        System.out.println("Test result: " + passed + "/" + total + " PASSED"
                + (passed == total ? "  - ALL TESTS PASS" : "  - SOME TESTS FAILED"));
    }

    private static int check(String name, boolean ok) {
        System.out.println((ok ? "  PASS  " : "  FAIL  ") + name);
        return ok ? 1 : 0;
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
