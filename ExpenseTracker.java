import java.io.*;
import java.util.*;



// ---------- Custom Exception ----------
class InvalidExpenseException extends Exception {
    public InvalidExpenseException(String message) {
        super(message);
    }
}

// ---------- Expense class (one expense record) ----------
class Expense {
    private int id;
    private String title;
    private double amount;
    private String category;
    private String date;      // format: yyyy-mm-dd

    public Expense(int id, String title, double amount, String category, String date)
            throws InvalidExpenseException {
        if (title == null || title.trim().isEmpty())
            throw new InvalidExpenseException("Title cannot be empty.");
        if (title.contains(","))
            throw new InvalidExpenseException("Title cannot contain comma.");
        if (amount <= 0)
            throw new InvalidExpenseException("Amount must be greater than 0.");
        if (!date.matches("\\d{4}-\\d{2}-\\d{2}"))
            throw new InvalidExpenseException("Date must be in yyyy-mm-dd format.");
        this.id = id;
        this.title = title.trim();
        this.amount = amount;
        this.category = category;
        this.date = date;
    }

    public int getId()          { return id; }
    public String getTitle()    { return title; }
    public double getAmount()   { return amount; }
    public String getCategory() { return category; }
    public String getDate()     { return date; }

    // month part of date, e.g. 2026-12
    public String getMonth()    { return date.substring(0, 7); }

    // one line for saving in file
    public String toFileLine() {
        return id + "," + title + "," + amount + "," + category + "," + date;
    }

    public String toString() {
        return String.format("%-4d %-20s %10.2f  %-14s %s", id, title, amount, category, date);
    }
}

// ---------- Main class ----------
public class ExpenseTracker {

    static ArrayList<Expense> expenses = new ArrayList<>();
    static Scanner sc = new Scanner(System.in);
    static final String FILE_NAME = "expenses.csv";
    static final String[] CATEGORIES = {"FOOD", "TRAVEL", "STUDY", "ENTERTAINMENT", "SHOPPING", "BILLS", "OTHER"};
    static double monthlyBudget = 0;
    static int nextId = 1;

    public static void main(String[] args) {
        loadFromFile();
        System.out.println("===== SMART EXPENSE TRACKER =====");

        int choice = -1;
        while (choice != 0) {
            System.out.println("\n1. Add expense");
            System.out.println("2. View all expenses");
            System.out.println("3. Delete expense");
            System.out.println("4. Search expense");
            System.out.println("5. Monthly summary");
            System.out.println("6. Set monthly budget");
            System.out.println("0. Exit");
            choice = readInt("Enter choice: ");

            switch (choice) {
                case 1: addExpense();      break;
                case 2: viewAll();         break;
                case 3: deleteExpense();   break;
                case 4: searchExpense();   break;
                case 5: monthlySummary();  break;
                case 6: setBudget();       break;
                case 0: System.out.println("Thank you! Goodbye."); break;
                default: System.out.println("Invalid choice, try again.");
            }
        }
    }

    // ----- 1. Add -----
    static void addExpense() {
        try {
            System.out.print("Title: ");
            String title = sc.nextLine();
            double amount = readDouble("Amount: ");
            System.out.println("Categories: " + Arrays.toString(CATEGORIES));
            System.out.print("Category: ");
            String category = sc.nextLine().trim().toUpperCase();
            if (!Arrays.asList(CATEGORIES).contains(category))
                throw new InvalidExpenseException("Unknown category: " + category);
            System.out.print("Date (yyyy-mm-dd): ");
            String date = sc.nextLine().trim();

            Expense e = new Expense(nextId, title, amount, category, date);
            expenses.add(e);
            nextId++;
            saveToFile();
            System.out.println("Expense added successfully.");

            if (monthlyBudget > 0 && totalOfMonth(e.getMonth()) > monthlyBudget)
                System.out.println("WARNING: Monthly budget exceeded!");
        } catch (InvalidExpenseException ex) {
            System.out.println("Error: " + ex.getMessage());
        }
    }

    // ----- 2. View all (newest first) -----
    static void viewAll() {
        if (expenses.isEmpty()) {
            System.out.println("No expenses found.");
            return;
        }
        ArrayList<Expense> sorted = new ArrayList<>(expenses);
        // sort by date, latest first
        Collections.sort(sorted, (a, b) -> b.getDate().compareTo(a.getDate()));
        printHeader();
        for (Expense e : sorted)
            System.out.println(e);
    }

