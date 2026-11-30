package io.github.rrezartprebreza.evalbaseline.springai;

/**
 * Price of input (prompt) and output (completion) tokens, in your own currency per million
 * tokens, as providers usually publish them.
 */
public record TokenPrices(double inputPerMillion, double outputPerMillion) {

    public TokenPrices {
        if (!Double.isFinite(inputPerMillion) || !Double.isFinite(outputPerMillion)
                || inputPerMillion < 0 || outputPerMillion < 0) {
            throw new IllegalArgumentException("prices must be finite and non-negative");
        }
    }

    public static TokenPrices perMillion(double input, double output) {
        return new TokenPrices(input, output);
    }

    /** Cost of one answer; missing counts count as zero. */
    public double cost(Integer promptTokens, Integer completionTokens) {
        if ((promptTokens != null && promptTokens < 0) || (completionTokens != null && completionTokens < 0)) {
            throw new IllegalArgumentException("token counts must not be negative");
        }
        double in = promptTokens == null ? 0 : promptTokens;
        double out = completionTokens == null ? 0 : completionTokens;
        double cost = (in / 1_000_000) * inputPerMillion + (out / 1_000_000) * outputPerMillion;
        if (!Double.isFinite(cost)) {
            throw new IllegalArgumentException("token cost overflow");
        }
        return cost;
    }
}
