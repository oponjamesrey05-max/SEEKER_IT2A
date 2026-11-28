package com.scc.ui;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.AppealDao;
import com.scc.dao.ApplicationDao;
import com.scc.dao.DisputeDao;
import com.scc.dao.GigDao;
import com.scc.dao.ReviewDao;
import com.scc.dao.StudentProfileDao;
import com.scc.dao.VerificationDao;
import com.scc.model.GigListing;
import com.scc.model.MyApplication;
import com.scc.model.PaymentDispute;
import com.scc.model.RatingAppeal;
import com.scc.model.Review;
import com.scc.model.StudentProfile;
import com.scc.model.User;
import com.scc.model.WorkEntry;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.Set;

/**
 * Student Freelancer menu. UI only for now: every option is a placeholder
 * that will be connected to the database later.
 */
public class StudentMenu {

    private static final String[] CATEGORIES = GigDao.CATEGORIES;

    private final Scanner scanner;
    private final ActivityLogDao logDao = new ActivityLogDao();
    private final StudentProfileDao profileDao = new StudentProfileDao();
    private final ReviewDao reviewDao = new ReviewDao();
    private final GigDao gigDao = new GigDao();
    private final ApplicationDao appDao = new ApplicationDao();
    private final VerificationDao verificationDao = new VerificationDao();
    private final DisputeDao disputeDao = new DisputeDao();
    private final AppealDao appealDao = new AppealDao();

    public StudentMenu(Scanner scanner){
        this.scanner = scanner;
    }

    public void display(User student){
        boolean loggedIn = true;
        while (loggedIn){
            System.out.println("\n=============================================");
            System.out.println("         STUDENT FREELANCER DASHBOARD        ");
            System.out.println("=============================================");
            System.out.println("1. My Profile");
            System.out.println("2. Browse Gigs");
            System.out.println("3. My Applications");
            System.out.println("4. Work History & Earnings");
            System.out.println("5. Disputes & Appeals");
            System.out.println("6. Logout");
            System.out.print("Enter Choice: ");

            switch (scanner.nextLine().trim()){
                case "1" -> profileMenu(student);
                case "2" -> browseGigsMenu(student);
                case "3" -> applicationsMenu(student);
                case "4" -> viewWorkHistoryAndEarnings(student);
                case "5" -> disputesAndAppealsMenu(student);
                case "6" -> {
                    loggedIn = false;
                    logDao.logAction(student.user_id(), "LOGOUT",
                            "Student [" + student.user_id() + "] logged out");
                    System.out.println(" -- Logged out. Goodbye, " + student.full_name() + "!");
                }
                default -> System.out.println(" -- [ERROR] Invalid Option.");
            }
        }
    }

    // ------------------------------------------------------------------
    // SUBMENUS
    // ------------------------------------------------------------------

    private void profileMenu(User student){
        boolean back = false;

        while (!back){
            System.out.println("\n--- MY PROFILE ---");
            System.out.println("1. View My Profile");
            System.out.println("2. Create / Edit Profile (course, skills, availability, bio)");
            System.out.println("0. Back");
            System.out.print("Enter choice: ");

            switch (scanner.nextLine().trim()){
                case "1" -> viewMyProfile(student);
                case "2" -> editProfile(student);
                case "0" -> back = true;
                default -> System.out.println(" -- [ERROR] Invalid Option.");
            }
        }
    }

    private void browseGigsMenu(User student){
        boolean back = false;

        while (!back){
            System.out.println("\n--- BROWSE GIGS ---");
            System.out.println("1. View All Open Gigs");
            System.out.println("2. Search by Category");
            System.out.println("3. Search by Pay Range");
            System.out.println("4. Search by Deadline");
            System.out.println("5. Apply to a Gig");
            System.out.println("0. Back");
            System.out.print("Enter choice: ");

            switch (scanner.nextLine().trim()){
                case "1" -> viewAllOpenGigs(student);
                case "2" -> searchByCategory(student);
                case "3" -> searchByPayRange(student);
                case "4" -> searchByDeadline(student);
                case "5" -> applyToGigScreen(student);
                case "0" -> back = true;
                default -> System.out.println(" -- [ERROR] Invalid Option.");
            }
        }
    }