    // ----- 3. Delete -----
    static void deleteExpense() {
        int id = readInt("Enter expense ID to delete: ");
        for (int i = 0; i < expenses.size(); i++) {
            if (expenses.get(i).getId() == id) {
                expenses.remove(i);
                saveToFile();
                System.out.println("Expense deleted.");
                return;
            }
        }
        System.out.println("No expense found with this ID.");
    }

    // ----- 4. Search -----
    static void searchExpense() {
        System.out.println("1. Search by category");
        System.out.println("2. Search by title keyword");
        int ch = readInt("Enter choice: ");
        System.out.print("Enter text to search: ");
        String key = sc.nextLine().trim().toLowerCase();

        boolean found = false;
        for (Expense e : expenses) {
            boolean match = false;
            if (ch == 1 && e.getCategory().toLowerCase().equals(key)) match = true;
            if (ch == 2 && e.getTitle().toLowerCase().contains(key))  match = true;
            if (match) {
                if (!found) printHeader();
                System.out.println(e);
                found = true;
            }
        }
        if (!found) System.out.println("No matching expense found.");
    }

    // ----- 5. Monthly summary -----
    static void monthlySummary() {
        System.out.print("Enter month (yyyy-mm): ");
        String month = sc.nextLine().trim();

        // HashMap: category -> total amount
        HashMap<String, Double> totals = new HashMap<>();
        for (Expense e : expenses) {
            if (e.getMonth().equals(month)) {
                double old = totals.getOrDefault(e.getCategory(), 0.0);
                totals.put(e.getCategory(), old + e.getAmount());
            }
        }
        if (totals.isEmpty()) {
            System.out.println("No expenses in " + month);
            return;
        }
        System.out.println("--- Summary for " + month + " ---");
        for (String cat : totals.keySet())
            System.out.printf("%-14s %10.2f%n", cat, totals.get(cat));

        double total = totalOfMonth(month);
        System.out.printf("%-14s %10.2f%n", "TOTAL", total);
        if (monthlyBudget > 0) {
            System.out.printf("Budget: %.2f   Remaining: %.2f%n", monthlyBudget, monthlyBudget - total);
            if (total > monthlyBudget) System.out.println("WARNING: You are over budget!");
        }
    }

    // ----- 6. Budget -----
    static void setBudget() {
        double b = readDouble("Enter monthly budget: ");
        if (b < 0) {
            System.out.println("Budget cannot be negative.");
        } else {
            monthlyBudget = b;
            System.out.println("Budget set to " + b);
        }
    }

    // ----- helper methods -----
    static double totalOfMonth(String month) {
        double sum = 0;
        for (Expense e : expenses)
            if (e.getMonth().equals(month)) sum += e.getAmount();
        return sum;
    }

    static void printHeader() {
        System.out.println(String.format("%-4s %-20s %10s  %-14s %s",
                "ID", "TITLE", "AMOUNT", "CATEGORY", "DATE"));
    }

    static int readInt(String msg) {
        while (true) {
            System.out.print(msg);
            try {
                return Integer.parseInt(sc.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("Please enter a whole number.");
            }
        }
    }

    static double readDouble(String msg) {
        while (true) {
            System.out.print(msg);
            try {
                return Double.parseDouble(sc.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid number.");
            }
        }
    }

    // ----- File handling -----
    static void saveToFile() {
        try (PrintWriter out = new PrintWriter(new FileWriter(FILE_NAME))) {
            for (Expense e : expenses)
                out.println(e.toFileLine());
        } catch (IOException e) {
            System.out.println("Could not save file: " + e.getMessage());
        }
    }

    static void loadFromFile() {
        java.io.File f = new java.io.File(FILE_NAME);
        if (!f.exists()) return;          // first run, no file yet
        try (BufferedReader in = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] p = line.split(",");
                try {
                    Expense e = new Expense(Integer.parseInt(p[0]), p[1],
                            Double.parseDouble(p[2]), p[3], p[4]);
                    expenses.add(e);
                    if (e.getId() >= nextId) nextId = e.getId() + 1;
                } catch (Exception ex) {
                    System.out.println("Skipped a bad line in file.");
                }
            }
        } catch (IOException e) {
            System.out.println("Could not read file: " + e.getMessage());
        }
    }
}