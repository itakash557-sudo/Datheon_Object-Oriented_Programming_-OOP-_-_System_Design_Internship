import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

// ============================================================
//  CORE FINANCIAL LEDGER ENGINE  -  ALL IN ONE FILE
//  Interactive, menu-driven banking system (user input)
//
//  OOP concepts used:
//   * Abstraction    - abstract Account, accrueInterest(), deductFees()
//   * Inheritance    - Savings / Checking / HighYield extend Account
//   * Encapsulation  - private fields, getters only, no balance setter
//   * Polymorphism   - one List<Account>, month-end runs each
//                      account's own interest/fee logic automatically
//   * Validation     - wrong input is blocked, balance never corrupts
//
//  Extra features:
//   * Create account with auto-generated account number
//   * Deposit / Withdraw / Transfer between accounts
//   * Search by account number or holder name
//   * Full transaction ledger (history of every transaction)
//   * Month-end processing with interest & fee breakup
//   * Bank report - totals per type, richest account, grand total
//
//  Run:  javac BankingLedgerEngine.java
//        java BankingLedgerEngine
//
//  Note: problem statement gave no rates/fees, so assumed values:
//  Savings 4%/yr, Checking 0.5%/yr + Rs.100/month fee + Rs.500
//  overdraft, HighYield 7%/yr.
// ============================================================

// ---------------- Abstract base class ----------------
abstract class Account {
    private String accountNumber;   // private = encapsulation
    private String accountHolder;
    private double balance;

    public Account(String accountNumber, String accountHolder, double balance) {
        if (accountNumber == null || accountNumber.isBlank())
            throw new IllegalArgumentException("Account number cannot be empty");
        if (accountHolder == null || accountHolder.isBlank())
            throw new IllegalArgumentException("Account holder name cannot be empty");
        if (balance < 0)
            throw new IllegalArgumentException("Starting balance cannot be negative");
        this.accountNumber = accountNumber;
        this.accountHolder = accountHolder;
        this.balance = balance;
    }

    public void deposit(double amount) {
        if (amount <= 0)
            throw new IllegalArgumentException("Deposit must be more than 0. Got: " + amount);
        balance += amount;
    }

    public void withdraw(double amount) {
        if (amount <= 0)
            throw new IllegalArgumentException("Withdraw must be more than 0. Got: " + amount);
        if (amount > balance)
            throw new IllegalArgumentException(
                "Not enough balance. Balance: Rs." + fmt(balance)
                + ", tried to withdraw: Rs." + fmt(amount));
        balance -= amount;
    }

    // Only child classes can change balance from inside (interest/fee).
    protected void adjustBalance(double amount) { balance += amount; }

    // Abstract: every child MUST write its own version.
    public abstract void accrueInterest();
    public abstract void deductFees();
    public abstract String getAccountType();

    public String getAccountNumber() { return accountNumber; }
    public String getAccountHolder() { return accountHolder; }
    public double getBalance() { return balance; }

    static String fmt(double v) { return String.format("%,.2f", v); }

    @Override
    public String toString() {
        return String.format("%-10s %-12s %-18s Rs.%12s",
                accountNumber, getAccountType(), accountHolder, fmt(balance));
    }
}

// ---------------- Savings: 4%/yr, Rs.50 fee if balance < Rs.1,000 ----------------
class SavingsAccount extends Account {
    private static final double ANNUAL_RATE = 0.04;
    private static final double MIN_BALANCE = 1000;
    private static final double LOW_BALANCE_FEE = 50;

    public SavingsAccount(String no, String name, double balance) { super(no, name, balance); }

    @Override public void accrueInterest() { if (getBalance() > 0) adjustBalance(getBalance() * ANNUAL_RATE / 12); }

    @Override public void deductFees() {
        if (getBalance() < MIN_BALANCE) adjustBalance(-LOW_BALANCE_FEE);
    }

    @Override public String getAccountType() { return "Savings"; }
}

// ---------------- Checking: 0.5%/yr, Rs.100/month fee, Rs.500 overdraft ----------------
class CheckingAccount extends Account {
    private static final double ANNUAL_RATE = 0.005;
    private static final double MONTHLY_FEE = 100;
    private static final double OVERDRAFT_LIMIT = 500;

    public CheckingAccount(String no, String name, double balance) { super(no, name, balance); }

    @Override public void withdraw(double amount) {
        if (amount <= 0)
            throw new IllegalArgumentException("Withdraw must be more than 0. Got: " + amount);
        if (amount > getBalance() + OVERDRAFT_LIMIT)
            throw new IllegalArgumentException(
                "Overdraft limit crossed. Balance: Rs." + fmt(getBalance())
                + ", overdraft allowed: Rs." + fmt(OVERDRAFT_LIMIT)
                + ", tried to withdraw: Rs." + fmt(amount));
        adjustBalance(-amount);
    }

