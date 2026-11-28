package com.scc.ui;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.VerificationDao;
import com.scc.model.User;
import com.scc.model.VerificationEntry;

import java.util.List;
import java.util.Scanner;

/**
 * Student Employment Liaison menu. UI only for now: every option is a
 * placeholder that will be connected to the database later.
 */
public class LiaisonMenu {

    private final Scanner scanner;
    private final ActivityLogDao logDao = new ActivityLogDao();
    private final VerificationDao verDao = new VerificationDao();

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
                case "1" -> comingSoon("View Gigs Pending Review");
                case "2" -> comingSoon("Approve Gig");
                case "3" -> comingSoon("Reject Gig");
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
                case "1" -> comingSoon("View Payment Disputes");
                case "2" -> comingSoon("Resolve Payment Dispute");
                case "3" -> comingSoon("View Rating Appeals");
                case "4" -> comingSoon("Resolve Rating Appeal");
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
                case "1" -> comingSoon("Student Placement Report");
                case "2" -> comingSoon("Student Earnings Report");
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
    // PLACEHOLDER
    // ------------------------------------------------------------------

    private void comingSoon(String feature){
        System.out.println(" -- [Coming Soon] \"" + feature + "\" is not available yet.");
    }
}