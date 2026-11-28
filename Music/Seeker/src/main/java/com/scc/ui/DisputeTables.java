package com.scc.ui;

import com.scc.model.PaymentDispute;
import com.scc.model.RatingAppeal;

import java.util.List;

/** Tables for payment disputes and rating appeals, shared by the Student, Employer and Liaison menus. */
final class DisputeTables {

    private DisputeTables(){
    }

    static void printDisputes(List<PaymentDispute> disputes, String title){
        System.out.println("\n=====================" + title + "========================");
        if (disputes == null || disputes.isEmpty()) {
            System.out.println("-- No payment disputes found.");
            return;
        }

        // column widths: ID, GIG, STUDENT, EMPLOYER, FILED, STATUS
        String border = "+" + "-".repeat(6) + "+" + "-".repeat(22) + "+" + "-".repeat(18)
                + "+" + "-".repeat(18) + "+" + "-".repeat(12) + "+" + "-".repeat(10) + "+";
        String format = "| %-4s | %-20s | %-16s | %-16s | %-10s | %-8s |%n";

        System.out.println(border);
        System.out.printf(format, "ID", "GIG", "STUDENT", "EMPLOYER", "FILED", "STATUS");
        System.out.println(border);

        for (PaymentDispute d : disputes) {
            System.out.printf(format,
                    d.dispute_id(),
                    cut(d.gig_title(), 20),
                    cut(d.student_name(), 16),
                    cut(d.employer_name(), 16),
                    dateOnly(d.date_filed()),
                    cut(d.status(), 8));
        }

        System.out.println(border);
        System.out.println("Total: " + disputes.size());
    }

    static void printAppeals(List<RatingAppeal> appeals, String title){
        System.out.println("\n=====================" + title + "========================");
        if (appeals == null || appeals.isEmpty()) {
            System.out.println("-- No rating appeals found.");
            return;
        }

        // column widths: ID, GIG, STUDENT, EMPLOYER, RATING, STATUS
        String border = "+" + "-".repeat(6) + "+" + "-".repeat(22) + "+" + "-".repeat(18)
                + "+" + "-".repeat(18) + "+" + "-".repeat(8) + "+" + "-".repeat(10) + "+";
        String format = "| %-4s | %-20s | %-16s | %-16s | %-6s | %-8s |%n";

        System.out.println(border);
        System.out.printf(format, "ID", "GIG", "STUDENT", "EMPLOYER", "RATING", "STATUS");
        System.out.println(border);

        for (RatingAppeal a : appeals) {
            System.out.printf(format,
                    a.appeal_id(),
                    cut(a.gig_title(), 20),
                    cut(a.student_name(), 16),
                    cut(a.employer_name(), 16),
                    ratingText(a),
                    cut(a.status(), 8));
        }

        System.out.println(border);
        System.out.println("Total: " + appeals.size());
    }

    /** The Liaison's decisions on resolved items, so the people involved can see the outcome. Either list may be null. */
    static void printDecisions(List<PaymentDispute> disputes, List<RatingAppeal> appeals){
        boolean any = false;

        if (disputes != null) {
            for (PaymentDispute d : disputes) {
                if (!"Open".equals(d.status())) {
                    if (!any) {
                        System.out.println("\nLiaison decisions:");
                        any = true;
                    }
                    System.out.println("  - Dispute " + d.dispute_id() + " ('" + cut(d.gig_title(), 30) + "'): "
                            + d.outcome() + " - " + d.resolution());
                }
            }
        }

        if (appeals != null) {
            for (RatingAppeal a : appeals) {
                if (!"Open".equals(a.status())) {
                    if (!any) {
                        System.out.println("\nLiaison decisions:");
                        any = true;
                    }
                    System.out.println("  - Appeal " + a.appeal_id() + " ('" + cut(a.gig_title(), 30) + "'): "
                            + a.status() + " (rating " + ratingText(a) + ") - " + a.resolution());
                }
            }
        }
    }

    static String ratingText(RatingAppeal a){
        return a.new_rating() > 0 ? a.original_rating() + ">" + a.new_rating() : String.valueOf(a.original_rating());
    }

    private static String cut(String text, int max){
        if (text == null) return "";
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }

    private static String dateOnly(String timestamp){
        if (timestamp == null) return "";
        return timestamp.length() >= 10 ? timestamp.substring(0, 10) : timestamp;
    }
}