    @Override public void accrueInterest() { if (getBalance() > 0) adjustBalance(getBalance() * ANNUAL_RATE / 12); }
    @Override public void deductFees() { adjustBalance(-MONTHLY_FEE); }
    @Override public String getAccountType() { return "Checking"; }
}

// ---------------- HighYield: 7%/yr, Rs.200 fee if balance < Rs.5,000 ----------------
class HighYieldAccount extends Account {
    private static final double ANNUAL_RATE = 0.07;
    private static final double MIN_BALANCE = 5000;
    private static final double LOW_BALANCE_FEE = 200;

    public HighYieldAccount(String no, String name, double balance) { super(no, name, balance); }

    @Override public void accrueInterest() { if (getBalance() > 0) adjustBalance(getBalance() * ANNUAL_RATE / 12); }

    @Override public void deductFees() {
        if (getBalance() < MIN_BALANCE) adjustBalance(-LOW_BALANCE_FEE);
    }

    @Override public String getAccountType() { return "HighYield"; }
}

// ---------------- One entry in the transaction ledger ----------------
class Transaction {
    private static int nextId = 1;

    private int id;
    private String type;          // OPEN / DEPOSIT / WITHDRAW / TRANSFER-IN / ...
    private String accountNumber;
    private double amount;        // + money in, - money out
    private double balanceAfter;

    public Transaction(String type, String accountNumber, double amount, double balanceAfter) {
        this.id = nextId++;
        this.type = type;
        this.accountNumber = accountNumber;
        this.amount = amount;
        this.balanceAfter = balanceAfter;
    }

    public String getAccountNumber() { return accountNumber; }

    @Override
    public String toString() {
        return String.format("#%-4d %-14s %-10s %14s   Balance: Rs.%12s",
                id, type, accountNumber,
                (amount >= 0 ? "+" : "-") + "Rs." + Account.fmt(Math.abs(amount)),
                Account.fmt(balanceAfter));
    }
}

// ---------------- Main application ----------------
public class BankingLedgerEngine {

    private static final List<Account> accounts = new ArrayList<>();
    private static final List<Transaction> ledger = new ArrayList<>();
    private static final Scanner sc = new Scanner(System.in);

    public static void main(String[] args) {
        loadDemoAccounts();
        banner();

        boolean running = true;
        while (running) {
            menu();
            int choice = readInt("Enter your choice: ");
            System.out.println();
            switch (choice) {
                case 1 -> createAccount();
                case 2 -> deposit();
                case 3 -> withdraw();
                case 4 -> transfer();
                case 5 -> viewAllAccounts();
                case 6 -> searchAccount();
                case 7 -> viewLedger();
                case 8 -> monthEnd();
                case 9 -> bankReport();
                case 0 -> {
                    running = false;
                    System.out.println("Thank you for using the Banking Ledger Engine. Goodbye!");
                }
                default -> System.out.println("Invalid choice. Please enter a number from 0 to 9.");
            }
            System.out.println();
        }
    }

    // ---------- Demo data, so the system is alive from the first run ----------
    private static void loadDemoAccounts() {
        addAccount(new SavingsAccount("SAV-001", "Asha", 10000));
        addAccount(new CheckingAccount("CHK-001", "Ravi", 5000));
        addAccount(new HighYieldAccount("HY-001", "Meera", 20000));
    }

    private static void addAccount(Account a) {
        accounts.add(a);
        record("OPEN", a, a.getBalance());
    }

    private static void record(String type, Account a, double amount) {
        ledger.add(new Transaction(type, a.getAccountNumber(), amount, a.getBalance()));
    }

    // ---------- Screens ----------
    private static void banner() {
        System.out.println("==============================================================");
        System.out.println("        CORE FINANCIAL LEDGER ENGINE");
        System.out.println("        Savings  |  Checking  |  HighYield");
        System.out.println("        Encapsulation - Validation - Polymorphism");
        System.out.println("==============================================================");
        System.out.println("  3 demo accounts loaded. Try option 5 to see them.");
    }

    private static void menu() {
        System.out.println("--------------------------------------------------------------");
        System.out.println("  1. Create new account      6. Search account");
        System.out.println("  2. Deposit money           7. Transaction history (ledger)");
        System.out.println("  3. Withdraw money          8. Month-end (interest + fees)");
        System.out.println("  4. Transfer money          9. Bank report");
        System.out.println("  5. View all accounts       0. Exit");
        System.out.println("--------------------------------------------------------------");
    }

