import java.util.*;

public class DebtSimplifier {

    private record BalanceNode(String userName, double amount) {}

    public static List<Models.Settlement> simplifyDebts(Map<String, Double> netBalances) {
        // Max-heaps: largest creditor and largest debtor at the top
        PriorityQueue<BalanceNode> creditors = new PriorityQueue<>(
            (a, b) -> Double.compare(b.amount(), a.amount())
        );
        PriorityQueue<BalanceNode> debtors = new PriorityQueue<>(
            (a, b) -> Double.compare(b.amount(), a.amount())
        );

        for (Map.Entry<String, Double> entry : netBalances.entrySet()) {
            double bal = Math.round(entry.getValue() * 100.0) / 100.0;
            if (bal >= 0.01) {
                creditors.add(new BalanceNode(entry.getKey(), bal));
            } else if (bal <= -0.01) {
                debtors.add(new BalanceNode(entry.getKey(), Math.abs(bal)));
            }
        }

        List<Models.Settlement> settlements = new ArrayList<>();

        while (!creditors.isEmpty() && !debtors.isEmpty()) {
            BalanceNode creditor = creditors.poll();
            BalanceNode debtor = debtors.poll();

            double settledAmount = Math.min(creditor.amount(), debtor.amount());
            settledAmount = Math.round(settledAmount * 100.0) / 100.0;

            settlements.add(new Models.Settlement(debtor.userName(), creditor.userName(), settledAmount));

            double remainingCredit = creditor.amount() - settledAmount;
            double remainingDebt = debtor.amount() - settledAmount;

            if (remainingCredit >= 0.01) {
                creditors.add(new BalanceNode(creditor.userName(), remainingCredit));
            }
            if (remainingDebt >= 0.01) {
                debtors.add(new BalanceNode(debtor.userName(), remainingDebt));
            }
        }
        return settlements;
    }
}