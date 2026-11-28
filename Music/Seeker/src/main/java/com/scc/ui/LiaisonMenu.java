package com.scc.ui;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.AppealDao;
import com.scc.dao.DisputeDao;
import com.scc.dao.GigReviewDao;
import com.scc.dao.ReportDao;
import com.scc.dao.VerificationDao;
import com.scc.model.EarningsDetail;
import com.scc.model.EarningsRow;
import com.scc.model.GigListing;
import com.scc.model.PaymentDispute;
import com.scc.model.PlacementRow;
import com.scc.model.RatingAppeal;
import com.scc.model.User;
import com.scc.model.VerificationEntry;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;
import java.util.function.Supplier;

/** Student Employment Liaison menu: student verification, gig review, disputes & appeals, and reports. */
public class LiaisonMenu {

    private final Scanner scanner;
    private final ActivityLogDao logDao = new ActivityLogDao();
    private final VerificationDao verDao = new VerificationDao();
    private final GigReviewDao gigReviewDao = new GigReviewDao();
    private final DisputeDao disputeDao = new DisputeDao();
    private final AppealDao appealDao = new AppealDao();
    private final ReportDao reportDao = new ReportDao();

    public LiaisonMenu(Scanner scanner){
        this.scanner = scanner;
    }

    public void display(User liaison){
        boolean loggedIn = true;
        while (loggedIn){
            System.out.println("\n=============================================");
            System.out.println("                LIAISON DASHBOARD            ");
            System.out.println("=============================================");
            System.out.println("1. Student Verification");
            System.out.println("2. Gig Review");
            System.out.println("3. Disputes & Appeals");
            System.out.println("4. Reports");
            System.out.println("5. Logout");
            System.out.print("Enter Choice: ");

            switch (scanner.nextLine().trim()){
                case "1" -> studentVerificationMenu(liaison);
                case "2" -> gigReviewMenu(liaison);
                case "3" -> disputesMenu(liaison);
                case "4" -> reportsMenu(liaison);
                case "5" -> {
                    loggedIn = false;
                    logDao.logAction(liaison.user_id(), "LOGOUT",
                            "Liaison [" + liaison.user_id() + "] logged out");
                    System.out.println(" -- Logged out. Goodbye, " + liaison.full_name() + "!");
                }
                default -> System.out.println(" -- [ERROR] Invalid Option.");
            }
        }
    }

    // ------------------------------------------------------------------
    // SUBMENUS
    // ------------------------------------------------------------------

    private void studentVerificationMenu(User liaison){
        boolean back = false;

        while (!back){
            System.out.println("\n--- STUDENT VERIFICATION ---");
            System.out.println("1. View Students Awaiting Verification");
            System.out.println("2. Verify Enrollment & Academic Standing");
            System.out.println("3. View Verified Students");
            System.out.println("0. Back");
            System.out.print("Enter choice: ");

            switch (scanner.nextLine().trim()){
                case "1" -> viewAwaitingStudents();
                case "2" -> verifyStudent(liaison);
                case "3" -> viewVerifiedStudents();
                case "0" -> back = true;
                default -> System.out.println(" -- [ERROR] Invalid Option.");
            }
        }
    }

    private void gigReviewMenu(User liaison){
        boolean back = false;

        while (!back){
            System.out.println("\n--- GIG REVIEW ---");
            System.out.println("1. View Gigs Pending Review");
            System.out.println("2. Approve Gig (safe & suitable)");
            System.out.println("3. Reject Gig");
            System.out.println("0. Back");
            System.out.print("Enter choice: ");

            switch (scanner.nextLine().trim()){
                case "1" -> viewPendingGigs();
                case "2" -> approveGig(liaison);
                case "3" -> rejectGig(liaison);
                case "0" -> back = true;
                default -> System.out.println(" -- [ERROR] Invalid Option.");
            }
        }
    }

