Datheon - Object-Oriented Programming Projects
This folder contains 4 Java projects.
Each project is one single Java file.
Each project has a menu and takes user input.
No external library is needed.
Requirement: JDK 17 or above.
How to Run
Open terminal in the project folder.
Compile the file first. Then run it.
Example:
    javac BankingLedgerEngine.java
    java BankingLedgerEngine
Same way for other projects:
    javac NotificationEngine.java
    java NotificationEngine
    javac OrderPipeline.java
    java OrderPipeline
    javac SmartParkingLot.java
    java SmartParkingLot
Note: File name and public class name must be same.
1. Banking Ledger Engine
File: BankingLedgerEngine.java
This is a simple bank account system.
It has Savings, Checking, and HighYield accounts.
User can create account, deposit, withdraw, and transfer money.
Month-end interest and fees are calculated automatically.
Transaction history and bank report are also available.
Concepts used:
Abstraction
Inheritance
Encapsulation
Polymorphism
Data validation
Assumed values: Savings interest 4% per year, Checking interest 0.5% per year with Rs.100 monthly fee and Rs.500 overdraft, HighYield interest 7% per year.
2. Notification Dispatch Engine
File: NotificationEngine.java
This system sends alerts through Email, SMS, Slack, and WhatsApp.
New channels can be added without changing the core code.
Telegram channel can be plugged in from the menu as a demo.
Delivery history and delivery report are available.
Concepts used:
SOLID principles
Dependency Injection
Open/Closed Principle
Interface abstraction
Note: Message sending is simulated. Real sending needs provider accounts and API keys.
3. Order Management Pipeline
File: OrderPipeline.java
This is an online order system.
User can place an order and pay using CreditCard, UPI, PayPal, or Crypto.
Order status moves from PLACED to PAID, PACKED, SHIPPED, and DELIVERED.
Logistics, invoicing, and email listeners get automatic updates.
Order cancel, event log, and sales report are available.
Concepts used:
Singleton pattern
Factory pattern
Observer pattern
Note: Payment is simulated. Tax rate is 18% GST. Tax rate can be changed from the menu.
4. Smart Parking Lot
File: SmartParkingLot.java
This is a multi-floor smart parking system.
It supports Motorcycle, Compact Car, Large SUV, and Electric Vehicle.
The system automatically gives the correct parking spot.
Ticket is generated when a vehicle parks.
Fee is calculated based on parked hours.
Peak hour rate and full parking surge rate are also applied.
UML diagram is available in SmartParkingLot-UML.md file.
Test cases are available in menu option 7.
Concepts used:
Low-Level Design
Strategy pattern
Best-fit slot allocation algorithm
Dynamic hourly pricing
UML diagram
Test cases
Assumed rates: Motorcycle Rs.20 per hour, Compact Car Rs.50 per hour, Large SUV Rs.80 per hour, Electric Vehicle Rs.60 per hour plus Rs.30 charging fee per hour.
Folder Structure
bankingledgerengine / BankingLedgerEngine.java
notificationengine / NotificationEngine.java
orderpipeline / OrderPipeline.java
SmartParkingLot / SmartParkingLot.java
SmartParkingLot / SmartParkingLot-UML.md
Notes
All projects are console applications.
Demo data is loaded when the program starts.
Wrong input shows an error message. Program will not crash.
Rates and fees not given in the problem statements are assumed values.
Real payment and real message sending are simulated.
All 4 projects were compiled and tested using OpenJDK 17.