import java.util.Map;
import java.util.Set;

record TallyResult(Map<String, Long> earningsByDriver, long poolFares, Set<String> poolNotes) {

    TallyResult {
        earningsByDriver = Map.copyOf(earningsByDriver);
        poolNotes = Set.copyOf(poolNotes);
    }

    long grandTotal() {
        long grandTotal = 0;
        for (long earnings : earningsByDriver.values()) {
            grandTotal += earnings;
        }
        return grandTotal;
    }
}