    // ---------- 1. Create ----------
    private static void createAccount() {
        System.out.println("Account type:  1. Savings (4%/yr)   2. Checking (0.5%/yr, Rs.100 fee)   3. HighYield (7%/yr)");
        int type = readInt("Choose type (1-3): ");
        if (type < 1 || type > 3) {
            System.out.println("Invalid type. Account not created.");
            return;
        }
        String name = readText("Account holder name: ");
        double opening = readAmount("Opening balance (Rs.): ");

        try {
            String number = nextAccountNumber(type);
            Account a = switch (type) {
                case 1 -> new SavingsAccount(number, name, opening);
                case 2 -> new CheckingAccount(number, name, opening);
                default -> new HighYieldAccount(number, name, opening);
            };
            addAccount(a);
            System.out.println("Account created successfully!");
            System.out.println("  " + a);
        } catch (IllegalArgumentException e) {
            System.out.println("Could not create account: " + e.getMessage());
        }
    }

    private static String nextAccountNumber(int type) {
        String prefix = switch (type) { case 1 -> "SAV"; case 2 -> "CHK"; default -> "HY"; };
        int n = 1;
        while (findAccount(prefix + "-" + String.format("%03d", n)) != null) n++;
        return prefix + "-" + String.format("%03d", n);
    }

    // ---------- 2 / 3. Deposit & withdraw ----------
    private static void deposit() {
        Account a = askAccount("Deposit to account number: ");
        if (a == null) return;
        double amount = readAmount("Deposit amount (Rs.): ");
        try {
            a.deposit(amount);
            record("DEPOSIT", a, amount);
            System.out.println("Deposited Rs." + Account.fmt(amount) + ". New balance: Rs." + Account.fmt(a.getBalance()));
        } catch (IllegalArgumentException e) {
            System.out.println("Deposit failed: " + e.getMessage());
        }
    }

    private static void withdraw() {
        Account a = askAccount("Withdraw from account number: ");
        if (a == null) return;
        double amount = readAmount("Withdraw amount (Rs.): ");
        try {
            a.withdraw(amount);   // Checking allows Rs.500 overdraft - polymorphism
            record("WITHDRAW", a, -amount);
            System.out.println("Withdrew Rs." + Account.fmt(amount) + ". New balance: Rs." + Account.fmt(a.getBalance()));
        } catch (IllegalArgumentException e) {
            System.out.println("Withdraw failed: " + e.getMessage());
        }
    }

    // ---------- 4. Transfer ----------
    private static void transfer() {
        Account from = askAccount("Transfer FROM account number: ");
        if (from == null) return;
        Account to = askAccount("Transfer TO account number: ");
        if (to == null) return;
        if (from == to) {
            System.out.println("Cannot transfer to the same account.");
            return;
        }
        double amount = readAmount("Transfer amount (Rs.): ");
        try {
            from.withdraw(amount);
            to.deposit(amount);
            record("TRANSFER-OUT", from, -amount);
            record("TRANSFER-IN", to, amount);
            System.out.println("Transferred Rs." + Account.fmt(amount)
                    + " from " + from.getAccountNumber() + " to " + to.getAccountNumber() + ".");
            System.out.println("  " + from);
            System.out.println("  " + to);
        } catch (IllegalArgumentException e) {
            System.out.println("Transfer failed: " + e.getMessage());
        }
    }

    // ---------- 5. View all ----------
    private static void viewAllAccounts() {
        if (accounts.isEmpty()) {
            System.out.println("No accounts yet.");
            return;
        }
        printAccountTable(accounts);
        double total = 0;
        for (Account a : accounts) total += a.getBalance();
        System.out.println("  Total balance in bank: Rs." + Account.fmt(total)
                + "  (" + accounts.size() + " accounts)");
    }

    private static void printAccountTable(List<Account> list) {
        System.out.printf("%-10s %-12s %-18s %15s%n", "ACC NO", "TYPE", "HOLDER", "BALANCE");
        System.out.println("--------------------------------------------------------------");
        for (Account a : list) System.out.println(a);
        System.out.println("--------------------------------------------------------------");
    }

    // ---------- 6. Search ----------
    private static void searchAccount() {
        String key = readText("Search by account number or holder name: ").toLowerCase();
        List<Account> found = new ArrayList<>();
        for (Account a : accounts) {
            if (a.getAccountNumber().toLowerCase().contains(key)
                    || a.getAccountHolder().toLowerCase().contains(key)) {
                found.add(a);
            }
        }
        if (found.isEmpty()) {
            System.out.println("No account found for: " + key);
        } else {
            printAccountTable(found);
        }
    }