    private void applicationsMenu(User student){
        boolean back = false;

        while (!back){
            System.out.println("\n--- MY APPLICATIONS ---");
            System.out.println("1. View My Applications & Status");
            System.out.println("2. Submit Completed Work");
            System.out.println("3. Mark Payment as Received");
            System.out.println("0. Back");
            System.out.print("Enter choice: ");

            switch (scanner.nextLine().trim()){
                case "1" -> viewMyApplications(student);
                case "2" -> submitCompletedWork(student);
                case "3" -> markPaymentReceived(student);
                case "0" -> back = true;
                default -> System.out.println(" -- [ERROR] Invalid Option.");
            }
        }
    }

    // ------------------------------------------------------------------
    // MY PROFILE
    // ------------------------------------------------------------------

    private void viewMyProfile(User student){
        StudentProfile profile = profileDao.getByUserId(student.user_id());

        System.out.println("\n================== MY PROFILE ==================");
        System.out.println("Name         : " + student.full_name());
        System.out.println("Email        : " + student.email());

        if (profile == null) {
            System.out.println("\n(You haven't created a profile yet.)");
            System.out.println("Choose 'Create / Edit Profile' so employers can see your skills.");
        } else {
            System.out.println("Course / Year: " + orDash(profile.course_year()));
            System.out.println("Skills       : " + orDash(profile.skills()));
            System.out.println("Availability : " + orDash(profile.availability()));
            System.out.println("Bio          : " + orDash(profile.bio()));
        }

        double avg = reviewDao.getAverageRating(student.user_id());
        if (avg < 0) {
            System.out.println("Rating       : No ratings yet");
        } else {
            int count = reviewDao.getReviewsForUser(student.user_id()).size();
            System.out.println(String.format("Rating       : %.1f / 5 (%d review%s)",
                    avg, count, count == 1 ? "" : "s"));
        }
        System.out.println("================================================");
    }

    private void editProfile(User student){
        StudentProfile current = profileDao.getByUserId(student.user_id());
        boolean isNew = (current == null);

        if (isNew) {
            System.out.println("\n--- CREATE PROFILE (enter 0 at any prompt to cancel) ---");
        } else {
            System.out.println("\n--- EDIT PROFILE (press Enter to keep the current value, 0 to cancel) ---");
        }

        String course = readField("Course & Year (e.g. BSIT - 3rd Year)",
                isNew ? null : current.course_year(), 40, true);
        if (course == null) { System.out.println(" -> Operation Cancelled."); return; }

        String skills = readField("Skills (separate with commas, e.g. Photoshop, Encoding, Tutoring)",
                isNew ? null : current.skills(), 200, true);
        if (skills == null) { System.out.println(" -> Operation Cancelled."); return; }

        String availability = readField("Availability (e.g. Weekends, after 5 PM)",
                isNew ? null : current.availability(), 100, true);
        if (availability == null) { System.out.println(" -> Operation Cancelled."); return; }

        String bio = readField("Short bio (optional, Enter to skip, - to clear)",
                isNew ? null : current.bio(), 300, false);
        if (bio == null) { System.out.println(" -> Operation Cancelled."); return; }

        if (profileDao.saveProfile(student.user_id(), course, skills, availability, bio)) {
            System.out.println(" -- Profile " + (isNew ? "created" : "updated") + " successfully.");
            logDao.logAction(student.user_id(), isNew ? "PROFILE_CREATED" : "PROFILE_UPDATED",
                    "Student [" + student.user_id() + "] " + (isNew ? "created" : "updated") + " their profile");
        } else {
            System.out.println(" -- [ERROR] Profile could not be saved.");
        }
    }

    /**
     * Reads one profile field.
     * Returns null if the student typed 0 (cancel), the typed text, the current
     * value if Enter was pressed on an existing profile, or "" for an empty optional field.
     */
    private String readField(String label, String current, int maxLength, boolean required){
        while (true) {
            String prompt = label;
            if (current != null && !current.isBlank()) {
                prompt += " [" + cut(current, 40) + "]";
            }
            System.out.print(prompt + ": ");
            String input = scanner.nextLine().trim();

            if (input.equals("0")) return null;

            if (input.isEmpty()) {
                if (current != null && !current.isBlank()) return current;
                if (required) {
                    System.out.println(" -> [ERROR] This field cannot be empty.");
                    continue;
                }
                return "";
            }

            if (input.equals("-") && !required) return "";

            if (input.length() > maxLength) {
                System.out.println(" -> [ERROR] Too long (" + input.length() + " characters). Maximum is " + maxLength + ".");
                continue;
            }

            return input;
        }
    }