    private void disputesMenu(User liaison){
        boolean back = false;

        while (!back){
            System.out.println("\n--- DISPUTES & APPEALS ---");
            System.out.println("1. View Payment Disputes");
            System.out.println("2. Resolve Payment Dispute");
            System.out.println("3. View Rating Appeals");
            System.out.println("4. Resolve Rating Appeal");
            System.out.println("0. Back");
            System.out.print("Enter choice: ");

            switch (scanner.nextLine().trim()){
                case "1" -> viewPaymentDisputes();
                case "2" -> resolvePaymentDispute(liaison);
                case "3" -> viewRatingAppeals();
                case "4" -> resolveRatingAppeal(liaison);
                case "0" -> back = true;
                default -> System.out.println(" -- [ERROR] Invalid Option.");
            }
        }
    }

    private void reportsMenu(User liaison){
        boolean back = false;

        while (!back){
            System.out.println("\n--- REPORTS ---");
            System.out.println("1. Student Placement Report");
            System.out.println("2. Student Earnings Report");
            System.out.println("0. Back");
            System.out.print("Enter choice: ");

            switch (scanner.nextLine().trim()){
                case "1" -> showPlacementReport(liaison);
                case "2" -> showEarningsReport(liaison);
                case "0" -> back = true;
                default -> System.out.println(" -- [ERROR] Invalid Option.");
            }
        }
    }

    // ------------------------------------------------------------------
    // STUDENT VERIFICATION
    // ------------------------------------------------------------------

    private void viewAwaitingStudents(){
        displayAwaitingTable(verDao.getAwaiting(), " STUDENTS AWAITING VERIFICATION ");
    }

    private void viewVerifiedStudents(){
        displayVerifiedTable(verDao.getVerified(), " VERIFIED STUDENTS ");
    }

