package com.scc.ui;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.ApplicationDao;
import com.scc.dao.DisputeDao;
import com.scc.dao.GigDao;
import com.scc.dao.GigReviewDao;
import com.scc.dao.ReviewDao;
import com.scc.dao.StudentProfileDao;
import com.scc.model.Application;
import com.scc.model.Gig;
import com.scc.model.PaymentDispute;
import com.scc.model.Review;
import com.scc.model.StudentProfile;
import com.scc.model.User;
import com.scc.model.WorkEntry;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class EmployerMenu {

    private static final String[] CATEGORIES = GigDao.CATEGORIES;

    private final Scanner scanner;
    private final GigDao gigDao = new GigDao();
    private final ApplicationDao appDao = new ApplicationDao();
    private final ReviewDao reviewDao = new ReviewDao();
    private final StudentProfileDao profileDao = new StudentProfileDao();
    private final ActivityLogDao logDao = new ActivityLogDao();
    private final GigReviewDao gigReviewDao = new GigReviewDao();
    private final DisputeDao disputeDao = new DisputeDao();

    public EmployerMenu(Scanner scanner){
        this.scanner = scanner;
    }

    public void display(User employer){
        boolean loggedIn = true;
        while (loggedIn){
            System.out.println("\n=============================================");
            System.out.println("              EMPLOYER DASHBOARD             ");
            System.out.println("=============================================");
            System.out.println("1. Manage Gigs");
            System.out.println("2. Applicants & Work Progress");
            System.out.println("3. Rate Students");
            System.out.println("4. Payment Disputes");
            System.out.println("5. Logout");
            System.out.print("Enter Choice: ");

            switch (scanner.nextLine().trim()){
                case "1" -> manageGigsMenu(employer);
                case "2" -> applicantsMenu(employer);
                case "3" -> rateStudents(employer);
                case "4" -> paymentDisputesMenu(employer);
                case "5" -> {
                    loggedIn = false;
                    logDao.logAction(employer.user_id(), "LOGOUT",
                            "Employer [" + employer.user_id() + "] logged out");
                    System.out.println(" -- Logged out. Goodbye, " + employer.full_name() + "!");
                }
                default -> System.out.println(" -- [ERROR] Invalid Option.");
            }
        }
    }

    // ------------------------------------------------------------------
    // SUBMENUS
    // ------------------------------------------------------------------

    private void manageGigsMenu(User employer){
        boolean back = false;

        while (!back){
            System.out.println("\n--- MANAGE GIGS ---");
            System.out.println("1. Post New Gig");
            System.out.println("2. View My Gigs");
            System.out.println("3. Edit Gig");
            System.out.println("4. Close Gig");
            System.out.println("5. Close All Expired Gigs");
            System.out.println("0. Back");
            System.out.print("Enter choice: ");

            switch (scanner.nextLine().trim()){
                case "1" -> postGig(employer);
                case "2" -> viewMyGigs(employer);
                case "3" -> editGig(employer);
                case "4" -> closeGig(employer);
                case "5" -> closeExpiredGigs(employer);
                case "0" -> back = true;
                default -> System.out.println(" -- [ERROR] Invalid Option.");
            }
        }
    }

    private void applicantsMenu(User employer){
        boolean back = false;

        while (!back){
            System.out.println("\n--- APPLICANTS & WORK PROGRESS ---");
            System.out.println("1. View Applicants & Student Profiles");
            System.out.println("2. Accept / Reject Applicants");
            System.out.println("3. Approve Submitted Work");
            System.out.println("4. Complete & Close Gig (after payment received)");
            System.out.println("0. Back");
            System.out.print("Enter choice: ");

            switch (scanner.nextLine().trim()){
                case "1" -> viewApplicants(employer);
                case "2" -> acceptOrRejectApplicant(employer);
                case "3" -> approveWork(employer);
                case "4" -> completeAndClose(employer);
                case "0" -> back = true;
                default -> System.out.println(" -- [ERROR] Invalid Option.");
            }
        }
    }

    // ------------------------------------------------------------------
    // GIGS
    // ------------------------------------------------------------------

    private void postGig(User employer){
        System.out.println("\n--- POST NEW GIG (enter 0 at any prompt to cancel) ---");

        String title = readNonEmpty("Title: ", null);
        if (title == null) { System.out.println(" -> Operation Cancelled."); return; }

        String category = readCategory(null);
        if (category == null) { System.out.println(" -> Operation Cancelled."); return; }

        String description = readNonEmpty("Description: ", null);
        if (description == null) { System.out.println(" -> Operation Cancelled."); return; }

        Double pay = readPay("Pay amount in PHP: ", null);
        if (pay == null) { System.out.println(" -> Operation Cancelled."); return; }

        String deadline = readDeadline("Deadline (YYYY-MM-DD): ", null);
        if (deadline == null) { System.out.println(" -> Operation Cancelled."); return; }

        int gigId = gigDao.createGig(employer.user_id(), title, category, description, pay, deadline);

        if (gigId == -1) {
            System.out.println(" -- [ERROR] Gig could not be posted.");
            return;
        }

        System.out.println(" -- Gig posted (ID " + gigId + "). It goes live once the Student Employment Liaison approves it.");
        logDao.logAction(employer.user_id(), "GIG_POSTED",
                "Employer [" + employer.user_id() + "] posted gig ID " + gigId + ": '" + title
                        + "' (" + category + ", PHP " + money(pay) + ", due " + deadline + ")");
    }

    private void viewMyGigs(User employer){
        List<Gig> gigs = gigDao.getByEmployer(employer.user_id());
        displayGigTable(gigs, " MY GIGS ");

        boolean anyRejected = false;
        for (Gig g : gigs) {
            if (GigDao.STATUS_REJECTED.equals(g.status())) {
                if (!anyRejected) {
                    System.out.println("\nRejected by the Liaison:");
                    anyRejected = true;
                }
                String note = gigReviewDao.getRejectionNote(g.gig_id());
                System.out.println("  - Gig " + g.gig_id() + " '" + cut(g.title(), 30) + "': "
                        + (note == null || note.isBlank() ? "(no reason given)" : note));
            }
        }
        if (anyRejected) {
            System.out.println("Edit a rejected gig to fix it. It is then sent back for review.");
        }
    }

    private void editGig(User employer){
        List<Gig> gigs = gigDao.getByEmployer(employer.user_id());
        displayGigTable(gigs, " SELECT GIG TO EDIT ");

        if (gigs.isEmpty()) {
            return;
        }

        Gig gig = pickGig(gigs, "Enter Gig ID to edit (or 0 to cancel): ");
        if (gig == null) {
            return;
        }

        if (!GigDao.canEditOrClose(gig.status())) {
            System.out.println(" -> [ERROR] A " + gig.status() + " gig can't be edited.");
            return;
        }

        System.out.println("\n--- EDIT GIG (press Enter to keep the current value, 0 to cancel) ---");

        String title = readNonEmpty("Title [" + cut(gig.title(), 40) + "]: ", gig.title());
        if (title == null) { System.out.println(" -> Operation Cancelled."); return; }

        String category = readCategory(gig.category());
        if (category == null) { System.out.println(" -> Operation Cancelled."); return; }

        String description = readNonEmpty("Description [" + cut(gig.description(), 40) + "]: ", gig.description());
        if (description == null) { System.out.println(" -> Operation Cancelled."); return; }

        Double pay = readPay("Pay amount [" + money(gig.pay_amount()) + "]: ", gig.pay_amount());
        if (pay == null) { System.out.println(" -> Operation Cancelled."); return; }

        String deadline = readDeadline("Deadline [" + gig.deadline() + "]: ", gig.deadline());
        if (deadline == null) { System.out.println(" -> Operation Cancelled."); return; }

        if (gigDao.updateGig(gig.gig_id(), employer.user_id(), title, category, description, pay, deadline)) {
            System.out.println(" -- Gig ID " + gig.gig_id() + " updated and sent to the Liaison for review.");
            logDao.logAction(employer.user_id(), "GIG_EDITED",
                    "Employer [" + employer.user_id() + "] edited gig ID " + gig.gig_id() + ": '" + title
                            + "' (" + category + ", PHP " + money(pay) + ", due " + deadline + ")");
        } else {
            System.out.println(" -- [ERROR] Gig could not be updated. It may no longer be open.");
        }
    }

    // "Closing" is a soft delete: the gig stays in the database with status Closed.
    private void closeGig(User employer){
        List<Gig> gigs = gigDao.getByEmployer(employer.user_id());
        displayGigTable(gigs, " SELECT GIG TO CLOSE ");

        if (gigs.isEmpty()) {
            return;
        }

        Gig gig = pickGig(gigs, "Enter Gig ID to close (or 0 to cancel): ");
        if (gig == null) {
            return;
        }

        if (!GigDao.canEditOrClose(gig.status())) {
            System.out.println(" -> [ERROR] A " + gig.status() + " gig can't be closed.");
            return;
        }

        if (!confirm("Close gig '" + cut(gig.title(), 30) + "' (ID " + gig.gig_id() + ")?")) {
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        if (gigDao.closeGig(gig.gig_id(), employer.user_id())) {
            System.out.println(" -- Gig closed.");
            logDao.logAction(employer.user_id(), "GIG_CLOSED",
                    "Employer [" + employer.user_id() + "] closed gig ID " + gig.gig_id()
                            + " ('" + gig.title() + "')");
        } else {
            System.out.println(" -- [ERROR] Gig could not be closed.");
        }
    }

    private void closeExpiredGigs(User employer){
        int closed = gigDao.closeExpiredGigs(employer.user_id());

        if (closed < 0) {
            System.out.println(" -- [ERROR] Could not close expired gigs.");
            return;
        }

        if (closed == 0) {
            System.out.println(" -- No expired Open gigs found.");
            return;
        }

        System.out.println(" -- " + closed + " expired gig(s) closed.");
        logDao.logAction(employer.user_id(), "GIG_CLOSED",
                "Employer [" + employer.user_id() + "] closed " + closed + " expired gig(s)");
    }

    // ------------------------------------------------------------------
    // APPLICANTS & WORK PROGRESS
    // ------------------------------------------------------------------

    private void viewApplicants(User employer){
        List<Application> apps = appDao.getByEmployer(employer.user_id(), null);
        displayApplicationTable(apps, " APPLICATIONS TO MY GIGS ");

        if (apps.isEmpty()) {
            return;
        }

        Application app = pickApplication(apps, "Enter Application ID to view the student's profile (or 0 to go back): ");
        if (app == null) {
            return;
        }

        showStudentProfile(app);
    }

    private void showStudentProfile(Application app){
        int studentId = app.student_id();
        StudentProfile profile = profileDao.getByUserId(studentId);

        System.out.println("\n=============== STUDENT PROFILE ===============");
        System.out.println("Name         : " + app.student_name());

        if (profile == null) {
            System.out.println("(This student has not filled in a profile yet.)");
        } else {
            System.out.println("Course / Year: " + orDash(profile.course_year()));
            System.out.println("Skills       : " + orDash(profile.skills()));
            System.out.println("Availability : " + orDash(profile.availability()));
            System.out.println("Bio          : " + orDash(profile.bio()));
        }

        List<Review> reviews = reviewDao.getReviewsForUser(studentId);
        double avg = reviewDao.getAverageRating(studentId);

        if (avg < 0) {
            System.out.println("Rating       : No ratings yet");
        } else {
            System.out.println(String.format("Rating       : %.1f / 5 (%d review%s)",
                    avg, reviews.size(), reviews.size() == 1 ? "" : "s"));
        }

        List<WorkEntry> history = appDao.getWorkHistory(studentId);
        System.out.println("\nWork history:");
        if (history.isEmpty()) {
            System.out.println("  (no completed jobs yet)");
        } else {
            for (WorkEntry w : history) {
                System.out.println(String.format("  - %s | %s | PHP %s | completed %s",
                        w.gig_title(), w.employer_name(), money(w.pay_amount()), dateOnly(w.date_completed())));
            }
        }

        System.out.println("\nLatest reviews:");
        if (reviews.isEmpty()) {
            System.out.println("  (none)");
        } else {
            int shown = Math.min(reviews.size(), 5);
            for (int i = 0; i < shown; i++) {
                Review r = reviews.get(i);
                String comment = (r.comment() == null || r.comment().isBlank()) ? "" : " - \"" + r.comment() + "\"";
                System.out.println("  - " + r.rating() + "/5 by " + r.reviewer_name()
                        + " for '" + r.gig_title() + "'" + comment);
            }
        }

        System.out.println("===============================================");
    }

    private void acceptOrRejectApplicant(User employer){
        List<Application> pending = appDao.getByEmployer(employer.user_id(), ApplicationDao.PENDING);
        displayApplicationTable(pending, " PENDING APPLICANTS ");

        if (pending.isEmpty()) {
            return;
        }

        Application app = pickApplication(pending, "Enter Application ID to review (or 0 to cancel): ");
        if (app == null) {
            return;
        }

        System.out.println("\nApplicant : " + app.student_name() + " (" + orDash(app.course_year()) + ")");
        System.out.println("Gig       : " + app.gig_title());
        System.out.println("Message   : " + orDash(app.message()));
        System.out.println("\n1. Accept");
        System.out.println("2. Reject");
        System.out.println("0. Cancel");
        System.out.print("Enter choice: ");

        String choice = scanner.nextLine().trim();

        switch (choice) {
            case "1" -> {
                if (appDao.acceptApplication(app.application_id(), employer.user_id())) {
                    System.out.println(" -- Accepted " + app.student_name() + ". The gig is now Filled.");
                    logStatusChange(employer, app, ApplicationDao.PENDING, ApplicationDao.ACCEPTED);
                }
            }
            case "2" -> {
                if (confirm("Reject " + app.student_name() + "?")) {
                    if (appDao.rejectApplication(app.application_id(), employer.user_id())) {
                        System.out.println(" -- Application rejected.");
                        logStatusChange(employer, app, ApplicationDao.PENDING, ApplicationDao.REJECTED);
                    }
                } else {
                    System.out.println(" -> Operation Cancelled.");
                }
            }
            default -> System.out.println(" -> Operation Cancelled.");
        }
    }

    private void approveWork(User employer){
        List<Application> submitted = appDao.getByEmployer(employer.user_id(), ApplicationDao.WORK_SUBMITTED);
        displayApplicationTable(submitted, " WORK WAITING FOR YOUR APPROVAL ");

        if (submitted.isEmpty()) {
            return;
        }

        Application app = pickApplication(submitted, "Enter Application ID to approve (or 0 to cancel): ");
        if (app == null) {
            return;
        }

        if (!confirm("Approve the work submitted by " + app.student_name() + " for '" + cut(app.gig_title(), 30) + "'?")) {
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        if (appDao.approveWork(app.application_id(), employer.user_id())) {
            System.out.println(" -- Work approved. Once the student marks payment as received, you can close the gig.");
            logStatusChange(employer, app, ApplicationDao.WORK_SUBMITTED, ApplicationDao.EMPLOYER_APPROVED);
        }
    }

    private void completeAndClose(User employer){
        List<Application> paid = appDao.getByEmployer(employer.user_id(), ApplicationDao.PAYMENT_RECEIVED);
        displayApplicationTable(paid, " PAYMENT RECEIVED - READY TO CLOSE ");

        if (paid.isEmpty()) {
            return;
        }

        Application app = pickApplication(paid, "Enter Application ID to complete & close (or 0 to cancel): ");
        if (app == null) {
            return;
        }

        if (!confirm("Mark '" + cut(app.gig_title(), 30) + "' by " + app.student_name() + " as completed?")) {
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        if (appDao.completeAndClose(app.application_id(), employer.user_id())) {
            System.out.println(" -- Gig completed and closed. You can now rate this student under 'Rate Students'.");
            logStatusChange(employer, app, ApplicationDao.PAYMENT_RECEIVED, ApplicationDao.COMPLETED);
        }
    }

    private void logStatusChange(User employer, Application app, String from, String to){
        logDao.logAction(employer.user_id(), "APPLICATION_STATUS",
                "Employer [" + employer.user_id() + "] changed application " + app.application_id()
                        + " (" + app.student_name() + ", gig '" + app.gig_title() + "') from "
                        + from + " to " + to);
    }

    // ------------------------------------------------------------------
    // RATINGS
    // ------------------------------------------------------------------

    private void rateStudents(User employer){
        List<Application> toRate = appDao.getUnratedCompleted(employer.user_id());
        displayApplicationTable(toRate, " COMPLETED JOBS YOU HAVE NOT RATED ");

        if (toRate.isEmpty()) {
            return;
        }

        Application app = pickApplication(toRate, "Enter Application ID to rate (or 0 to cancel): ");
        if (app == null) {
            return;
        }

        int rating = readRating("Rating for " + app.student_name() + " (1-5, 0 to cancel): ");
        if (rating == 0) {
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        System.out.print("Comment (optional, press Enter to skip): ");
        String comment = scanner.nextLine().trim();

        if (reviewDao.addReview(app.gig_id(), employer.user_id(), app.student_id(), rating, comment)) {
            System.out.println(" -- Rating saved. Thank you!");
            logDao.logAction(employer.user_id(), "REVIEW_SUBMITTED",
                    "Employer [" + employer.user_id() + "] rated " + app.student_name() + " "
                            + rating + "/5 for gig '" + app.gig_title() + "'");
        }
    }

    private int readRating(String prompt){
        while (true) {
            int value = readIntInput(prompt);
            if (value >= 0 && value <= 5) {
                return value;
            }
            System.out.println(" -> [ERROR] Rating must be from 1 to 5.");
        }
    }

    // ------------------------------------------------------------------
    // PAYMENT DISPUTES
    // ------------------------------------------------------------------

    private void paymentDisputesMenu(User employer){
        boolean back = false;

        while (!back){
            System.out.println("\n--- PAYMENT DISPUTES ---");
            System.out.println("1. Report a Payment Dispute");
            System.out.println("2. View My Payment Disputes");
            System.out.println("0. Back");
            System.out.print("Enter choice: ");

            switch (scanner.nextLine().trim()){
                case "1" -> reportPaymentDispute(employer);
                case "2" -> viewMyDisputes(employer);
                case "0" -> back = true;
                default -> System.out.println(" -- [ERROR] Invalid Option.");
            }
        }
    }

    private void reportPaymentDispute(User employer){
        List<Application> eligible = new ArrayList<>();
        for (Application a : appDao.getByEmployer(employer.user_id(), null)) {
            if (DisputeDao.canDispute(a.status())) {
                eligible.add(a);
            }
        }

        displayApplicationTable(eligible, " JOBS YOU CAN REPORT A PAYMENT PROBLEM FOR ");

        if (eligible.isEmpty()) {
            System.out.println("(You can report a payment dispute once you have approved a student's work.)");
            return;
        }

        Application app = pickApplication(eligible, "Enter Application ID to report (or 0 to cancel): ");
        if (app == null) {
            return;
        }

        String reason = readReason("What is the problem? (0 to cancel): ");
        if (reason == null) {
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        if (!confirm("Send this dispute to the Student Employment Liaison?")) {
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        if (disputeDao.fileDispute(app.application_id(), employer.user_id(), reason)) {
            System.out.println(" -- Dispute sent. The Liaison will review it.");
            logDao.logAction(employer.user_id(), "DISPUTE_FILED",
                    "Employer [" + employer.user_id() + "] filed a payment dispute on application "
                            + app.application_id() + " (" + app.student_name() + ", gig '" + app.gig_title() + "')");
        }
    }

    private void viewMyDisputes(User employer){
        List<PaymentDispute> disputes = disputeDao.getByUser(employer.user_id());

        DisputeTables.printDisputes(disputes, " MY PAYMENT DISPUTES ");
        DisputeTables.printDecisions(disputes, null);
    }

    /** Returns the reason typed (up to 300 characters), or null if the employer typed 0 to cancel. */
    private String readReason(String prompt){
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();

            if (input.equals("0")) return null;
            if (input.isEmpty()) {
                System.out.println(" -> [ERROR] Please explain the problem.");
                continue;
            }
            if (input.length() > 300) {
                System.out.println(" -> [ERROR] Too long (" + input.length() + " characters). Maximum is 300.");
                continue;
            }
            return input;
        }
    }

    // ------------------------------------------------------------------
    // TABLES
    // ------------------------------------------------------------------

    private void displayGigTable(List<Gig> gigs, String title){
        System.out.println("\n=====================" + title + "========================");
        if (gigs.isEmpty()) {
            System.out.println("-- No Records Found");
            return;
        }

        // column widths: ID, TITLE, CATEGORY, PAY, DEADLINE, STATUS
        String border = "+" + "-".repeat(6) + "+" + "-".repeat(24) + "+" + "-".repeat(20)
                + "+" + "-".repeat(14) + "+" + "-".repeat(12) + "+" + "-".repeat(16) + "+";
        String format = "| %-4s | %-22s | %-18s | %12s | %-10s | %-14s |%n";

        System.out.println(border);
        System.out.printf(format, "ID", "TITLE", "CATEGORY", "PAY (PHP)", "DEADLINE", "STATUS");
        System.out.println(border);

        for (Gig g : gigs) {
            System.out.printf(format,
                    g.gig_id(),
                    cut(g.title(), 22),
                    cut(g.category(), 18),
                    cut(money(g.pay_amount()), 12),
                    cut(g.deadline(), 10),
                    cut(g.status(), 14));
        }

        System.out.println(border);
        System.out.println("Total: " + gigs.size());
    }

    private void displayApplicationTable(List<Application> apps, String title){
        System.out.println("\n=====================" + title + "========================");
        if (apps.isEmpty()) {
            System.out.println("-- No Records Found");
            return;
        }

        // column widths: ID, GIG, STUDENT, COURSE/YEAR, APPLIED, STATUS
        String border = "+" + "-".repeat(6) + "+" + "-".repeat(22) + "+" + "-".repeat(20)
                + "+" + "-".repeat(16) + "+" + "-".repeat(12) + "+" + "-".repeat(25) + "+";
        String format = "| %-4s | %-20s | %-18s | %-14s | %-10s | %-23s |%n";

        System.out.println(border);
        System.out.printf(format, "ID", "GIG", "STUDENT", "COURSE / YEAR", "APPLIED", "STATUS");
        System.out.println(border);

        for (Application a : apps) {
            System.out.printf(format,
                    a.application_id(),
                    cut(a.gig_title(), 20),
                    cut(a.student_name(), 18),
                    cut(a.course_year(), 14),
                    dateOnly(a.date_applied()),
                    cut(a.status(), 23));
        }

        System.out.println(border);
        System.out.println("Total: " + apps.size());
    }

    // ------------------------------------------------------------------
    // PICKERS
    // ------------------------------------------------------------------

    private Gig pickGig(List<Gig> gigs, String prompt){
        int id = readIntInput(prompt);
        if (id == 0) {
            System.out.println(" -> Operation Cancelled.");
            return null;
        }

        for (Gig g : gigs) {
            if (g.gig_id() == id) {
                return g;
            }
        }

        System.out.println(" -> [ERROR] Gig ID not found in your list.");
        return null;
    }

    private Application pickApplication(List<Application> apps, String prompt){
        int id = readIntInput(prompt);
        if (id == 0) {
            System.out.println(" -> Operation Cancelled.");
            return null;
        }

        for (Application a : apps) {
            if (a.application_id() == id) {
                return a;
            }
        }

        System.out.println(" -> [ERROR] Application ID not found in the list above.");
        return null;
    }

    // ------------------------------------------------------------------
    // INPUT HELPERS
    // ------------------------------------------------------------------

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

    private boolean confirm(String question){
        System.out.print(question + " Type YES to confirm: ");
        return scanner.nextLine().trim().equals("YES");
    }

    /** Returns the typed text, "keep" if Enter was pressed and keep is not null, or null if the user typed 0. */
    private String readNonEmpty(String prompt, String keep){
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();

            if (input.equals("0")) return null;
            if (input.isEmpty()) {
                if (keep != null) return keep;
                System.out.println(" -> [ERROR] This field cannot be empty.");
                continue;
            }
            return input;
        }
    }

    private String readCategory(String current){
        System.out.println("Category:");
        for (int i = 0; i < CATEGORIES.length; i++) {
            System.out.println("  " + (i + 1) + ". " + CATEGORIES[i]);
        }

        while (true) {
            if (current == null) {
                System.out.print("Choose category [0 to cancel]: ");
            } else {
                System.out.print("Choose category [Enter to keep '" + current + "', 0 to cancel]: ");
            }
            String input = scanner.nextLine().trim();

            if (input.equals("0")) return null;
            if (input.isEmpty() && current != null) return current;

            try {
                int n = Integer.parseInt(input);
                if (n >= 1 && n <= CATEGORIES.length) {
                    return CATEGORIES[n - 1];
                }
            } catch (NumberFormatException ignored) {
                // falls through to the error message
            }
            System.out.println(" -> [ERROR] Choose a number from 1 to " + CATEGORIES.length + ".");
        }
    }

    private Double readPay(String prompt, Double keep){
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();

            if (input.equals("0")) return null;
            if (input.isEmpty() && keep != null) return keep;

            try {
                double value = Double.parseDouble(input.replace(",", ""));
                if (Double.isFinite(value) && value > 0) {
                    return Math.round(value * 100) / 100.0;
                }
            } catch (NumberFormatException ignored) {
                // falls through to the error message
            }
            System.out.println(" -> [ERROR] Enter an amount greater than 0, e.g. 500 or 1500.50.");
        }
    }

    private String readDeadline(String prompt, String keep){
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();

            if (input.equals("0")) return null;
            if (input.isEmpty() && keep != null) return keep;

            try {
                LocalDate date = LocalDate.parse(input);
                if (date.isBefore(LocalDate.now())) {
                    System.out.println(" -> [ERROR] Deadline cannot be in the past.");
                } else {
                    return date.toString();
                }
            } catch (DateTimeParseException e) {
                System.out.println(" -> [ERROR] Use the format YYYY-MM-DD (e.g. 2026-12-15).");
            }
        }
    }

    // ------------------------------------------------------------------
    // FORMATTING HELPERS
    // ------------------------------------------------------------------

    // shortens long text with "..." so it never breaks the table
    private String cut(String text, int max){
        if (text == null) return "";
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }

    private String money(double amount){
        return String.format("%,.2f", amount);
    }

    private String dateOnly(String timestamp){
        if (timestamp == null) return "";
        return timestamp.length() >= 10 ? timestamp.substring(0, 10) : timestamp;
    }

    private String orDash(String text){
        return (text == null || text.isBlank()) ? "-" : text;
    }
}