    // shortens long text with "..." so prompts stay on one line
    private String cut(String text, int max){
        if (text == null) return "";
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }

    private String orDash(String text){
        return (text == null || text.isBlank()) ? "-" : text;
    }

    // ------------------------------------------------------------------
    // BROWSE GIGS
    // ------------------------------------------------------------------

    private void viewAllOpenGigs(User student){
        browse(student, gigDao.searchOpenGigs(null, null, null, null), " ALL OPEN GIGS ");
    }

    private void applyToGigScreen(User student){
        browse(student, gigDao.searchOpenGigs(null, null, null, null), " APPLY TO A GIG ");
    }

    private void searchByCategory(User student){
        System.out.println("\nCategories:");
        for (int i = 0; i < CATEGORIES.length; i++) {
            System.out.println("  " + (i + 1) + ". " + CATEGORIES[i]);
        }

        while (true) {
            System.out.print("Choose category [0 to cancel]: ");
            String input = scanner.nextLine().trim();

            if (input.equals("0")) {
                System.out.println(" -> Operation Cancelled.");
                return;
            }

            try {
                int n = Integer.parseInt(input);
                if (n >= 1 && n <= CATEGORIES.length) {
                    String category = CATEGORIES[n - 1];
                    browse(student, gigDao.searchOpenGigs(category, null, null, null),
                            " OPEN GIGS: " + category.toUpperCase() + " ");
                    return;
                }
            } catch (NumberFormatException ignored) {
                // falls through to the error message
            }
            System.out.println(" -> [ERROR] Choose a number from 1 to " + CATEGORIES.length + ".");
        }
    }

    private void searchByPayRange(User student){
        Double min = readOptionalPay("Minimum pay in PHP (press Enter for no minimum): ");
        Double max = readOptionalPay("Maximum pay in PHP (press Enter for no maximum): ");

        if (min != null && max != null && max < min) {
            System.out.println(" -> [ERROR] The maximum can't be lower than the minimum.");
            return;
        }

        String title;
        if (min == null && max == null) {
            title = " ALL OPEN GIGS ";
        } else if (max == null) {
            title = " OPEN GIGS PAYING PHP " + money(min) + " AND UP ";
        } else if (min == null) {
            title = " OPEN GIGS PAYING UP TO PHP " + money(max) + " ";
        } else {
            title = " OPEN GIGS PAYING PHP " + money(min) + " - " + money(max) + " ";
        }

        browse(student, gigDao.searchOpenGigs(null, min, max, null), title);
    }

    private void searchByDeadline(User student){
        while (true) {
            System.out.print("Show gigs due on or before (YYYY-MM-DD, 0 to cancel): ");
            String input = scanner.nextLine().trim();

            if (input.equals("0")) {
                System.out.println(" -> Operation Cancelled.");
                return;
            }

            try {
                LocalDate date = LocalDate.parse(input);
                if (date.isBefore(LocalDate.now())) {
                    System.out.println(" -> [ERROR] That date has already passed.");
                } else {
                    browse(student, gigDao.searchOpenGigs(null, null, null, date.toString()),
                            " OPEN GIGS DUE BY " + date + " ");
                    return;
                }
            } catch (DateTimeParseException e) {
                System.out.println(" -> [ERROR] Use the format YYYY-MM-DD (e.g. 2026-12-15).");
            }
        }
    }

    /** Shows a list of gigs, then lets the student open one and apply to it. */
    private void browse(User student, List<GigListing> gigs, String title){
        displayGigTable(gigs, title);

        if (gigs.isEmpty()) {
            return;
        }

        int id = readIntInput("Enter Gig ID to view details & apply (or 0 to go back): ");
        if (id == 0) {
            return;
        }

        GigListing selected = null;
        for (GigListing g : gigs) {
            if (g.gig_id() == id) {
                selected = g;
                break;
            }
        }

        if (selected == null) {
            System.out.println(" -> [ERROR] Gig ID not found in the list above.");
            return;
        }

        showGigDetails(selected);

        System.out.print("Type APPLY to apply for this gig (anything else to go back): ");
        if (scanner.nextLine().trim().equalsIgnoreCase("APPLY")) {
            applyToGig(student, selected);
        }
    }

