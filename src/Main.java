import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public class Main extends JFrame {

    private final SplitLedgerDAO dao = new SplitLedgerDAO();

    // Helper: creates a non-editable table model
    private static DefaultTableModel createReadOnlyModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    // Tab 1 components
    private final JTextField userNameField = new JTextField(14);
    private final JTextField userEmailField = new JTextField(14);
    private final JTextField groupNameField = new JTextField(14);
    private final JComboBox<Models.Group> memberGroupBox = new JComboBox<>();
    private final JComboBox<Models.User> memberUserBox = new JComboBox<>();
    private final JComboBox<Models.User> deleteUserBox = new JComboBox<>();
    private final JComboBox<Models.Group> deleteGroupBox = new JComboBox<>();
    private final DefaultTableModel usersTableModel = createReadOnlyModel("User ID", "Name", "Email");

    // Tab 2 components
    private final JComboBox<Models.Group> expenseGroupBox = new JComboBox<>();
    private final JComboBox<Models.User> payerBox = new JComboBox<>();
    private final JTextField descField = new JTextField(18);
    private final JTextField amountField = new JTextField(10);
    private final DefaultTableModel expensesTableModel = createReadOnlyModel(
        "Expense ID", "Description", "Paid By", "Amount", "Date");

    // Tab 3 components
    private final JComboBox<Models.Group> balanceGroupBox = new JComboBox<>();
    private final DefaultTableModel balanceTableModel = createReadOnlyModel("Member", "Net Balance");
    private final DefaultTableModel settlementTableModel = createReadOnlyModel("Payer (From)", "Receiver (To)", "Amount to Pay");

    public Main() {
        setTitle("SplitLedger - Expense Sharing & Debt Settlement");
        setSize(900, 620);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("1. Users & Groups", buildUsersGroupsTab());
        tabs.addTab("2. Expenses", buildExpensesTab());
        tabs.addTab("3. Balances & Settlements", buildBalancesTab());

        add(tabs);
        refreshAllDropdowns();
    }

    private JPanel buildUsersGroupsTab() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel forms = new JPanel(new GridLayout(4, 1, 6, 6));

        // 1. Create User
        JPanel userPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        userPanel.setBorder(BorderFactory.createTitledBorder("Step 1: Register a New User"));
        JButton addUserBtn = new JButton("Add User");
        addUserBtn.addActionListener(e -> handleAction(() -> {
            dao.createUser(userNameField.getText(), userEmailField.getText());
            userNameField.setText("");
            userEmailField.setText("");
            showInfo("User created successfully.");
            refreshAllDropdowns();
        }));
        userPanel.add(new JLabel("Name:"));
        userPanel.add(userNameField);
        userPanel.add(new JLabel("Email:"));
        userPanel.add(userEmailField);
        userPanel.add(addUserBtn);

        // 2. Create Group
        JPanel groupPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        groupPanel.setBorder(BorderFactory.createTitledBorder("Step 2: Create an Expense Group"));
        JButton addGroupBtn = new JButton("Create Group");
        addGroupBtn.addActionListener(e -> handleAction(() -> {
            dao.createGroup(groupNameField.getText());
            groupNameField.setText("");
            showInfo("Group created successfully.");
            refreshAllDropdowns();
        }));
        groupPanel.add(new JLabel("Group Name:"));
        groupPanel.add(groupNameField);
        groupPanel.add(addGroupBtn);

        // 3. Add Member to Group
        JPanel memberPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        memberPanel.setBorder(BorderFactory.createTitledBorder("Step 3: Add Registered User to a Group"));
        JButton addMemberBtn = new JButton("Add Member");
        addMemberBtn.addActionListener(e -> handleAction(() -> {
            Models.Group g = (Models.Group) memberGroupBox.getSelectedItem();
            Models.User u = (Models.User) memberUserBox.getSelectedItem();
            if (g == null || u == null) throw new IllegalArgumentException("Select both a group and a user.");
            dao.addMemberToGroup(g.id(), u.id());
            showInfo(u.name() + " added to " + g.name() + ".");
            refreshExpenseTabData();
        }));
        memberPanel.add(new JLabel("Group:"));
        memberPanel.add(memberGroupBox);
        memberPanel.add(new JLabel("User:"));
        memberPanel.add(memberUserBox);
        memberPanel.add(addMemberBtn);

        // 4. Delete User / Group
        JPanel deletePanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        deletePanel.setBorder(BorderFactory.createTitledBorder("Remove User or Group (Deletes from Database)"));

        JButton delUserBtn = new JButton("Delete User");
        delUserBtn.addActionListener(e -> handleAction(() -> {
            Models.User u = (Models.User) deleteUserBox.getSelectedItem();
            if (u == null) throw new IllegalArgumentException("No user selected.");
            int confirm = JOptionPane.showConfirmDialog(
                this,
                "Delete user \"" + u.name() + "\"? Users with recorded expenses cannot be deleted.",
                "Confirm Delete User",
                JOptionPane.YES_NO_OPTION
            );
            if (confirm == JOptionPane.YES_OPTION) {
                dao.deleteUser(u.id());
                showInfo("User deleted.");
                refreshAllDropdowns();
            }
        }));

        JButton delGroupBtn = new JButton("Delete Group");
        delGroupBtn.addActionListener(e -> handleAction(() -> {
            Models.Group g = (Models.Group) deleteGroupBox.getSelectedItem();
            if (g == null) throw new IllegalArgumentException("No group selected.");
            int confirm = JOptionPane.showConfirmDialog(
                this,
                "Delete group \"" + g.name() + "\" and all its expenses?",
                "Confirm Delete Group",
                JOptionPane.YES_NO_OPTION
            );
            if (confirm == JOptionPane.YES_OPTION) {
                dao.deleteGroup(g.id());
                balanceTableModel.setRowCount(0);
                settlementTableModel.setRowCount(0);
                showInfo("Group deleted.");
                refreshAllDropdowns();
            }
        }));

        deletePanel.add(new JLabel("User:"));
        deletePanel.add(deleteUserBox);
        deletePanel.add(delUserBtn);
        deletePanel.add(Box.createHorizontalStrut(15));
        deletePanel.add(new JLabel("Group:"));
        deletePanel.add(deleteGroupBox);
        deletePanel.add(delGroupBtn);

        forms.add(userPanel);
        forms.add(groupPanel);
        forms.add(memberPanel);
        forms.add(deletePanel);

        JTable usersTable = new JTable(usersTableModel);
        usersTable.getTableHeader().setReorderingAllowed(false);
        JScrollPane tableScroll = new JScrollPane(usersTable);
        tableScroll.setBorder(BorderFactory.createTitledBorder("Registered Users (Read-Only)"));

        panel.add(forms, BorderLayout.NORTH);
        panel.add(tableScroll, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildExpensesTab() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel form = new JPanel(new GridLayout(2, 1, 6, 6));
        form.setBorder(BorderFactory.createTitledBorder("Record an Equal-Split Expense (Splits Across Current Group Members)"));

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        expenseGroupBox.addActionListener(e -> refreshExpenseTabData());
        row1.add(new JLabel("Select Group:"));
        row1.add(expenseGroupBox);
        row1.add(new JLabel("Paid By (Group Member):"));
        row1.add(payerBox);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton addExpBtn = new JButton("Record Expense");
        addExpBtn.addActionListener(e -> handleAction(() -> {
            Models.Group g = (Models.Group) expenseGroupBox.getSelectedItem();
            Models.User payer = (Models.User) payerBox.getSelectedItem();
            if (g == null || payer == null) throw new IllegalArgumentException("Select a group that has members.");
            BigDecimal amount;
            try {
                amount = new BigDecimal(amountField.getText().trim());
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Enter a valid numeric amount.");
            }
            dao.addEqualExpense(g.id(), payer.id(), descField.getText(), amount);
            descField.setText("");
            amountField.setText("");
            showInfo("Expense recorded.");
            refreshExpenseTabData();
        }));
        row2.add(new JLabel("Description:"));
        row2.add(descField);
        row2.add(new JLabel("Amount:"));
        row2.add(amountField);
        row2.add(addExpBtn);

        form.add(row1);
        form.add(row2);

        JTable expensesTable = new JTable(expensesTableModel);
        expensesTable.getTableHeader().setReorderingAllowed(false);
        JScrollPane tableScroll = new JScrollPane(expensesTable);
        tableScroll.setBorder(BorderFactory.createTitledBorder("Group Expense History (Read-Only)"));

        panel.add(form, BorderLayout.NORTH);
        panel.add(tableScroll, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildBalancesTab() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel header = new JPanel(new GridLayout(2, 1, 4, 4));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton calcBtn = new JButton("Calculate Balances & Simplify Debts");
        calcBtn.addActionListener(e -> handleAction(this::refreshBalancesTab));
        top.add(new JLabel("Select Group:"));
        top.add(balanceGroupBox);
        top.add(calcBtn);

        JLabel legend = new JLabel("  Legend:  Positive (+) = Others owe this member   |   Negative (-) = This member owes others   |   0.00 = Settled");
        legend.setForeground(new Color(70, 70, 70));

        header.add(top);
        header.add(legend);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        split.setResizeWeight(0.45);

        JTable balanceTable = new JTable(balanceTableModel);
        balanceTable.getTableHeader().setReorderingAllowed(false);
        JPanel left = new JPanel(new BorderLayout());
        left.setBorder(BorderFactory.createTitledBorder("Net Balances (Paid - Owed)"));
        left.add(new JScrollPane(balanceTable), BorderLayout.CENTER);

        JTable settlementTable = new JTable(settlementTableModel);
        settlementTable.getTableHeader().setReorderingAllowed(false);
        JPanel right = new JPanel(new BorderLayout());
        right.setBorder(BorderFactory.createTitledBorder("Simplified Settlements"));
        right.add(new JScrollPane(settlementTable), BorderLayout.CENTER);

        split.setLeftComponent(left);
        split.setRightComponent(right);

        panel.add(header, BorderLayout.NORTH);
        panel.add(split, BorderLayout.CENTER);
        return panel;
    }

    private void refreshAllDropdowns() {
        handleAction(() -> {
            List<Models.User> users = dao.getAllUsers();
            List<Models.Group> groups = dao.getAllGroups();

            usersTableModel.setRowCount(0);
            memberUserBox.removeAllItems();
            deleteUserBox.removeAllItems();
            for (Models.User u : users) {
                usersTableModel.addRow(new Object[]{u.id(), u.name(), u.email()});
                memberUserBox.addItem(u);
                deleteUserBox.addItem(u);
            }

            memberGroupBox.removeAllItems();
            deleteGroupBox.removeAllItems();
            expenseGroupBox.removeAllItems();
            balanceGroupBox.removeAllItems();
            for (Models.Group g : groups) {
                memberGroupBox.addItem(g);
                deleteGroupBox.addItem(g);
                expenseGroupBox.addItem(g);
                balanceGroupBox.addItem(g);
            }

            // Clear stale expense/balance tables if no groups exist
            if (groups.isEmpty()) {
                payerBox.removeAllItems();
                expensesTableModel.setRowCount(0);
                balanceTableModel.setRowCount(0);
                settlementTableModel.setRowCount(0);
            } else {
                refreshExpenseTabData();
            }
        });
    }

    private void refreshExpenseTabData() {
        Models.Group selected = (Models.Group) expenseGroupBox.getSelectedItem();
        if (selected == null) return;
        handleAction(() -> {
            payerBox.removeAllItems();
            for (Models.User m : dao.getGroupMembers(selected.id())) {
                payerBox.addItem(m);
            }
            expensesTableModel.setRowCount(0);
            for (Models.ExpenseItem item : dao.getGroupExpenses(selected.id())) {
                expensesTableModel.addRow(new Object[]{
                    item.id(), item.description(), item.paidBy(),
                    String.format("%.2f", item.amount()), item.createdAt()
                });
            }
        });
    }

    private void refreshBalancesTab() throws Exception {
        Models.Group selected = (Models.Group) balanceGroupBox.getSelectedItem();
        if (selected == null) throw new IllegalArgumentException("Select a group first.");

        Map<Models.User, BigDecimal> balances = dao.getNetBalances(selected.id());
        balanceTableModel.setRowCount(0);
        balances.forEach((user, bal) ->
            balanceTableModel.addRow(new Object[]{label(user, balances), String.format("%.2f", bal)})
        );

        List<Models.Settlement> settlements = DebtSimplifier.simplifyDebts(balances);
        settlementTableModel.setRowCount(0);
        if (settlements.isEmpty()) {
            settlementTableModel.addRow(new Object[]{"—", "All settled up!", "0.00"});
        } else {
            for (Models.Settlement s : settlements) {
                settlementTableModel.addRow(new Object[]{
                    label(s.fromUser(), balances), label(s.toUser(), balances), String.format("%.2f", s.amount())
                });
            }
        }
    }

    // Adds the ID only when two members of the group share a name
    private static String label(Models.User user, Map<Models.User, BigDecimal> members) {
        boolean shared = members.keySet().stream().filter(m -> m.name().equals(user.name())).count() > 1;
        return shared ? user.name() + " (ID " + user.id() + ")" : user.name();
    }

    @FunctionalInterface
    private interface Action { void run() throws Exception; }

    private void handleAction(Action action) {
        try {
            action.run();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Validation / Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void showInfo(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Success", JOptionPane.INFORMATION_MESSAGE);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {}
            new Main().setVisible(true);
        });
    }
}