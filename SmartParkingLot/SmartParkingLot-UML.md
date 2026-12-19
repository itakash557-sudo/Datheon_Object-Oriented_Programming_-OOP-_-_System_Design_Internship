Smart Parking Lot — UML Class Diagram
Copy the diagram below into any Mermaid viewer (GitHub renders it automatically),
or draw the same boxes and arrows in your report.
classDiagram
    class VehicleType {
        <<enumeration>>
        MOTORCYCLE
        COMPACT
        LARGE
        ELECTRIC
    }

    class SpotType {
        <<enumeration>>
        MOTORCYCLE
        COMPACT
        LARGE
        EV
    }

    class Vehicle {
        -String plateNumber
        -VehicleType type
        +getPlateNumber() String
        +getType() VehicleType
    }

    class ParkingSpot {
        -String id
        -int floor
        -SpotType type
        -Vehicle parkedVehicle
        +isFree() boolean
        +canFit(Vehicle) boolean
        +sizeRank() int
        +park(Vehicle)
        +vacate()
    }

    class ParkingFloor {
        -int floorNumber
        -List~ParkingSpot~ spots
        +addSpot(ParkingSpot)
        +freeCount() long
    }

    class Ticket {
        -String id
        -Vehicle vehicle
        -ParkingSpot spot
        -double entryHour
        -double exitHour
        -double fee
        +isActive() boolean
        +close(exitHour, fee)
    }

    class PricingStrategy {
        <<interface>>
        +calculateFee(Ticket, exitHour, occupancy) double
        +describe(type, exitHour, occupancy) String
    }

    class DynamicHourlyPricing {
        -baseRate(VehicleType) double
        -isPeak(hour) boolean
        +calculateFee(Ticket, exitHour, occupancy) double
    }

    class ParkingLot {
        -List~ParkingFloor~ floors
        -Map~String, Ticket~ activeTickets
        -PricingStrategy pricing
        -double totalRevenue
        +findSpot(Vehicle) ParkingSpot
        +park(Vehicle, entryHour) Ticket
        +exit(ticketIdOrPlate, exitHour) Ticket
        +occupancyRatio() double
    }

    Vehicle --> VehicleType
    ParkingSpot --> SpotType
    ParkingSpot --> Vehicle : parked vehicle
    ParkingFloor "1" *-- "many" ParkingSpot : contains
    ParkingLot "1" *-- "many" ParkingFloor : contains
    ParkingLot --> PricingStrategy : uses
    DynamicHourlyPricing ..|> PricingStrategy : implements
    Ticket --> Vehicle
    Ticket --> ParkingSpot
    ParkingLot --> Ticket : issues
How to explain it in viva (simple)
ParkingLot is the manager. It has many ParkingFloor objects, and each floor has many ParkingSpot objects. This is composition (the *-- arrows).
Vehicle has a type (Motorcycle / Compact / Large / Electric). ParkingSpot.canFit() decides which vehicle fits in which spot — an SUV only fits a large spot, an EV only fits a charging spot.
Allocation algorithm (best-fit): ParkingLot.findSpot() gives the smallest suitable spot on the lowest floor, so big spots stay free for SUVs.
Ticket is generated when a vehicle parks. It remembers the vehicle, the spot, and the entry time. On exit, the fee is calculated and the spot becomes free.
PricingStrategy is an interface (Strategy pattern). DynamicHourlyPricing calculates the fee: base rate by vehicle type, ×1.5 in peak hours (5–9 PM), ×1.25 surge when the lot is more than 80% full, plus Rs.30/hr EV charging. To change pricing rules, write a new strategy class — ParkingLot does not change.