    private void verifyStudent(User liaison){
        List<VerificationEntry> awaiting = verDao.getAwaiting();
        displayAwaitingTable(awaiting, " SELECT STUDENT TO REVIEW ");

        if (awaiting.isEmpty()) {
            return;
        }

        int id = readIntInput("Enter Student ID to review (or 0 to cancel): ");
        if (id == 0) {
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        VerificationEntry student = null;
        for (VerificationEntry e : awaiting) {
            if (e.student_id() == id) {
                student = e;
                break;
            }
        }

        if (student == null) {
            System.out.println(" -> [ERROR] Student ID not found in the list above.");
            return;
        }

        System.out.println("\n--------------- STUDENT TO REVIEW ---------------");
        System.out.println("Name         : " + student.student_name());
        System.out.println("Email        : " + student.email());
        System.out.println("Course / Year: " + orDash(student.course_year()));
        System.out.println("Status       : " + student.status());
        if (VerificationDao.REJECTED.equals(student.status())) {
            System.out.println("Last remarks : " + orDash(student.remarks()));
        }
        System.out.println("-------------------------------------------------");
        System.out.println("1. Verify (currently enrolled and in good academic standing)");
        System.out.println("2. Reject (not enrolled or not in good standing)");
        System.out.println("0. Cancel");
        System.out.print("Enter choice: ");

        switch (scanner.nextLine().trim()){
            case "1" -> approveStudent(liaison, student);
            case "2" -> rejectStudent(liaison, student);
            default -> System.out.println(" -> Operation Cancelled.");
        }
    }

    private void approveStudent(User liaison, VerificationEntry student){
        System.out.print("Confirm that " + student.student_name()
                + " is currently enrolled and in good academic standing. Type YES to confirm: ");
        if (!scanner.nextLine().trim().equals("YES")) {
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        String remarks = readRemarks("Remarks (optional, Enter to skip): ", false);

        if (verDao.saveVerification(student.student_id(), liaison.user_id(), VerificationDao.VERIFIED, remarks)) {
            System.out.println(" -- " + student.student_name() + " is now verified and can apply to gigs.");
            logDao.logAction(liaison.user_id(), "STUDENT_VERIFIED",
                    "Liaison [" + liaison.user_id() + "] verified enrollment of Student ID "
                            + student.student_id() + " (" + student.student_name() + ")");
        } else {
            System.out.println(" -- [ERROR] Could not save the verification.");
        }
    }

    private void rejectStudent(User liaison, VerificationEntry student){
        String remarks = readRemarks("Reason for rejection (required): ", true);

        if (verDao.saveVerification(student.student_id(), liaison.user_id(), VerificationDao.REJECTED, remarks)) {
            System.out.println(" -- " + student.student_name() + " was rejected. They stay in the awaiting list for a later review.");
            logDao.logAction(liaison.user_id(), "STUDENT_REJECTED",
                    "Liaison [" + liaison.user_id() + "] rejected verification of Student ID "
                            + student.student_id() + " (" + student.student_name() + "): " + remarks);
        } else {
            System.out.println(" -- [ERROR] Could not save the decision.");
        }
    }

    private String readRemarks(String prompt, boolean required){
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();

            if (input.isEmpty() && required) {
                System.out.println(" -> [ERROR] A reason is required.");
                continue;
            }
            if (input.length() > 200) {
                System.out.println(" -> [ERROR] Too long (" + input.length() + " characters). Maximum is 200.");
                continue;
            }
            return input;
        }
    }

    private void displayAwaitingTable(List<VerificationEntry> students, String title){
        System.out.println("\n=====================" + title + "========================");
        if (students.isEmpty()) {
            System.out.println("-- No students are waiting for verification.");
            return;
        }

        // column widths: ID, NAME, EMAIL, COURSE/YEAR, STATUS
        String border = "+" + "-".repeat(6) + "+" + "-".repeat(22) + "+" + "-".repeat(26)
                + "+" + "-".repeat(20) + "+" + "-".repeat(14) + "+";
        String format = "| %-4s | %-20s | %-24s | %-18s | %-12s |%n";

        System.out.println(border);
        System.out.printf(format, "ID", "FULL NAME", "EMAIL", "COURSE / YEAR", "STATUS");
        System.out.println(border);

        for (VerificationEntry s : students) {
            System.out.printf(format,
                    s.student_id(),
                    cut(s.student_name(), 20),
                    cut(s.email(), 24),
                    cut(s.course_year(), 18),
                    cut(s.status(), 12));
        }

        System.out.println(border);
        System.out.println("Total: " + students.size());
    }

    private void displayVerifiedTable(List<VerificationEntry> students, String title){
        System.out.println("\n=====================" + title + "========================");
        if (students.isEmpty()) {
            System.out.println("-- No verified students yet.");
            return;
        }

        // column widths: ID, NAME, COURSE/YEAR, VERIFIED BY, DATE
        String border = "+" + "-".repeat(6) + "+" + "-".repeat(22) + "+" + "-".repeat(20)
                + "+" + "-".repeat(20) + "+" + "-".repeat(12) + "+";
        String format = "| %-4s | %-20s | %-18s | %-18s | %-10s |%n";

        System.out.println(border);
        System.out.printf(format, "ID", "FULL NAME", "COURSE / YEAR", "VERIFIED BY", "DATE");
        System.out.println(border);

        for (VerificationEntry s : students) {
            System.out.printf(format,
                    s.student_id(),
                    cut(s.student_name(), 20),
                    cut(s.course_year(), 18),
                    cut(s.verified_by(), 18),
                    dateOnly(s.date_verified()));
        }

        System.out.println(border);
        System.out.println("Total: " + students.size());
    }

    private int readIntInput(String prompt){
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            try {
                return Integer.parseInt(input);
            } catch (NumberFormatException e) {
                System.out.println(" -> [ERROR] Please enter a valid number.");
            }
        }
    }

    // shortens long text with "..." so it never breaks the table
    private String cut(String text, int max){
        if (text == null) return "";
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }

