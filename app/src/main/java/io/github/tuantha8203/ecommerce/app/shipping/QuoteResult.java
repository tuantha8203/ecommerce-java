package io.github.tuantha8203.ecommerce.app.shipping;

import java.util.Comparator;
import java.util.List;

/**
 * cheapest: rẻ nhất trong các hãng trả lời KỊP (OK); null nếu không hãng nào trả lời.
 */
public record QuoteResult(QuoteMode mode, long elapsedMs, List<QuoteOutcome> quotes, QuoteOutcome cheapest) {

    static QuoteResult of(QuoteMode mode, List<QuoteOutcome> outcomes, long elapsedMs) {
        List<QuoteOutcome> sorted = outcomes.stream()
                .sorted(Comparator.comparing(QuoteOutcome::carrier))
                .toList();
        QuoteOutcome cheapest = sorted.stream()
                .filter(outcome -> outcome.status() == QuoteOutcome.Status.OK)
                .min(Comparator.comparing(QuoteOutcome::fee))
                .orElse(null);
        return new QuoteResult(mode, elapsedMs, sorted, cheapest);
    }
}
