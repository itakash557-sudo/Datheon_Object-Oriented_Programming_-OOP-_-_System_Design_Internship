Datheon — Object-Oriented Programming Projects
A collection of four Java console projects demonstrating core Object-Oriented
Programming (OOP), SOLID principles, design patterns, and Low-Level Design (LLD).
Each project is a single self-contained .java file with an interactive
menu, user input, input validation, and demo data loaded at startup.
No external libraries are required.
Projects Overview
+----+--------------------------------+------------------------------------------+
| #  | Project                        | Main Concepts                            |
+----+--------------------------------+------------------------------------------+
| 1  | Banking Ledger Engine          | Abstraction, Inheritance,                |
|    |                                | Encapsulation, Polymorphism              |
| 2  | Notification Dispatch Engine   | SOLID Principles, Dependency             |
|    |                                | Injection, Open/Closed Principle         |
| 3  | Order Management Pipeline      | Singleton, Factory, Observer             |
|    |                                | design patterns                          |
| 4  | Smart Parking Lot              | Low-Level Design, Strategy pattern,      |
|    |                                | allocation algorithm, UML, test cases    |
+----+--------------------------------+------------------------------------------+
Files: BankingLedgerEngine.java · NotificationEngine.java ·
OrderPipeline.java · SmartParkingLot.java
Folder Structure
Datheon_Object-Oriented_Programming/
├── README.md
├── bankingledgerengine/
│   └── BankingLedgerEngine.java
├── notificationengine/
│   └── NotificationEngine.java
├── orderpipeline/
│   └── OrderPipeline.java
└── SmartParkingLot/
    ├── SmartParkingLot.java
    └── SmartParkingLot-UML.md
Requirements
Java Development Kit (JDK) 17 or above
Any terminal / command prompt, or an IDE such as IntelliJ IDEA, Eclipse, or VS Code
Check your Java version:
java -version
javac -version
How to Run
Open a terminal inside the project folder, compile the file, then run it.
Example for the Banking Ledger Engine:
cd bankingledgerengine
javac BankingLedgerEngine.java
java BankingLedgerEngine
The same two commands work for every project — only the file/class name changes:
javac NotificationEngine.java   && java NotificationEngine
javac OrderPipeline.java        && java OrderPipeline
javac SmartParkingLot.java      && java SmartParkingLot
Note: The file name and the public class name must match exactly
(for example, OrderPipeline.java contains public class OrderPipeline).
If you paste the code into an online compiler, keep the same file name.

1. Banking Ledger Engine
Problem: Architect a core financial ledger engine. Define an abstract
Account base class with abstract methods for interest accrual and fee
deductions. Implement SavingsAccount, CheckingAccount, and
HighYieldAccount. Enforce encapsulation with private attributes, data
validation, and polymorphic transaction dispatching.
OOP concepts demonstrated
Abstraction — Account is abstract; accrueInterest() and
  deductFees() are abstract methods every account type must implement.
Inheritance — SavingsAccount, CheckingAccount, and
  HighYieldAccount extend Account.
Encapsulation — accountNumber, accountHolder, and balance are
  private, exposed through getters only. There is no balance setter, so
  outside code cannot change the balance directly.
Polymorphism — All accounts are stored in one List<Account>. The
  month-end loop calls accrueInterest() and deductFees() on each account,
  and Java automatically runs that account type's own logic.
Validation — Empty account number/name, negative starting balance,
  non-positive deposit/withdraw amounts, and over-withdrawal are blocked
  with clear error messages.
Account rules (assumed values — the problem statement gives no rates/fees)
Savings — Interest 4%/year; fee Rs.50 if balance is below Rs.1,000
Checking — Interest 0.5%/year; fee Rs.100/month; Rs.500 overdraft allowed
HighYield — Interest 7%/year; fee Rs.200 if balance is below Rs.5,000
Menu features
Create account (account number auto-generated)
Deposit money
Withdraw money
Transfer between accounts
View all accounts
Search by account number or holder name
Transaction history (ledger)
Month-end processing (interest + fee breakup)
Bank report (totals per type, grand total, highest balance)
Three demo accounts are preloaded. Suggested demo flow:
5 (view accounts) → 1 (create account) → 2 (deposit) →
8 (month-end) → 7 (ledger, type ALL) → 9 (report).