    private String orDash(String text){
        return (text == null || text.isBlank()) ? "-" : text;
    }

    private String dateOnly(String timestamp){
        if (timestamp == null) return "";
        return timestamp.length() >= 10 ? timestamp.substring(0, 10) : timestamp;
    }

    // ------------------------------------------------------------------
    // GIG REVIEW
    // ------------------------------------------------------------------

    private void viewPendingGigs(){
        displayPendingGigTable(gigReviewDao.getPendingReview(), " GIGS PENDING REVIEW ");
    }

    private void approveGig(User liaison){
        GigListing gig = selectPendingGig(" SELECT GIG TO APPROVE ");
        if (gig == null) {
            return;
        }

        System.out.print("Approve this gig as safe and suitable for students? Type YES to confirm: ");
        if (!scanner.nextLine().trim().equals("YES")) {
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        String remarks = readRemarks("Remarks (optional, Enter to skip): ", false);

        if (gigReviewDao.approveGig(gig.gig_id(), liaison.user_id(), remarks)) {
            System.out.println(" -- Gig approved. It is now visible to students.");
            logDao.logAction(liaison.user_id(), "GIG_APPROVED",
                    "Liaison [" + liaison.user_id() + "] approved gig ID " + gig.gig_id()
                            + " ('" + gig.title() + "' by " + gig.employer_name() + ")");
        }
    }

    private void rejectGig(User liaison){
        GigListing gig = selectPendingGig(" SELECT GIG TO REJECT ");
        if (gig == null) {
            return;
        }

        String reason = readRemarks("Reason for rejection (required, the employer will see it): ", true);

        if (gigReviewDao.rejectGig(gig.gig_id(), liaison.user_id(), reason)) {
            System.out.println(" -- Gig rejected. The employer can edit it and send it back for review.");
            logDao.logAction(liaison.user_id(), "GIG_REJECTED",
                    "Liaison [" + liaison.user_id() + "] rejected gig ID " + gig.gig_id()
                            + " ('" + gig.title() + "' by " + gig.employer_name() + "): " + reason);
        }
    }

    /** Shows the pending gigs, lets the Liaison pick one, and prints its full details. Returns null if cancelled. */
    private GigListing selectPendingGig(String tableTitle){
        List<GigListing> pending = gigReviewDao.getPendingReview();
        displayPendingGigTable(pending, tableTitle);

        if (pending.isEmpty()) {
            return null;
        }

        int id = readIntInput("Enter Gig ID to review (or 0 to cancel): ");
        if (id == 0) {
            System.out.println(" -> Operation Cancelled.");
            return null;
        }

        for (GigListing g : pending) {
            if (g.gig_id() == id) {
                showGigDetails(g);
                return g;
            }
        }

        System.out.println(" -> [ERROR] Gig ID not found in the list above.");
        return null;
    }

    private void showGigDetails(GigListing gig){
        System.out.println("\n================== GIG TO REVIEW ==================");
        System.out.println("Gig ID     : " + gig.gig_id());
        System.out.println("Title      : " + gig.title());
        System.out.println("Category   : " + gig.category());
        System.out.println("Employer   : " + gig.employer_name());
        System.out.println("Pay        : PHP " + money(gig.pay_amount()));
        System.out.println("Deadline   : " + gig.deadline());

        List<String> lines = wrap(gig.description(), 60);
        for (int i = 0; i < lines.size(); i++) {
            System.out.println((i == 0 ? "Description: " : "             ") + lines.get(i));
        }
        System.out.println("===================================================");
    }

    private void displayPendingGigTable(List<GigListing> gigs, String title){
        System.out.println("\n=====================" + title + "========================");
        if (gigs.isEmpty()) {
            System.out.println("-- No gigs are waiting for review.");
            return;
        }

        // column widths: ID, TITLE, CATEGORY, PAY, DEADLINE, EMPLOYER
        String border = "+" + "-".repeat(6) + "+" + "-".repeat(24) + "+" + "-".repeat(20)
                + "+" + "-".repeat(14) + "+" + "-".repeat(12) + "+" + "-".repeat(20) + "+";
        String format = "| %-4s | %-22s | %-18s | %12s | %-10s | %-18s |%n";

        System.out.println(border);
        System.out.printf(format, "ID", "TITLE", "CATEGORY", "PAY (PHP)", "DEADLINE", "EMPLOYER");
        System.out.println(border);

        for (GigListing g : gigs) {
            System.out.printf(format,
                    g.gig_id(),
                    cut(g.title(), 22),
                    cut(g.category(), 18),
                    cut(money(g.pay_amount()), 12),
                    cut(g.deadline(), 10),
                    cut(g.employer_name(), 18));
        }

        System.out.println(border);
        System.out.println("Total: " + gigs.size());
    }

    private String money(double amount){
        return String.format("%,.2f", amount);
    }

    // splits text into lines of at most `width` characters, breaking at spaces
    private List<String> wrap(String text, int width){
        List<String> lines = new ArrayList<>();

        if (text == null || text.isBlank()) {
            lines.add("-");
            return lines;
        }

        StringBuilder line = new StringBuilder();

        for (String word : text.split("\\s+")) {
            while (word.length() > width) {
                if (line.length() > 0) {
                    lines.add(line.toString());
                    line.setLength(0);
                }
                lines.add(word.substring(0, width));
                word = word.substring(width);
            }

            if (line.length() > 0 && line.length() + 1 + word.length() > width) {
                lines.add(line.toString());
                line.setLength(0);
            }

            if (line.length() > 0) {
                line.append(' ');
            }
            line.append(word);
        }

        if (line.length() > 0) {
            lines.add(line.toString());
        }

        return lines;
    }

    // ------------------------------------------------------------------
    // DISPUTES & APPEALS
    // ------------------------------------------------------------------

    private void viewPaymentDisputes(){
        DisputeTables.printDisputes(disputeDao.getAll(), " PAYMENT DISPUTES ");
    }

    private void viewRatingAppeals(){
        DisputeTables.printAppeals(appealDao.getAll(), " RATING APPEALS ");
    }

    private void resolvePaymentDispute(User liaison){
        List<PaymentDispute> open = disputeDao.getOpen();
        DisputeTables.printDisputes(open, " OPEN PAYMENT DISPUTES ");

        if (open.isEmpty()) {
            return;
        }

        int id = readIntInput("Enter Dispute ID to resolve (or 0 to cancel): ");
        if (id == 0) {
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        PaymentDispute dispute = null;
        for (PaymentDispute d : open) {
            if (d.dispute_id() == id) {
                dispute = d;
                break;
            }
        }

        if (dispute == null) {
            System.out.println(" -> [ERROR] Dispute ID not found in the list above.");
            return;
        }

        System.out.println("\n================ PAYMENT DISPUTE ================");
        System.out.println("Dispute ID    : " + dispute.dispute_id());
        System.out.println("Gig           : " + dispute.gig_title());
        System.out.println("Student       : " + dispute.student_name());
        System.out.println("Employer      : " + dispute.employer_name());
        System.out.println("Pay           : PHP " + money(dispute.pay_amount()));
        System.out.println("Job status    : " + dispute.application_status());
        System.out.println("Filed by      : " + dispute.filed_by_name() + " (" + dispute.filed_by_role() + ")");
        System.out.println("Filed on      : " + dateOnly(dispute.date_filed()));
        System.out.println("Reason        : " + dispute.reason());
        System.out.println("=================================================");
        System.out.println("1. Payment confirmed (job moves to 'Payment Marked Received')");
        System.out.println("2. No change (dismissed, or settled outside the system)");
        System.out.println("0. Cancel");
        System.out.print("Enter choice: ");

        String outcome;
        switch (scanner.nextLine().trim()){
            case "1" -> outcome = DisputeDao.PAYMENT_CONFIRMED;
            case "2" -> outcome = DisputeDao.NO_CHANGE;
            default -> {
                System.out.println(" -> Operation Cancelled.");
                return;
            }
        }

        String notes = readRemarks("Resolution notes (required, both sides will see them): ", true);

        if (disputeDao.resolve(dispute.dispute_id(), liaison.user_id(), outcome, notes)) {
            System.out.println(" -- Dispute resolved: " + outcome + ".");
            logDao.logAction(liaison.user_id(), "DISPUTE_RESOLVED",
                    "Liaison [" + liaison.user_id() + "] resolved payment dispute " + dispute.dispute_id()
                            + " ('" + dispute.gig_title() + "'): " + outcome);
        }
    }

    private void resolveRatingAppeal(User liaison){
        List<RatingAppeal> open = appealDao.getOpen();
        DisputeTables.printAppeals(open, " OPEN RATING APPEALS ");

        if (open.isEmpty()) {
            return;
        }

        int id = readIntInput("Enter Appeal ID to resolve (or 0 to cancel): ");
        if (id == 0) {
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        RatingAppeal appeal = null;
        for (RatingAppeal a : open) {
            if (a.appeal_id() == id) {
                appeal = a;
                break;
            }
        }

        if (appeal == null) {
            System.out.println(" -> [ERROR] Appeal ID not found in the list above.");
            return;
        }

        System.out.println("\n================= RATING APPEAL =================");
        System.out.println("Appeal ID        : " + appeal.appeal_id());
        System.out.println("Gig              : " + appeal.gig_title());
        System.out.println("Student          : " + appeal.student_name());
        System.out.println("Employer         : " + appeal.employer_name());
        System.out.println("Rating given     : " + appeal.original_rating() + " / 5");
        System.out.println("Employer comment : " + orDash(appeal.review_comment()));
        System.out.println("Filed on         : " + dateOnly(appeal.date_filed()));
        System.out.println("Student's reason : " + appeal.reason());
        System.out.println("=================================================");
        System.out.println("1. Grant the appeal (change the rating)");
        System.out.println("2. Deny the appeal (keep the rating)");
        System.out.println("0. Cancel");
        System.out.print("Enter choice: ");

        boolean granted;
        switch (scanner.nextLine().trim()){
            case "1" -> granted = true;
            case "2" -> granted = false;
            default -> {
                System.out.println(" -> Operation Cancelled.");
                return;
            }
        }

        int newRating = 0;
        if (granted) {
            newRating = readCorrectedRating(appeal.original_rating());
            if (newRating == 0) {
                System.out.println(" -> Operation Cancelled.");
                return;
            }
        }

        String notes = readRemarks("Resolution notes (required, the student will see them): ", true);

        if (appealDao.resolve(appeal.appeal_id(), liaison.user_id(), granted, newRating, notes)) {
            if (granted) {
                System.out.println(" -- Appeal granted. The rating changed from " + appeal.original_rating()
                        + " to " + newRating + ".");
            } else {
                System.out.println(" -- Appeal denied. The rating stays at " + appeal.original_rating() + ".");
            }
            logDao.logAction(liaison.user_id(), "APPEAL_RESOLVED",
                    "Liaison [" + liaison.user_id() + "] " + (granted ? "granted" : "denied")
                            + " rating appeal " + appeal.appeal_id() + " by " + appeal.student_name()
                            + (granted ? " (rating " + appeal.original_rating() + " -> " + newRating + ")" : ""));
        }
    }

    /** Returns 1-5, or 0 if the Liaison typed 0 to cancel. The new rating must differ from the old one. */
    private int readCorrectedRating(int original){
        while (true) {
            int value = readIntInput("Corrected rating (1-5, different from " + original + ", 0 to cancel): ");
            if (value == 0) {
                return 0;
            }
            if (value < 1 || value > 5) {
                System.out.println(" -> [ERROR] Rating must be from 1 to 5.");
            } else if (value == original) {
                System.out.println(" -> [ERROR] That is the same as the current rating. Deny the appeal instead.");
            } else {
                return value;
            }
        }
    }

    // ------------------------------------------------------------------
    // REPORTS
    // ------------------------------------------------------------------

    private void showPlacementReport(User liaison){
        List<PlacementRow> rows = reportDao.getPlacementRows();

        if (rows.isEmpty()) {
            System.out.println("\n-- No active student freelancers yet.");
            return;
        }

        int verified = 0;
        int placed = 0;
        int completedJobs = 0;
        for (PlacementRow r : rows) {
            if (VerificationDao.VERIFIED.equals(r.verification())) verified++;
            if (r.placed() > 0) placed++;
            completedJobs += r.completed();
        }
        double rate = 100.0 * placed / rows.size();

        System.out.println("\n============ STUDENT PLACEMENT REPORT ============");
        System.out.println("Active student freelancers : " + rows.size());
        System.out.println("Verified by the Liaison    : " + verified);
        System.out.println("Placed (1+ accepted job)   : " + placed);
        System.out.println(String.format("Placement rate             : %.1f%% (placed / active students)", rate));
        System.out.println("Jobs completed             : " + completedJobs);
        System.out.println("==================================================");

        // column widths: ID, NAME, COURSE/YEAR, VERIFIED, APPLIED, PLACED, COMPLETED
        String border = "+" + "-".repeat(6) + "+" + "-".repeat(22) + "+" + "-".repeat(18)
                + "+" + "-".repeat(14) + "+" + "-".repeat(9) + "+" + "-".repeat(8) + "+" + "-".repeat(11) + "+";
        String format = "| %-4s | %-20s | %-16s | %-12s | %7s | %6s | %9s |%n";

        System.out.println(border);
        System.out.printf(format, "ID", "FULL NAME", "COURSE / YEAR", "VERIFIED", "APPLIED", "PLACED", "COMPLETED");
        System.out.println(border);

        for (PlacementRow r : rows) {
            System.out.printf(format,
                    r.student_id(),
                    cut(r.student_name(), 20),
                    cut(r.course_year(), 16),
                    cut(r.verification(), 12),
                    r.applied(),
                    r.placed(),
                    r.completed());
        }

        System.out.println(border);
        System.out.println("Total: " + rows.size());

        offerExport(liaison, "Student Placement Report", "student_placement_report",
                new String[]{"Student ID", "Full Name", "Course / Year", "Verification",
                        "Applications", "Jobs Accepted", "Jobs Completed", "Placement Status"},
                () -> {
                    List<String[]> csv = new ArrayList<>();
                    for (PlacementRow r : rows) {
                        csv.add(new String[]{
                                String.valueOf(r.student_id()),
                                r.student_name(),
                                r.course_year(),
                                r.verification(),
                                String.valueOf(r.applied()),
                                String.valueOf(r.placed()),
                                String.valueOf(r.completed()),
                                r.placed() > 0 ? "Placed" : "Not Placed"
                        });
                    }
                    return csv;
                });
    }

    private void showEarningsReport(User liaison){
        List<EarningsRow> rows = reportDao.getEarningsRows();

        if (rows.isEmpty()) {
            System.out.println("\n-- No completed jobs yet, so there are no earnings to report.");
            return;
        }

        double totalPaid = 0;
        int totalJobs = 0;
        EarningsRow topRated = null;
        for (EarningsRow r : rows) {
            totalPaid += r.earned();
            totalJobs += r.jobs();
            if (r.avg_rating() >= 0 && (topRated == null || r.avg_rating() > topRated.avg_rating())) {
                topRated = r;
            }
        }

        System.out.println("\n============ STUDENT EARNINGS REPORT ============");
        System.out.println("Students with completed jobs : " + rows.size());
        System.out.println("Jobs completed               : " + totalJobs);
        System.out.println("Total earned (PHP)           : " + money(totalPaid));
        System.out.println("Top earner                   : " + rows.get(0).student_name()
                + " (PHP " + money(rows.get(0).earned()) + ")");
        System.out.println("Top rated                    : " + (topRated == null
                ? "No ratings yet"
                : topRated.student_name() + String.format(" (%.1f / 5)", topRated.avg_rating())));
        System.out.println("=================================================");

        // column widths: RANK, NAME, COURSE/YEAR, JOBS, EARNED, AVG RATING
        String border = "+" + "-".repeat(6) + "+" + "-".repeat(22) + "+" + "-".repeat(18)
                + "+" + "-".repeat(7) + "+" + "-".repeat(16) + "+" + "-".repeat(12) + "+";
        String format = "| %-4s | %-20s | %-16s | %5s | %14s | %-10s |%n";

        System.out.println(border);
        System.out.printf(format, "RANK", "FULL NAME", "COURSE / YEAR", "JOBS", "EARNED (PHP)", "AVG RATING");
        System.out.println(border);

        int rank = 1;
        for (EarningsRow r : rows) {
            String rating = r.avg_rating() < 0 ? "-" : String.format("%.1f (%d)", r.avg_rating(), r.rating_count());
            System.out.printf(format,
                    rank++,
                    cut(r.student_name(), 20),
                    cut(r.course_year(), 16),
                    r.jobs(),
                    cut(money(r.earned()), 14),
                    rating);
        }

        System.out.println(border);
        System.out.println("Total: " + rows.size());

        offerExport(liaison, "Student Earnings Report", "student_earnings_report",
                new String[]{"Student ID", "Student Name", "Course / Year", "Gig Title", "Category",
                        "Employer", "Pay (PHP)", "Date Completed", "Rating Received", "Student Total Earned (PHP)"},
                () -> {
                    Map<Integer, Double> totals = new HashMap<>();
                    for (EarningsRow r : rows) {
                        totals.put(r.student_id(), r.earned());
                    }

                    List<String[]> csv = new ArrayList<>();
                    for (EarningsDetail d : reportDao.getEarningsDetail()) {
                        csv.add(new String[]{
                                String.valueOf(d.student_id()),
                                d.student_name(),
                                d.course_year(),
                                d.gig_title(),
                                d.category(),
                                d.employer_name(),
                                String.format(Locale.ROOT, "%.2f", d.pay_amount()),
                                dateOnly(d.date_completed()),
                                d.rating() > 0 ? String.valueOf(d.rating()) : "",
                                String.format(Locale.ROOT, "%.2f", totals.getOrDefault(d.student_id(), 0.0))
                        });
                    }
                    return csv;
                });
    }

    /** Asks whether to save the report as a CSV file, and writes it if the Liaison confirms. */
    private void offerExport(User liaison, String reportName, String baseName,
                             String[] header, Supplier<List<String[]>> rowBuilder){

        System.out.print("\nExport this report to a CSV file? Type YES to export (anything else to skip): ");
        if (!scanner.nextLine().trim().equalsIgnoreCase("YES")) {
            return;
        }

        Path file = CsvExporter.export(baseName, header, rowBuilder.get());

        if (file == null) {
            System.out.println(" -- [ERROR] The file could not be saved.");
            return;
        }

        System.out.println(" -- Saved: " + file);
        System.out.println("    Open it in Excel or Google Sheets.");
        logDao.logAction(liaison.user_id(), "REPORT_EXPORTED",
                "Liaison [" + liaison.user_id() + "] exported the " + reportName + " to "
                        + file.getFileName());
    }

    // ------------------------------------------------------------------
    // PLACEHOLDER
    // ------------------------------------------------------------------

    private void comingSoon(String feature){
        System.out.println(" -- [Coming Soon] \"" + feature + "\" is not available yet.");
    }
}