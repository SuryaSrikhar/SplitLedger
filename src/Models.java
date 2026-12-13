import java.math.BigDecimal;

public class Models {
    public record User(int id, String name, String email) {
        @Override
        public String toString() {
            return id + " - " + name + " (" + email + ")";
        }
    }

    public record Group(int id, String name) {
        @Override
        public String toString() {
            return id + " - " + name;
        }
    }

    public record ExpenseItem(int id, String description, String paidBy, BigDecimal amount, String createdAt) {}

    public record Settlement(User fromUser, User toUser, BigDecimal amount) {}
}