2. Notification Dispatch Engine
Problem: Build an extensible notification dispatch engine that sends
alerts via Email, SMS, Slack, and WhatsApp. Design interface abstractions so
new channels can be plugged in without modifying existing core sender code
(Open/Closed Principle). Use Dependency Injection to pass sender channels to
the notification service.
SOLID principles demonstrated
S — Single Responsibility: NotificationMessage, Contact, each
  channel class, MessageFormatter, NotificationLogger, and
  NotificationService each have one job.
O — Open/Closed: A new channel is added by writing one new class and
  registering it. NotificationService is never modified. Menu option 4
  plugs in a Telegram channel live as proof — after that, alerts go to
  5 channels instead of 4.
L — Liskov Substitution: Every channel works through the
  NotificationChannel interface and can replace any other channel safely.
I — Interface Segregation: Small, focused interfaces —
  NotificationChannel (only send()), MessageFormatter, and
  NotificationLogger are separate.
D — Dependency Inversion + Dependency Injection:
  NotificationService depends only on the NotificationChannel
  abstraction. Channels and the logger are passed in through the
  constructor; the service never creates them itself.
Menu features
Quick demo — sample alert to all channels
Custom alert to all channels (user input, Enter accepts sample values)
Send via one channel
Plug in a new channel (Telegram) — Open/Closed demo
View registered channels
Delivery history
Delivery report
Each channel validates its own recipient (email format, mobile number,
Slack #channel/@user, WhatsApp number). If one channel fails, the others
still deliver. Priority levels (LOW / NORMAL / HIGH / URGENT) are supported.
Sending is simulated (printed on screen). Real Email/SMS/Slack/WhatsApp
delivery requires provider accounts and API keys.
Suggested demo flow: 1 (demo, 4/4 delivered) → 4 (plug in Telegram) →
1 again (now 5/5 delivered) → 7 (report).

3. Order Management Pipeline
Problem: Build an order management pipeline. Implement a Singleton
Database/Config Manager, a Factory Pattern for generating polymorphic
payment handlers (CreditCard, UPI, PayPal, Crypto), and an Observer Pattern
to broadcast real-time order status events to logistics, invoicing, and
email listeners.
Design patterns demonstrated
Singleton — DatabaseManager has a private constructor and one static
  instance returned by getInstance() (thread-safe). It holds the shared
  config (store name, tax rate, currency) and the order database. Menu
  option 6 proves it: three getInstance() calls return the same object
  (identical identity hash code).
Factory — PaymentFactory.create("UPI") returns the correct
  PaymentHandler. The pipeline never uses new for payment classes.
  Adding a payment method means one new class plus one registry line.
  Each handler validates its own payment detail (16-digit card, UPI id
  format, PayPal email, crypto wallet length) and masks sensitive data.
Observer — Order is the subject. When its status changes, all
  registered listeners are notified automatically:
Logistics — pack, book courier, ship, confirm delivery
Invoicing — generate invoice on payment, credit note + refund on cancel
Email — inform the customer of every status change
Order flow: PLACED → PAID → PACKED → SHIPPED → DELIVERED
(cancellation allowed before shipping, with a refund event).
Menu features
Place new order (choose payment method)
View all orders
Advance order status
Cancel order
Event log (every observer notification)
Singleton proof
Change tax rate (singleton config)
Sales report
Two demo orders are preloaded. Tax is 18% GST (assumed config value) and can
be changed from the menu; new orders use the updated rate. If payment fails
validation, the order is not placed.
Payment processing is simulated. Real payments require a payment
gateway account and API keys.
Suggested demo flow: 2 (view orders) → 1 (place a UPI order) →
3 (advance status, watch observer messages) → 6 (singleton proof) →
8 (report).

4. Smart Parking Lot (Low-Level Design)
Problem: Architect the classic Low-Level Design problem: a multi-floor
smart parking lot supporting Motorcycles, Compact Cars, Large SUVs, and
Electric Vehicles with dynamic hourly rate calculation, ticket generation,
and automated slot allocation algorithms. Deliverable includes clean class
modularity, a UML diagram, and test cases.
Design
Classes: Vehicle, ParkingSpot, ParkingFloor, Ticket,
  PricingStrategy / DynamicHourlyPricing, and ParkingLot.
  Composition: a ParkingLot contains floors, each floor contains spots.
Spot rules: A motorcycle fits anywhere; a compact car fits compact or
  large spots; a large SUV fits only large spots; an EV fits only EV
  charging spots.
Allocation algorithm (best-fit): The smallest suitable spot on the
  lowest floor is allocated first, so large spots stay free for SUVs and
  charging spots stay free for EVs.
Ticket generation: Parking issues a ticket (TKT-xxxx) recording the
  vehicle, spot, and entry time. Exit calculates the fee and frees the spot.
Dynamic hourly pricing (Strategy pattern): Base rate by vehicle type,
  ×1.5 during peak hours (5–9 PM), ×1.25 surge when the lot is more than
  80% full, plus EV charging fee. Pricing rules can be changed by writing a
  new PricingStrategy without touching ParkingLot.
Assumed rates (problem statement gives none)
Motorcycle — Rs.20/hour
Compact Car — Rs.50/hour
Large SUV — Rs.80/hour
Electric Vehicle — Rs.60/hour + Rs.30/hour charging
Menu features
Park vehicle
Exit vehicle (pay fee)
View parking lot map
Search vehicle
Advance time (simulated clock, starts 9:00 AM)
Pricing & occupancy report
Run built-in test cases
The demo lot has 3 floors × 10 spots = 30 spots
(per floor: 2 motorcycle, 4 compact, 2 large, 2 EV), with 3 demo vehicles
pre-parked. The UML class diagram (Mermaid) with a viva explanation is in
SmartParkingLot/SmartParkingLot-UML.md.
Test cases (menu option 7) cover: best-fit allocation, SUV large-spot
rule, EV charging-spot rule, full-lot rejection, duplicate vehicle rejection,
surge fee calculation, spot freeing after exit, and peak-hour fee
calculation. All 8 tests pass.
Suggested demo flow: 3 (lot map) → 1 (park a vehicle) →
5 (advance time 3 hours) → 2 (exit and see the fee) → 7 (test cases).

Common Design Notes
Every project is an interactive console application — run it and use
  the numbered menu. Invalid input (letters instead of numbers, unknown
  IDs, invalid payment details) shows an error message and returns to the
  menu instead of crashing.
Demo data is loaded at startup so every feature can be tried immediately.
Values not given in the problem statements (interest rates, fees, tax
  rate, parking rates) are assumed values, clearly noted in the code
  comments and in this README.
External services (real payments, Email/SMS/WhatsApp sending) are
  simulated, because they require provider accounts and API keys.
  The class design keeps those integrations behind interfaces, so a real
  provider implementation can replace the simulated one without changing
  the core logic.
All four projects were compiled and run-tested on OpenJDK 17,
  including menu flows, validation failures, and edge cases.
Concepts Summary
Abstraction — Account, NotificationChannel, PaymentHandler, PricingStrategy
Encapsulation — Private fields with getters in all projects
Inheritance — Account types, payment handlers, notification channels
Polymorphism — Month-end loop, channel dispatch, payment processing
SOLID principles — Notification Dispatch Engine
Dependency Injection — Channels/logger injected into NotificationService
Singleton pattern — DatabaseManager in Order Pipeline
Factory pattern — PaymentFactory in Order Pipeline
Observer pattern — Order status listeners in Order Pipeline
Strategy pattern — PricingStrategy in Smart Parking Lot
Best-fit allocation — Spot allocation in Smart Parking Lot
UML class diagram — SmartParkingLot-UML.md
Unit-style test cases — Built into Smart Parking Lot (menu option 7)
Future Enhancements
Persist data to a file or database (e.g., MySQL / PostgreSQL with JDBC)
REST APIs using Spring Boot for the banking, order, and parking systems
Real payment gateway (Razorpay/Stripe) and messaging provider
  (Twilio, WhatsApp Business API) integrations
JUnit test suites for all four projects
A web or mobile UI on top of the same core classes