    // ---------- 7. Ledger ----------
    private static void viewLedger() {
        String key = readText("Account number for history (or type ALL): ").trim();
        boolean all = key.equalsIgnoreCase("ALL");
        int shown = 0;
        System.out.println("--- Transaction Ledger " + (all ? "(all accounts)" : "for " + key.toUpperCase()) + " ---");
        for (Transaction t : ledger) {
            if (all || t.getAccountNumber().equalsIgnoreCase(key)) {
                System.out.println(t);
                shown++;
            }
        }
        if (shown == 0) System.out.println("No transactions found.");
    }

    // ---------- 8. Month-end: polymorphic dispatch ----------
    private static void monthEnd() {
        if (accounts.isEmpty()) {
            System.out.println("No accounts yet.");
            return;
        }
        System.out.println("--- Month-end processing (interest + fees) ---");
        System.out.printf("%-10s %-12s %14s %14s %16s%n",
                "ACC NO", "TYPE", "INTEREST", "FEE", "NEW BALANCE");
        System.out.println("----------------------------------------------------------------------");

        // ONE loop, no if/else on type: Java runs each account's own
        // accrueInterest() and deductFees(). This is polymorphism.
        for (Account a : accounts) {
            double before = a.getBalance();
            a.accrueInterest();
            double interest = a.getBalance() - before;
            if (interest != 0) record("INTEREST", a, interest);
            double afterInterest = a.getBalance();
            a.deductFees();
            double fee = afterInterest - a.getBalance();
            if (fee != 0) record("FEE", a, -fee);

            System.out.printf("%-10s %-12s %14s %14s %16s%n",
                    a.getAccountNumber(), a.getAccountType(),
                    "+Rs." + Account.fmt(interest),
                    "-Rs." + Account.fmt(fee),
                    "Rs." + Account.fmt(a.getBalance()));
        }
        System.out.println("----------------------------------------------------------------------");
        System.out.println("Month-end complete. Interest and fees are saved in the ledger (option 7).");
    }

    // ---------- 9. Report ----------
    private static void bankReport() {
        if (accounts.isEmpty()) {
            System.out.println("No accounts yet.");
            return;
        }
        String[] types = {"Savings", "Checking", "HighYield"};
        double grandTotal = 0;
        Account richest = accounts.get(0);

        System.out.println("--- Bank Report ---");
        for (String type : types) {
            int count = 0;
            double total = 0;
            for (Account a : accounts) {
                if (a.getAccountType().equals(type)) {
                    count++;
                    total += a.getBalance();
                }
            }
            grandTotal += total;
            System.out.printf("  %-12s %3d account(s)   Total: Rs.%14s%n",
                    type, count, Account.fmt(total));
        }
        for (Account a : accounts) {
            if (a.getBalance() > richest.getBalance()) richest = a;
        }
        System.out.println("  ------------------------------------------------");
        System.out.println("  Total accounts : " + accounts.size());
        System.out.println("  Grand total    : Rs." + Account.fmt(grandTotal));
        System.out.println("  Average balance: Rs." + Account.fmt(grandTotal / accounts.size()));
        System.out.println("  Highest balance: " + richest.getAccountHolder()
                + " (" + richest.getAccountNumber() + ") - Rs." + Account.fmt(richest.getBalance()));
        System.out.println("  Transactions in ledger: " + ledger.size());
    }

    // ---------- Input helpers (crash-proof user input) ----------
    private static Account findAccount(String number) {
        for (Account a : accounts) {
            if (a.getAccountNumber().equalsIgnoreCase(number.trim())) return a;
        }
        return null;
    }

    private static Account askAccount(String prompt) {
        String number = readText(prompt);
        Account a = findAccount(number);
        if (a == null) System.out.println("Account not found: " + number);
        return a;
    }

    private static String readLine() {
        if (!sc.hasNextLine()) {           // input ended (e.g. piped input)
            System.out.println("\nInput ended. Goodbye!");
            System.exit(0);
        }
        return sc.nextLine().trim();
    }

    private static String readText(String prompt) {
        while (true) {
            System.out.print(prompt);
            String s = readLine();
            if (!s.isEmpty()) return s;
            System.out.println("Input cannot be empty. Try again.");
        }
    }

    private static int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            try {
                return Integer.parseInt(readLine());
            } catch (NumberFormatException e) {
                System.out.println("Please enter a whole number.");
            }
        }
    }

    private static double readAmount(String prompt) {
        while (true) {
            System.out.print(prompt);
            try {
                return Double.parseDouble(readLine());
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid amount, e.g. 1500 or 1500.50");
            }
        }
    }
}
