import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.util.*;
import java.util.regex.Pattern;

public class SplitLedgerDAO {

    private static final Pattern EMAIL_PATTERN =
        Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    // --- Validation Helpers ---
    private void validateEmail(String email) {
        if (email == null || !EMAIL_PATTERN.matcher(email.trim()).matches()) {
            throw new IllegalArgumentException("Invalid email format (example: user@domain.com).");
        }
    }

    public boolean emailExists(String email) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE email = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email.trim().toLowerCase());
            return ps.executeQuery().next();
        }
    }

    public boolean userExists(int userId) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            return ps.executeQuery().next();
        }
    }

    public boolean groupExists(int groupId) throws SQLException {
        String sql = "SELECT 1 FROM expense_groups WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, groupId);
            return ps.executeQuery().next();
        }
    }
    // Users with expense history are kept: deleting them would cascade into
    // their expenses and splits and corrupt other members' balances.
    public void deleteUser(int userId) throws SQLException {
        if (!userExists(userId)) {
            throw new IllegalArgumentException("User ID " + userId + " does not exist.");
        }
        String sql = """
            DELETE FROM users WHERE id = ?
              AND NOT EXISTS (SELECT 1 FROM expenses WHERE paid_by = ?)
              AND NOT EXISTS (SELECT 1 FROM expense_splits WHERE user_id = ?)
            """;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, userId);
            ps.setInt(3, userId);
            if (ps.executeUpdate() == 0) {
                throw new IllegalArgumentException(
                    "This user is part of recorded expenses. Delete those groups first.");
            }
        }
    }

    public void deleteGroup(int groupId) throws SQLException {
        if (!groupExists(groupId)) {
            throw new IllegalArgumentException("Group ID " + groupId + " does not exist.");
        }
        String sql = "DELETE FROM expense_groups WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, groupId);
            ps.executeUpdate();
        }
    }

    public boolean isMemberOfGroup(int groupId, int userId) throws SQLException {
        String sql = "SELECT 1 FROM group_members WHERE group_id = ? AND user_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, groupId);
            ps.setInt(2, userId);
            return ps.executeQuery().next();
        }
    }

    // --- Core Operations ---
    public int createUser(String name, String email) throws SQLException {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Name cannot be empty.");
        }
        validateEmail(email);
        String cleanEmail = email.trim().toLowerCase();
        if (emailExists(cleanEmail)) {
            throw new IllegalArgumentException("A user with this email already exists.");
        }

        String sql = "INSERT INTO users (name, email) VALUES (?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name.trim());
            ps.setString(2, cleanEmail);
            ps.executeUpdate();
            ResultSet rs = ps.getGeneratedKeys();
            return rs.next() ? rs.getInt(1) : -1;
        }
    }

    public int createGroup(String groupName) throws SQLException {
        if (groupName == null || groupName.isBlank()) {
            throw new IllegalArgumentException("Group name cannot be empty.");
        }
        String sql = "INSERT INTO expense_groups (name) VALUES (?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, groupName.trim());
            ps.executeUpdate();
            ResultSet rs = ps.getGeneratedKeys();
            return rs.next() ? rs.getInt(1) : -1;
        }
    }

    public void addMemberToGroup(int groupId, int userId) throws SQLException {
        if (!groupExists(groupId)) {
            throw new IllegalArgumentException("Group ID " + groupId + " does not exist.");
        }
        if (!userExists(userId)) {
            throw new IllegalArgumentException("User ID " + userId + " does not exist.");
        }
        if (isMemberOfGroup(groupId, userId)) {
            throw new IllegalArgumentException("User is already a member of this group.");
        }

        String sql = "INSERT INTO group_members (group_id, user_id) VALUES (?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, groupId);
            ps.setInt(2, userId);
            ps.executeUpdate();
        }
    }

    public List<Models.User> getAllUsers() throws SQLException {
        List<Models.User> users = new ArrayList<>();
        String sql = "SELECT id, name, email FROM users ORDER BY id";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                users.add(new Models.User(rs.getInt("id"), rs.getString("name"), rs.getString("email")));
            }
        }
        return users;
    }

    public List<Models.Group> getAllGroups() throws SQLException {
        List<Models.Group> groups = new ArrayList<>();
        String sql = "SELECT id, name FROM expense_groups ORDER BY id";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                groups.add(new Models.Group(rs.getInt("id"), rs.getString("name")));
            }
        }
        return groups;
    }

    public List<Models.User> getGroupMembers(int groupId) throws SQLException {
        if (!groupExists(groupId)) {
            throw new IllegalArgumentException("Group ID " + groupId + " does not exist.");
        }
        String sql = """
            SELECT u.id, u.name, u.email
            FROM users u
            JOIN group_members gm ON u.id = gm.user_id
            WHERE gm.group_id = ?
            ORDER BY u.id
            """;
        List<Models.User> members = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, groupId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                members.add(new Models.User(rs.getInt("id"), rs.getString("name"), rs.getString("email")));
            }
        }
        return members;
    }

    public List<Models.ExpenseItem> getGroupExpenses(int groupId) throws SQLException {
        List<Models.ExpenseItem> list = new ArrayList<>();
        String sql = """
            SELECT e.id, e.description, u.name AS paid_by_name, e.amount, e.created_at
            FROM expenses e
            JOIN users u ON e.paid_by = u.id
            WHERE e.group_id = ?
            ORDER BY e.created_at DESC
            """;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, groupId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new Models.ExpenseItem(
                    rs.getInt("id"),
                    rs.getString("description"),
                    rs.getString("paid_by_name"),
                    rs.getBigDecimal("amount"),
                    rs.getTimestamp("created_at").toString()
                ));
            }
        }
        return list;
    }

    public void addEqualExpense(int groupId, int paidByUserId, String description, BigDecimal totalAmount) throws SQLException {
        if (!groupExists(groupId)) {
            throw new IllegalArgumentException("Group ID " + groupId + " does not exist.");
        }
        if (!isMemberOfGroup(groupId, paidByUserId)) {
            throw new IllegalArgumentException("The payer must be a member of the group.");
        }
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Expense description cannot be empty.");
        }
        if (totalAmount == null || totalAmount.signum() <= 0) {
            throw new IllegalArgumentException("Amount must be greater than 0.");
        }
        if (totalAmount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Amount can have at most 2 decimal places.");
        }
        if (totalAmount.compareTo(new BigDecimal("99999999.99")) > 0) {
            throw new IllegalArgumentException("Amount is too large.");
        }

        List<Models.User> members = getGroupMembers(groupId);
        if (members.isEmpty()) {
            throw new IllegalArgumentException("Cannot add expense to an empty group.");
        }

        List<BigDecimal> shares = splitEqually(totalAmount, members.size());
        String insertExpense = "INSERT INTO expenses (group_id, paid_by, description, amount) VALUES (?, ?, ?, ?)";
        String insertSplit = "INSERT INTO expense_splits (expense_id, user_id, owed_amount) VALUES (?, ?, ?)";

        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int expenseId;
                try (PreparedStatement ps = conn.prepareStatement(insertExpense, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, groupId);
                    ps.setInt(2, paidByUserId);
                    ps.setString(3, description.trim());
                    ps.setBigDecimal(4, totalAmount);
                    ps.executeUpdate();
                    ResultSet rs = ps.getGeneratedKeys();
                    if (!rs.next()) throw new SQLException("Failed to create expense.");
                    expenseId = rs.getInt(1);
                }

                try (PreparedStatement ps = conn.prepareStatement(insertSplit)) {
                    for (int i = 0; i < members.size(); i++) {
                        ps.setInt(1, expenseId);
                        ps.setInt(2, members.get(i).id());
                        ps.setBigDecimal(3, shares.get(i));
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    // Splits to the paisa: leftover paise go one each to the first members,
    // so the shares always add up to the total.
    static List<BigDecimal> splitEqually(BigDecimal total, int count) {
        long paise = total.setScale(2, RoundingMode.UNNECESSARY).unscaledValue().longValueExact();
        List<BigDecimal> shares = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            shares.add(BigDecimal.valueOf(paise / count + (i < paise % count ? 1 : 0), 2));
        }
        return shares;
    }

    // Keyed by user (not name), so members with the same name stay separate.
    public Map<Models.User, BigDecimal> getNetBalances(int groupId) throws SQLException {
        Map<Models.User, BigDecimal> balances = new LinkedHashMap<>();
        Map<Integer, Models.User> byId = new HashMap<>();
        for (Models.User u : getGroupMembers(groupId)) {
            balances.put(u, new BigDecimal("0.00"));
            byId.put(u.id(), u);
        }

        String sql = """
            SELECT user_id, SUM(amount) AS net FROM (
                SELECT paid_by AS user_id, amount FROM expenses WHERE group_id = ?
                UNION ALL
                SELECT es.user_id, -es.owed_amount
                FROM expense_splits es
                JOIN expenses e ON es.expense_id = e.id
                WHERE e.group_id = ?
            ) entries
            GROUP BY user_id
            """;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, groupId);
            ps.setInt(2, groupId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Models.User u = byId.get(rs.getInt("user_id"));
                if (u != null) balances.put(u, rs.getBigDecimal("net"));
            }
        }
        return balances;
    }
}
