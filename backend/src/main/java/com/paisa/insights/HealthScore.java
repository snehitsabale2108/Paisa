package com.paisa.insights;

import java.util.ArrayList;
import java.util.List;

/** A score out of 100 made of five visible parts. A part without data is left out and the rest are re-weighted. */
public final class HealthScore {

    private HealthScore() {
    }

    /** Any value may be null when there is nothing to measure yet. */
    public record Facts(Double savingsRate, Double cushionMonths, Double budgetsKept, Double loanShare, Double goalsOnTrack) {
    }

    public record Part(String name, int weight, int score, String explanation, String advice) {
    }

    public record Result(Integer score, String label, List<Part> parts) {
    }

    public static Result of(Facts f) {
        List<Part> parts = new ArrayList<>();
        if (f.savingsRate() != null) {
            double r = f.savingsRate();
            parts.add(new Part("Savings", 30, scale(r / 0.25),
                    r < 0 ? "You spent more than you earned in the last three months."
                            : "You kept " + pct(r) + " of your income in the last three months.",
                    r >= 0.25 ? "Keep this up." : "Aim to keep 25% of your income."));
        }
        if (f.cushionMonths() != null) {
            double m = f.cushionMonths();
            parts.add(new Part("Emergency cushion", 25, scale(m / 3),
                    "Your accounts can cover " + String.format("%.1f", Math.max(0, m)) + " months of spending.",
                    m >= 3 ? "You are ready for surprises." : "Build up to three months of spending."));
        }
        if (f.budgetsKept() != null) {
            parts.add(new Part("Budgets", 20, scale(f.budgetsKept()),
                    pct(f.budgetsKept()) + " of your budgets are within their limit this month.",
                    f.budgetsKept() >= 1 ? "Every budget is on track." : "Look at the budgets that went over."));
        }
        if (f.loanShare() != null) {
            double l = f.loanShare();
            parts.add(new Part("Loan payments", 15, scale((0.5 - l) / 0.4),
                    "Loans take " + pct(l) + " of your income.",
                    l <= 0.1 ? "Your loans are light." : l <= 0.3 ? "Under 30% is comfortable." : "Try to bring this under 30%."));
        }
        if (f.goalsOnTrack() != null) {
            parts.add(new Part("Goals", 10, scale(f.goalsOnTrack()),
                    pct(f.goalsOnTrack()) + " of your goals are still within their date.",
                    f.goalsOnTrack() >= 1 ? "Nothing is overdue." : "Give late goals a new date, or add money to them."));
        }
        int weights = parts.stream().mapToInt(Part::weight).sum();
        if (weights < 50) {
            return new Result(null, "Not enough data yet", parts);
        }
        int score = (int) Math.round(parts.stream().mapToDouble(p -> p.weight() * p.score()).sum() / weights);
        return new Result(score, score >= 80 ? "Strong" : score >= 60 ? "Good" : score >= 40 ? "Fair" : "Needs care", parts);
    }

    private static int scale(double share) {
        return (int) Math.round(Math.max(0, Math.min(1, share)) * 100);
    }

    private static String pct(double share) {
        return Math.round(Math.max(0, share) * 100) + "%";
    }
}
