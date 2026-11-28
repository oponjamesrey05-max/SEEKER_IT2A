package com.scc.ui;

import com.scc.dao.UserDao;
import com.scc.model.User;
import java.util.Scanner;

public class Authentication {

    private final UserDao userDao;
    private final Scanner scanner;

    public Authentication(UserDao userDao, Scanner scanner){
        this.userDao = userDao;
        this.scanner = scanner;
    }

    public void start(){
        boolean running = true;

        System.out.println("========================================");
        System.out.println("                SEEKER                  ");
        System.out.println("========================================");

        while (running) {

            System.out.println("MAIN MENU");
            System.out.println("1. Log In");
            System.out.println("2. Registration");
            System.out.println("3. Exit");
            System.out.print("Enter your choice: ");

            String choice = scanner.nextLine().trim();

            switch (choice) {

                case "1":
                    handleLogin(scanner, userDao);
                    break;

                case "2":
                    handleRegistration();
                    break;

                case "3":
                    running = false;
                    System.out.println("\nThank you for using Student Job Matching System!");
                    break;

                default:
                    System.out.println("Invalid choice. Please try again.");
            }
        }
    }

    private void handleRegistration(){
        System.out.println("\n--- REGISTRATION ---");

        System.out.print("Enter full name: ");
        String fullName = scanner.nextLine().trim();
        if (fullName.isEmpty()) {
            System.out.println(" -- [ERROR] Full name cannot be empty.");
            return;
        }

        System.out.print("Enter email: ");
        String email = scanner.nextLine().trim();
        if (!email.matches("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$")) {
            System.out.println(" -- [ERROR] Invalid email format.");
            return;
        }

        System.out.print("Enter password (min 6 characters): ");
        String password = scanner.nextLine();
        if (password.length() < 6) {
            System.out.println(" -- [ERROR] Password must be at least 6 characters.");
            return;
        }

        System.out.println("\nSelect your role:");
        System.out.println("1. Student Freelancer");
        System.out.println("2. Employer");
        System.out.println("3. Student Employment Liaison");
        System.out.print("Enter your choice: ");

        String roleChoice = scanner.nextLine().trim();
        String role;

        switch (roleChoice) {
            case "1":
                role = "Student Freelancer";
                break;
            case "2":
                role = "Employer";
                break;
            case "3":
                role = "Student Employment Liaison";
                break;
            default:
                System.out.println("Invalid role selection.");
                return;
        }

        userDao.registerUser(fullName, email, password, role);
    }

    private void handleLogin(Scanner scanner, UserDao userDao){
        System.out.print("Enter email: ");
        String email = scanner.nextLine().trim();
        System.out.print("Enter Password: ");
        String password = scanner.nextLine();

        User user = userDao.login(email, password);

        if(user != null){
            System.out.println("\n -- WELCOME, " + user.full_name() + " | ROLE: " + user.role());
            switch (user.role().toUpperCase()){
                case "ADMINISTRATOR" -> new AdminMenu(userDao, scanner).display(user);
                case "EMPLOYER" -> new EmployerMenu(scanner).display(user);
                case "STUDENT FREELANCER" -> new StudentMenu(scanner).display(user);
                case "STUDENT EMPLOYMENT LIAISON" -> new LiaisonMenu(scanner).display(user);
                default -> System.out.println(" -- Account role not found! -- ");
            }
        }
    }
}