package com.scc.ui;

import com.scc.dao.ActivityLogDao;
import com.scc.model.User;

import java.util.Scanner;

/**
 * Student Freelancer menu. UI only for now: every option is a placeholder
 * that will be connected to the database later.
 */
public class StudentMenu {

    private final Scanner scanner;
    private final ActivityLogDao logDao = new ActivityLogDao();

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
            System.out.println("5. Logout");
            System.out.print("Enter Choice: ");

            switch (scanner.nextLine().trim()){
                case "1" -> profileMenu(student);
                case "2" -> browseGigsMenu(student);
                case "3" -> applicationsMenu(student);
                case "4" -> comingSoon("Work History & Earnings");
                case "5" -> {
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
                case "1" -> comingSoon("View My Profile");
                case "2" -> comingSoon("Create / Edit Profile");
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
                case "1" -> comingSoon("View All Open Gigs");
                case "2" -> comingSoon("Search by Category");
                case "3" -> comingSoon("Search by Pay Range");
                case "4" -> comingSoon("Search by Deadline");
                case "5" -> comingSoon("Apply to a Gig");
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
                case "1" -> comingSoon("View My Applications & Status");
                case "2" -> comingSoon("Submit Completed Work");
                case "3" -> comingSoon("Mark Payment as Received");
                case "0" -> back = true;
                default -> System.out.println(" -- [ERROR] Invalid Option.");
            }
        }
    }

    // ------------------------------------------------------------------
    // PLACEHOLDER
    // ------------------------------------------------------------------

    private void comingSoon(String feature){
        System.out.println(" -- [Coming Soon] \"" + feature + "\" is not available yet.");
    }
}
