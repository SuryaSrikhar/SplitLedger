# SplitLedger — Group Expense & Debt Settlement System

SplitLedger is a desktop application built with **Core Java, Java Swing, JDBC, and MySQL** for tracking shared group expenses, calculating net balances, and minimizing the number of transactions required to settle debts.

## Features

- **User & Group Management:** Register users with regex email validation and duplicate checks, create expense groups, assign members, and delete users or groups with cascading database cleanup.
- **Atomic Expense Recording:** Log equal-split group expenses inside explicit JDBC transactions (`setAutoCommit(false)`, `commit()`, `rollback()`) so expense entries and individual splits always stay consistent.
- **Debt Simplification Engine:** Uses a greedy min-cash-flow algorithm backed by two Max-Heaps (`PriorityQueue`) to compute the minimum number of transfers needed to settle all group balances in $O(N \log N)$ time.
- **Interactive Desktop UI:** Built with Java Swing featuring tabbed workflows (**Users & Groups**, **Expenses**, **Balances & Settlements**), dropdown-based entity selection, confirmation dialogs, and read-only data tables.
- **SQL Injection Protection:** All database queries use JDBC `PreparedStatement`.

## Tech Stack

- **Language:** Java (JDK 17+)
- **UI:** Java Swing
- **Database:** MySQL 8+
- **Database Connectivity:** JDBC (`mysql-connector-j`)
- **Data Structures:** `PriorityQueue` (Max-Heaps), `HashMap`, `ArrayList`, Java `record`

## Project Structure

```text
SplitLedger/
├── lib/
│   └── mysql-connector-j-*.jar   # MySQL JDBC driver (download separately)
├── src/
│   ├── DatabaseConfig.java       # MySQL JDBC connection configuration
│   ├── Models.java               # Immutable data records (User, Group, ExpenseItem, Settlement)
│   ├── DebtSimplifier.java       # Greedy min-cash-flow algorithm using Max-Heaps
│   ├── SplitLedgerDAO.java       # JDBC queries, validation, and transaction management
│   └── Main.java                 # Java Swing desktop application UI
├── schema.sql                    # Normalized MySQL database schema
└── README.md
```

## Database Schema

The database consists of 5 normalized tables with `ON DELETE CASCADE` foreign keys:
- `users` — Stores unique user profiles.
- `expense_groups` — Stores expense groups.
- `group_members` — Many-to-many junction table linking users to groups.
- `expenses` — Tracks each expense, payer, amount, and timestamp.
- `expense_splits` — Records each member's owed share per expense.

## How Debt Simplification Works

1. For every member in a group, the app computes:
   `Net Balance = Total Paid - Total Share Owed`
   - **Positive (`+`):** Others owe this member money (Creditor).
   - **Negative (`-`):** This member owes money to others (Debtor).
2. Creditors and debtors are placed into two **Max-Heaps** (`PriorityQueue`).
3. In each step, the largest debtor pays the largest creditor the minimum of their two amounts, updating any remainder back into the heap until all balances reach `0.00`.

## Prerequisites

- **JDK 17 or higher** (`javac -version`)
- **MySQL Server** running locally on port `3306`
- **MySQL Connector/J** JAR file from [dev.mysql.com/downloads/connector/j](https://dev.mysql.com/downloads/connector/j/)

## How to Run

1. **Clone the repository:**
   ```bash
   git clone [https://github.com/SuryaSrikhar/SplitLedger.git](https://github.com/SuryaSrikhar/SplitLedger.git)
   cd SplitLedger
   ```

2. **Set up the MySQL database:**
   Run `schema.sql` in MySQL Workbench or your MySQL CLI:
   ```bash
   mysql -u root -p < schema.sql
   ```

3. **Add the MySQL JDBC driver:**
   Create a `lib/` folder in the project root and place your downloaded `mysql-connector-j-*.jar` file inside it.

4. **Configure database credentials:**
   Open `src/DatabaseConfig.java` and update `USER` and `PASSWORD` with your local MySQL credentials:
   ```java
   private static final String USER = "root";
   private static final String PASSWORD = "YOUR_MYSQL_PASSWORD";
   ```

5. **Compile and run:**

   **Windows (PowerShell / CMD):**
   ```powershell
   javac -d bin src/*.java
   java -cp "bin;lib/*" Main
   ```

   **Linux / macOS:**
   ```bash
   javac -d bin src/*.java
   java -cp "bin:lib/*" Main
   ```