    private void applyToGig(User student, GigListing gig){
        // the Liaison must confirm enrollment and academic standing before a student can apply
        if (!verificationDao.isVerified(student.user_id())) {
            System.out.println(" -> [ERROR] You can't apply yet. The Student Employment Liaison must verify your enrollment first.");
            return;
        }

        // employers look at the profile when choosing, so a profile comes first
        StudentProfile profile = profileDao.getByUserId(student.user_id());
        if (profile == null) {
            System.out.println(" -> [ERROR] Create your profile first (My Profile > Create / Edit Profile).");
            return;
        }

        String message;
        while (true) {
            System.out.print("Message to the employer (optional, Enter to skip, max 200 characters): ");
            message = scanner.nextLine().trim();
            if (message.length() <= 200) break;
            System.out.println(" -> [ERROR] Too long (" + message.length() + " characters). Maximum is 200.");
        }

        if (appDao.apply(gig.gig_id(), student.user_id(), message)) {
            System.out.println(" -- Application sent for '" + gig.title() + "'. Track it under My Applications.");
            logDao.logAction(student.user_id(), "APPLICATION_SUBMITTED",
                    "Student [" + student.user_id() + "] applied to gig ID " + gig.gig_id()
                            + " ('" + gig.title() + "')");
        }
    }

    private void showGigDetails(GigListing gig){
        System.out.println("\n================== GIG DETAILS ==================");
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
        System.out.println("=================================================");
    }

