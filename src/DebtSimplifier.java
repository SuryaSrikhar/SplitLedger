import java.math.BigDecimal;
import java.util.*;

public class DebtSimplifier {

    private record BalanceNode(Models.User user, BigDecimal amount) {}

    // Greedy min-cash-flow: the largest debtor pays the largest creditor.
    // Needs at most (members - 1) transfers, though not always the fewest possible.
    public static List<Models.Settlement> simplifyDebts(Map<Models.User, BigDecimal> netBalances) {
        Comparator<BalanceNode> largestFirst = Comparator
            .comparing((BalanceNode n) -> n.amount()).reversed()
            .thenComparingInt(n -> n.user().id());
        PriorityQueue<BalanceNode> creditors = new PriorityQueue<>(largestFirst);
        PriorityQueue<BalanceNode> debtors = new PriorityQueue<>(largestFirst);

        netBalances.forEach((user, balance) -> {
            if (balance.signum() > 0) creditors.add(new BalanceNode(user, balance));
            else if (balance.signum() < 0) debtors.add(new BalanceNode(user, balance.negate()));
        });

        List<Models.Settlement> settlements = new ArrayList<>();
        while (!creditors.isEmpty() && !debtors.isEmpty()) {
            BalanceNode creditor = creditors.poll();
            BalanceNode debtor = debtors.poll();
            BigDecimal amount = creditor.amount().min(debtor.amount());
            settlements.add(new Models.Settlement(debtor.user(), creditor.user(), amount));

            BigDecimal credit = creditor.amount().subtract(amount);
            BigDecimal debt = debtor.amount().subtract(amount);
            if (credit.signum() > 0) creditors.add(new BalanceNode(creditor.user(), credit));
            if (debt.signum() > 0) debtors.add(new BalanceNode(debtor.user(), debt));
        }
        return settlements;
    }
}