    private void displayGigTable(List<GigListing> gigs, String title){
        System.out.println("\n=====================" + title + "========================");
        if (gigs.isEmpty()) {
            System.out.println("-- No gigs found.");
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

    /** Returns the amount typed, or null if Enter was pressed (meaning "no limit"). */
    private Double readOptionalPay(String prompt){
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();

            if (input.isEmpty()) return null;

            try {
                double value = Double.parseDouble(input.replace(",", ""));
                if (Double.isFinite(value) && value >= 0) {
                    return value;
                }
            } catch (NumberFormatException ignored) {
                // falls through to the error message
            }
            System.out.println(" -> [ERROR] Enter an amount like 500 or 1500.50, or press Enter to skip.");
        }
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
    // MY APPLICATIONS
    // ------------------------------------------------------------------

    private void viewMyApplications(User student){
        List<MyApplication> apps = appDao.getByStudent(student.user_id(), null);
        displayApplicationTable(apps, " MY APPLICATIONS ");

        if (apps.isEmpty()) {
            return;
        }

        MyApplication app = pickApplication(apps, "Enter Application ID for details (or 0 to go back): ");
        if (app == null) {
            return;
        }

        System.out.println("\n================ APPLICATION DETAILS ================");
        System.out.println("Application ID: " + app.application_id());
        System.out.println("Gig           : " + app.gig_title());
        System.out.println("Employer      : " + app.employer_name());
        System.out.println("Pay           : PHP " + money(app.pay_amount()));
        System.out.println("Deadline      : " + app.deadline());
        System.out.println("Applied on    : " + dateOnly(app.date_applied()));
        System.out.println("Your message  : " + orDash(app.message()));
        System.out.println("Status        : " + app.status());
        System.out.println("Next step     : " + nextStep(app.status()));
        System.out.println("=====================================================");
    }

    private void submitCompletedWork(User student){
        List<MyApplication> accepted = appDao.getByStudent(student.user_id(), ApplicationDao.ACCEPTED);
        displayApplicationTable(accepted, " GIGS YOU CAN SUBMIT WORK FOR ");

        if (accepted.isEmpty()) {
            System.out.println("(Gigs show up here once an employer accepts your application.)");
            return;
        }

        MyApplication app = pickApplication(accepted, "Enter Application ID to submit work for (or 0 to cancel): ");
        if (app == null) {
            return;
        }

        if (!confirm("Submit your completed work for '" + cut(app.gig_title(), 30) + "'?")) {
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        if (appDao.submitWork(app.application_id(), student.user_id())) {
            System.out.println(" -- Work submitted. " + app.employer_name() + " will review it.");
            logStatusChange(student, app, ApplicationDao.ACCEPTED, ApplicationDao.WORK_SUBMITTED);
        }
    }

    private void markPaymentReceived(User student){
        List<MyApplication> approved = appDao.getByStudent(student.user_id(), ApplicationDao.EMPLOYER_APPROVED);
        displayApplicationTable(approved, " APPROVED WORK - AWAITING YOUR PAYMENT ");

        if (approved.isEmpty()) {
            System.out.println("(Gigs show up here once an employer approves your submitted work.)");
            return;
        }

        MyApplication app = pickApplication(approved, "Enter Application ID to mark as paid (or 0 to cancel): ");
        if (app == null) {
            return;
        }

        System.out.println("Payments happen outside this system. Only confirm if you have really");
        System.out.println("received PHP " + money(app.pay_amount()) + " from " + app.employer_name() + ".");

        if (!confirm("Mark payment as received?")) {
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        if (appDao.markPaymentReceived(app.application_id(), student.user_id())) {
            System.out.println(" -- Payment marked as received. The employer can now close the gig.");
            logStatusChange(student, app, ApplicationDao.EMPLOYER_APPROVED, ApplicationDao.PAYMENT_RECEIVED);
        }
    }

    private void logStatusChange(User student, MyApplication app, String from, String to){
        logDao.logAction(student.user_id(), "APPLICATION_STATUS",
                "Student [" + student.user_id() + "] changed application " + app.application_id()
                        + " (gig '" + app.gig_title() + "') from " + from + " to " + to);
    }

    private String nextStep(String status){
        if (status == null) return "-";

        return switch (status){
            case ApplicationDao.PENDING -> "Waiting for the employer to accept or reject your application.";
            case ApplicationDao.ACCEPTED -> "Do the work, then choose 'Submit Completed Work'.";
            case ApplicationDao.REJECTED -> "The employer went with someone else. Keep browsing gigs!";
            case ApplicationDao.WORK_SUBMITTED -> "Waiting for the employer to approve your work.";
            case ApplicationDao.EMPLOYER_APPROVED -> "After you get paid, choose 'Mark Payment as Received'.";
            case ApplicationDao.PAYMENT_RECEIVED -> "Waiting for the employer to close the gig.";
            case ApplicationDao.COMPLETED -> "All done! This job now counts in your work history.";
            default -> "-";
        };
    }

    private void displayApplicationTable(List<MyApplication> apps, String title){
        System.out.println("\n=====================" + title + "========================");
        if (apps.isEmpty()) {
            System.out.println("-- No Records Found");
            return;
        }

        // column widths: ID, GIG, EMPLOYER, PAY, APPLIED, STATUS
        String border = "+" + "-".repeat(6) + "+" + "-".repeat(24) + "+" + "-".repeat(20)
                + "+" + "-".repeat(14) + "+" + "-".repeat(12) + "+" + "-".repeat(25) + "+";
        String format = "| %-4s | %-22s | %-18s | %12s | %-10s | %-23s |%n";

        System.out.println(border);
        System.out.printf(format, "ID", "GIG", "EMPLOYER", "PAY (PHP)", "APPLIED", "STATUS");
        System.out.println(border);

        for (MyApplication a : apps) {
            System.out.printf(format,
                    a.application_id(),
                    cut(a.gig_title(), 22),
                    cut(a.employer_name(), 18),
                    cut(money(a.pay_amount()), 12),
                    dateOnly(a.date_applied()),
                    cut(a.status(), 23));
        }

        System.out.println(border);
        System.out.println("Total: " + apps.size());
    }

    private MyApplication pickApplication(List<MyApplication> apps, String prompt){
        int id = readIntInput(prompt);
        if (id == 0) {
            System.out.println(" -> Operation Cancelled.");
            return null;
        }

        for (MyApplication a : apps) {
            if (a.application_id() == id) {
                return a;
            }
        }

        System.out.println(" -> [ERROR] Application ID not found in the list above.");
        return null;
    }

    private boolean confirm(String question){
        System.out.print(question + " Type YES to confirm: ");
        return scanner.nextLine().trim().equals("YES");
    }

    private String dateOnly(String timestamp){
        if (timestamp == null) return "";
        return timestamp.length() >= 10 ? timestamp.substring(0, 10) : timestamp;
    }

    // ------------------------------------------------------------------
    // WORK HISTORY & EARNINGS
    // ------------------------------------------------------------------

    private void viewWorkHistoryAndEarnings(User student){
        List<WorkEntry> history = appDao.getWorkHistory(student.user_id());
        List<MyApplication> allApplications = appDao.getByStudent(student.user_id(), null);
        List<Review> reviews = reviewDao.getReviewsForUser(student.user_id());
        double avgRating = reviewDao.getAverageRating(student.user_id());

        // earned = completed & closed jobs only, so the figure is the verified one
        double totalEarned = 0;
        for (WorkEntry w : history) {
            totalEarned += w.pay_amount();
        }

        // in progress = accepted, but not completed & closed yet
        int inProgressCount = 0;
        double inProgressPay = 0;
        for (MyApplication a : allApplications) {
            String status = a.status();
            if (ApplicationDao.ACCEPTED.equals(status)
                    || ApplicationDao.WORK_SUBMITTED.equals(status)
                    || ApplicationDao.EMPLOYER_APPROVED.equals(status)
                    || ApplicationDao.PAYMENT_RECEIVED.equals(status)) {
                inProgressCount++;
                inProgressPay += a.pay_amount();
            }
        }

        System.out.println("\n============== EARNINGS SUMMARY ==============");
        System.out.println("Total earned (completed jobs): PHP " + money(totalEarned));
        System.out.println("Jobs completed               : " + history.size());
        System.out.println("In progress                  : " + inProgressCount
                + (inProgressCount > 0 ? " (PHP " + money(inProgressPay) + " expected)" : ""));
        if (avgRating < 0) {
            System.out.println("Average rating               : No ratings yet");
        } else {
            System.out.println(String.format("Average rating               : %.1f / 5 (%d review%s)",
                    avgRating, reviews.size(), reviews.size() == 1 ? "" : "s"));
        }
        System.out.println("==============================================");

        displayWorkHistoryTable(history);

        System.out.println("\nLatest reviews from employers:");
        if (reviews.isEmpty()) {
            System.out.println("  (none yet)");
        } else {
            int shown = Math.min(reviews.size(), 5);
            for (int i = 0; i < shown; i++) {
                Review r = reviews.get(i);
                String comment = (r.comment() == null || r.comment().isBlank()) ? "" : " - \"" + r.comment() + "\"";
                System.out.println("  - " + r.rating() + "/5 from " + r.reviewer_name()
                        + " for '" + r.gig_title() + "'" + comment);
            }
        }
    }

    private void displayWorkHistoryTable(List<WorkEntry> history){
        System.out.println("\n=====================" + " WORK HISTORY " + "========================");
        if (history.isEmpty()) {
            System.out.println("-- No completed jobs yet.");
            return;
        }

        // column widths: NO, GIG, EMPLOYER, PAY, COMPLETED
        String border = "+" + "-".repeat(6) + "+" + "-".repeat(26) + "+" + "-".repeat(22)
                + "+" + "-".repeat(14) + "+" + "-".repeat(12) + "+";
        String format = "| %-4s | %-24s | %-20s | %12s | %-10s |%n";

        System.out.println(border);
        System.out.printf(format, "NO", "GIG", "EMPLOYER", "PAY (PHP)", "COMPLETED");
        System.out.println(border);

        int number = 1;
        for (WorkEntry w : history) {
            System.out.printf(format,
                    number++,
                    cut(w.gig_title(), 24),
                    cut(w.employer_name(), 20),
                    cut(money(w.pay_amount()), 12),
                    dateOnly(w.date_completed()));
        }

        System.out.println(border);
        System.out.println("Total: " + history.size());
    }

    // ------------------------------------------------------------------
    // DISPUTES & APPEALS
    // ------------------------------------------------------------------

    private void disputesAndAppealsMenu(User student){
        boolean back = false;

        while (!back){
            System.out.println("\n--- DISPUTES & APPEALS ---");
            System.out.println("1. Report a Payment Dispute");
            System.out.println("2. Appeal a Rating");
            System.out.println("3. View My Disputes & Appeals");
            System.out.println("0. Back");
            System.out.print("Enter choice: ");

            switch (scanner.nextLine().trim()){
                case "1" -> reportPaymentDispute(student);
                case "2" -> appealRating(student);
                case "3" -> viewMyDisputesAndAppeals(student);
                case "0" -> back = true;
                default -> System.out.println(" -- [ERROR] Invalid Option.");
            }
        }
    }

    private void reportPaymentDispute(User student){
        List<MyApplication> eligible = new ArrayList<>();
        for (MyApplication a : appDao.getByStudent(student.user_id(), null)) {
            if (DisputeDao.canDispute(a.status())) {
                eligible.add(a);
            }
        }

        displayApplicationTable(eligible, " JOBS YOU CAN REPORT A PAYMENT PROBLEM FOR ");

        if (eligible.isEmpty()) {
            System.out.println("(You can report a payment dispute once an employer has approved your work.)");
            return;
        }

        MyApplication app = pickApplication(eligible, "Enter Application ID to report (or 0 to cancel): ");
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

        if (disputeDao.fileDispute(app.application_id(), student.user_id(), reason)) {
            System.out.println(" -- Dispute sent. The Liaison will review it.");
            logDao.logAction(student.user_id(), "DISPUTE_FILED",
                    "Student [" + student.user_id() + "] filed a payment dispute on application "
                            + app.application_id() + " (gig '" + app.gig_title() + "')");
        }
    }

    private void appealRating(User student){
        Set<Integer> appealed = appealDao.getAppealedReviewIds(student.user_id());
        List<Review> eligible = new ArrayList<>();
        for (Review r : reviewDao.getReviewsForUser(student.user_id())) {
            if (!appealed.contains(r.review_id())) {
                eligible.add(r);
            }
        }

        displayRatingTable(eligible, " RATINGS YOU CAN APPEAL ");

        if (eligible.isEmpty()) {
            System.out.println("(Ratings from employers show up here. Each rating can be appealed once.)");
            return;
        }

        int id = readIntInput("Enter Review ID to appeal (or 0 to cancel): ");
        if (id == 0) {
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        Review review = null;
        for (Review r : eligible) {
            if (r.review_id() == id) {
                review = r;
                break;
            }
        }

        if (review == null) {
            System.out.println(" -> [ERROR] Review ID not found in the list above.");
            return;
        }

        String reason = readReason("Why is this rating unfair? (0 to cancel): ");
        if (reason == null) {
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        if (!confirm("Send this appeal to the Student Employment Liaison?")) {
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        if (appealDao.fileAppeal(review.review_id(), student.user_id(), reason)) {
            System.out.println(" -- Appeal sent. The Liaison will review it.");
            logDao.logAction(student.user_id(), "APPEAL_FILED",
                    "Student [" + student.user_id() + "] appealed review " + review.review_id()
                            + " (" + review.rating() + "/5 for gig '" + review.gig_title() + "')");
        }
    }

    private void viewMyDisputesAndAppeals(User student){
        List<PaymentDispute> disputes = disputeDao.getByUser(student.user_id());
        List<RatingAppeal> appeals = appealDao.getByStudent(student.user_id());

        DisputeTables.printDisputes(disputes, " MY PAYMENT DISPUTES ");
        DisputeTables.printAppeals(appeals, " MY RATING APPEALS ");
        DisputeTables.printDecisions(disputes, appeals);
    }

    private void displayRatingTable(List<Review> reviews, String title){
        System.out.println("\n=====================" + title + "========================");
        if (reviews.isEmpty()) {
            System.out.println("-- No Records Found");
            return;
        }

        // column widths: ID, GIG, FROM, RATING, COMMENT
        String border = "+" + "-".repeat(6) + "+" + "-".repeat(24) + "+" + "-".repeat(20)
                + "+" + "-".repeat(8) + "+" + "-".repeat(32) + "+";
        String format = "| %-4s | %-22s | %-18s | %-6s | %-30s |%n";

        System.out.println(border);
        System.out.printf(format, "ID", "GIG", "FROM", "RATING", "COMMENT");
        System.out.println(border);

        for (Review r : reviews) {
            System.out.printf(format,
                    r.review_id(),
                    cut(r.gig_title(), 22),
                    cut(r.reviewer_name(), 18),
                    r.rating() + "/5",
                    cut(r.comment(), 30));
        }

        System.out.println(border);
        System.out.println("Total: " + reviews.size());
    }

    /** Returns the reason typed (up to 300 characters), or null if the student typed 0 to cancel. */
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
    // PLACEHOLDER
    // ------------------------------------------------------------------

    private void comingSoon(String feature){
        System.out.println(" -- [Coming Soon] \"" + feature + "\" is not available yet.");
    }
}