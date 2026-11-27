package com.scc.ui;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.UserDao;
import com.scc.model.ActivityLog;
import com.scc.model.User;

import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class AdminMenu {
    private final UserDao userDao;
    private final Scanner scanner;
    private final ActivityLogDao logDao = new ActivityLogDao();

    public AdminMenu(UserDao userDao, Scanner scanner){
        this.userDao = userDao;
        this.scanner = scanner;
    }

    public void display(User admin){
        boolean loggedIn = true;
        while (loggedIn){
            System.out.println("\n=============================================");
            System.out.println("               ADMIN DASHBOARD               ");
            System.out.println("=============================================");
            System.out.println("1. Manage Users");
            System.out.println("2. Pending User Approvals");
            System.out.println("3. System Audit Logs");
            System.out.println("4. Logout");
            System.out.print("Enter Choice: ");

            String choice = scanner.nextLine().trim();

            switch (choice){
                case "1" -> manageUsersMenu(admin);
                case "2" -> approvalsMenu(admin);
                case "3" -> auditLogMenu(admin);

                case "4" -> {
                    loggedIn = false;
                    logDao.logAction(admin.user_id(), "LOGOUT",
                            "Admin [" + admin.user_id() + "] logged out");
                    System.out.println(" -- Logged out. Goodbye, " + admin.full_name() + "!");
                }
                default -> System.out.println(" -- [ERROR] Invalid Option.");
            }

        }
    }

    // ------------------------------------------------------------------
    // SUBMENUS
    // ------------------------------------------------------------------

    private void manageUsersMenu(User admin){
        boolean back = false;

        while (!back){
            System.out.println("\n--- MANAGE USERS ---");
            System.out.println("1. Add User");
            System.out.println("2. View All Users");
            System.out.println("3. Update User Role/Status");
            System.out.println("4. Delete User");
            System.out.println("0. Back");
            System.out.print("Enter choice: ");

            switch (scanner.nextLine().trim()){
                case "1" -> addUser(admin);
                case "2" -> viewAllUser();
                case "3" -> updateUser(admin);
                case "4" -> deleteUser(admin);
                case "0" -> back = true;
                default -> System.out.println(" -- [ERROR] Invalid Option.");
            }
        }
    }

    private void approvalsMenu(User admin){
        boolean back = false;

        while (!back){
            System.out.println("\n--- PENDING USER APPROVALS ---");
            System.out.println("1. View Pending Approvals");
            System.out.println("2. Approve User Registration");
            System.out.println("0. Back");
            System.out.print("Enter choice: ");

            switch (scanner.nextLine().trim()){
                case "1" -> viewPendingUsers();
                case "2" -> approveUser(admin);
                case "0" -> back = true;
                default -> System.out.println(" -- [ERROR] Invalid Option.");
            }
        }
    }

    private void displayUserTable(List<User> users, String title){
        System.out.println("\n=====================" + title + "========================");
        if (users.isEmpty()){
            System.out.println("-- No Records Found");
            return;
        }

        // column widths: ID, NAME, EMAIL, ROLE, STATUS, DATE
        String border = "+" + "-".repeat(6) + "+" + "-".repeat(22) + "+" + "-".repeat(28)
                + "+" + "-".repeat(28) + "+" + "-".repeat(14) + "+" + "-".repeat(21) + "+";
        String format = "| %-4s | %-20s | %-26s | %-26s | %-12s | %-19s |%n";

        System.out.println(border);
        System.out.printf(format, "ID", "FULL NAME", "EMAIL", "ROLE", "STATUS", "DATE CREATED");
        System.out.println(border);

        for (User u : users){
            System.out.printf(format,
                    u.user_id(),
                    cut(u.full_name(), 20),
                    cut(u.email(), 26),
                    cut(u.role(), 26),
                    cut(u.status(), 12),
                    cut(u.date_created(), 19));
        }

        System.out.println(border);
        System.out.println("Total: " + users.size());
    }

    // shortens long text with "..." so it never breaks the table
    private String cut(String text, int max){
        if (text == null) return "";
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }

    private void viewAllUser(){
        displayUserTable(userDao.getAllUser(), " ALL REGISTERED USERS ");
    }

    private void viewPendingUsers(){
        displayUserTable(userDao.getPendingUser(), "PENDING APPROVALS");

    }

    private void approveUser(User admin){
        List<User> pendingUsers = userDao.getPendingUser();
        displayUserTable(pendingUsers, " PENDING APPROVALS ");

        if(pendingUsers.isEmpty()){
            return;
        }

        System.out.print("Enter User ID to approve (or 0 to cancel): ");

        int userId;
        try {
            userId = Integer.parseInt(scanner.nextLine().trim());
        } catch (NumberFormatException e) {
            System.out.println(" -- [ERROR] Please enter a valid number.");
            return;
        }

        if(userId == 0){
            System.out.println(" -- Operation cancelled.");
            return;
        }

        boolean exists = pendingUsers.stream().anyMatch(user -> user.user_id() == userId);
        if(!exists){
            System.out.println(" -- [ERROR] User ID not found in the pending list.");
            return;
        }

        // UserDao.approveUser already prints its own success/failure message
        if(userDao.approveUser(userId)){
            logDao.logAction(admin.user_id(), "USER_APPROVED",
                    "Admin [" + admin.user_id() + "] approved account for User ID " + userId);
        }
    }

    // ------------------------------------------------------------------
    // ADD / UPDATE / DEACTIVATE USER
    // ------------------------------------------------------------------

    private void addUser(User admin){
        System.out.println("\n--- ADD NEW USER (enter 0 at any prompt to cancel) ---");

        String fullName = readNonEmpty("Enter full name: ");
        if(fullName == null){ System.out.println(" -> Operation Cancelled."); return; }

        String email = readNewEmail();
        if(email == null){ System.out.println(" -> Operation Cancelled."); return; }

        String password = readPassword();
        if(password == null){ System.out.println(" -> Operation Cancelled."); return; }

        String role = readValidRole();
        if(role == null){ System.out.println(" -> Operation Cancelled."); return; }

        int newId = userDao.createUser(fullName, email, password, role, "ACTIVE");

        if(newId == -1){
            System.out.println(" -- [ERROR] User could not be created.");
            return;
        }

        System.out.println(" -- User created and activated (ID " + newId + ").");
        logDao.logAction(admin.user_id(), "USER_CREATED",
                "Admin [" + admin.user_id() + "] created " + role + " account for User ID " + newId);
    }

    private void updateUser(User currentAdmin){
        List<User> users = userDao.getAllUser();
        displayUserTable(users, "SELECT USER TO UPDATE");

        if(users.isEmpty()){
            return;
        }

        int user_id = readIntInput("Enter selected ID to update (or 0 to cancel): ");
        if(user_id == 0){
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        if(user_id == currentAdmin.user_id()){
            System.out.println(" -> [WARNING] Modifying current active Admin is restricted");
            return;
        }

        String newRole = readValidRole();
        if(newRole == null){
            System.out.println(" -> Operation Cancelled!");
            return;
        }

        String newStatus = readValidStatus();

        if(newStatus == null){
            System.out.println(" -> Operation Cancelled!");
            return;
        }

        if(userDao.updateUserAndStatus(user_id, newRole, newStatus)){
            logDao.logAction(currentAdmin.user_id(), "USER_UPDATED",
                    "Admin [" + currentAdmin.user_id() + "] changed role of User " + user_id
                            + " to " + newRole + " and status to " + newStatus);
        }

    }

    // Lets the admin choose between deactivating (account stays, status
    // becomes DEACTIVATED) and permanently deleting the row from the database.
    private void deleteUser(User admin){
        List<User> users = userDao.getAllUser();
        displayUserTable(users, "SELECT USER TO DELETE / DEACTIVATE");

        if(users.isEmpty()){
            return;
        }

        int userId = readIntInput("Enter ID of account (or 0 to cancel): ");
        if(userId == 0){
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        if(userId == admin.user_id()){
            System.out.println(" -> [WARNING] You cannot delete or deactivate your own account.");
            return;
        }

        User target = users.stream()
                .filter(u -> u.user_id() == userId)
                .findFirst()
                .orElse(null);

        if(target == null){
            System.out.println(" -> [ERROR] User ID not found.");
            return;
        }

        System.out.println("\nSelected: " + target.full_name() + " (ID " + userId + ", " + target.status() + ")");
        System.out.println("1. Deactivate (account stays, status becomes DEACTIVATED)");
        System.out.println("2. Permanently Delete (removed from the database)");
        System.out.println("0. Cancel");
        System.out.print("Enter choice: ");

        switch (scanner.nextLine().trim()){
            case "1" -> deactivateUser(admin, target);
            case "2" -> permanentlyDeleteUser(admin, target);
            default -> System.out.println(" -> Operation Cancelled.");
        }
    }

    private void deactivateUser(User admin, User target){
        if("DEACTIVATED".equalsIgnoreCase(target.status())){
            System.out.println(" -> This account is already deactivated.");
            return;
        }

        System.out.print("Deactivate " + target.full_name() + " (ID " + target.user_id()
                + ")? Type YES to confirm: ");
        if(!scanner.nextLine().trim().equals("YES")){
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        // UserDao.updateUserAndStatus already prints its own success/failure message
        if(userDao.updateUserAndStatus(target.user_id(), target.role(), "DEACTIVATED")){
            logDao.logAction(admin.user_id(), "USER_DEACTIVATED",
                    "Admin [" + admin.user_id() + "] deactivated User ID " + target.user_id()
                            + " (" + target.full_name() + ")");
        }
    }

    private void permanentlyDeleteUser(User admin, User target){
        System.out.println(" -> [WARNING] This permanently removes " + target.full_name()
                + " and all of their log entries. It cannot be undone.");
        System.out.print("Type DELETE to confirm: ");
        if(!scanner.nextLine().trim().equals("DELETE")){
            System.out.println(" -> Operation Cancelled. Nothing was deleted.");
            return;
        }

        // UserDao.deleteUserPermanently already prints its own success/failure message
        if(userDao.deleteUserPermanently(target.user_id())){
            // logged under the admin's ID, so the deletion itself stays in the audit trail
            logDao.logAction(admin.user_id(), "USER_DELETED",
                    "Admin [" + admin.user_id() + "] permanently deleted User ID " + target.user_id()
                            + " (" + target.full_name() + ", " + target.role() + ")");
        }
    }

    // ------------------------------------------------------------------
    // INPUT HELPERS
    // ------------------------------------------------------------------

    private String readValidRole(){
        while(true){
            System.out.print("Enter Role (ADMINISTRATOR/EMPLOYER/STUDENT FREELANCER/STUDENT EMPLOYMENT LIAISON) [0 to cancel]: ");
            String role = scanner.nextLine().trim().toUpperCase();
            if (role.equals("0") || role.equals("CANCEL")){
                return null;

            }

            if(role.equals("ADMINISTRATOR") || role.equals("EMPLOYER") || role.equals("STUDENT FREELANCER") || role.equals("STUDENT EMPLOYMENT LIAISON")){
                return role;
            }
            System.out.println(" -> [ERROR] Invalid Role!");
        }

    }

    private String readValidStatus (){
        while (true){
            System.out.print("Enter Status (ACTIVE/INACTIVE/DEACTIVATED/PENDING) [0 to cancel]: ");
            String status = scanner.nextLine().trim().toUpperCase();
            if (status.equals("0") || status.equals("CANCEL")){
                return null;
            }

            if (status.equals("ACTIVE") || status.equals("INACTIVE") || status.equals("DEACTIVATED") || status.equals("PENDING")){
                return status;
            }
            System.out.println(" -> [ERROR] Invalid status. Must be ACTIVE, INACTIVE, DEACTIVATED or PENDING.");
        }
    }

    private int readIntInput(String prompt){
        while (true){
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            try{
                return Integer.parseInt(input);
            }catch (NumberFormatException e){
                System.out.println(" -> [ERROR] Please enter a valid numeric ID.");
            }

        }


    }

    private String readNonEmpty(String prompt){
        while(true){
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            if(input.equals("0")) return null;
            if(!input.isEmpty()) return input;
            System.out.println(" -> [ERROR] This field cannot be empty.");
        }
    }

    private String readNewEmail(){
        while(true){
            System.out.print("Enter email: ");
            String email = scanner.nextLine().trim();
            if(email.equals("0")) return null;

            if(!email.matches("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$")){
                System.out.println(" -> [ERROR] Invalid email format.");
                continue;
            }

            boolean taken = userDao.getAllUser().stream()
                    .anyMatch(u -> u.email() != null && u.email().equalsIgnoreCase(email));
            if(taken){
                System.out.println(" -> [ERROR] That email is already registered.");
                continue;
            }
            return email;
        }
    }

    private String readPassword(){
        while(true){
            System.out.print("Enter password (min 6 characters): ");
            String pw = scanner.nextLine();
            if(pw.trim().equals("0")) return null;
            if(pw.length() >= 6) return pw;
            System.out.println(" -> [ERROR] Password must be at least 6 characters.");
        }
    }

    // ------------------------------------------------------------------
    // SYSTEM AUDIT LOGS
    // ------------------------------------------------------------------

    private void auditLogMenu(User admin){
        boolean back = false;

        while (!back){
            System.out.println("\n--- SYSTEM AUDIT LOGS ---");
            System.out.println("1. View All System Logs");
            System.out.println("2. Filter Logs by User ID");
            System.out.println("3. Clear All Logs");
            System.out.println("0. Back");
            System.out.print("Enter choice: ");

            switch (scanner.nextLine().trim()){
                case "1" -> displayLogTable(logDao.getAllLogs(), " ALL SYSTEM LOGS ");
                case "2" -> filterLogsByUser();
                case "3" -> clearLogs(admin);
                case "0" -> back = true;
                default -> System.out.println(" -> [ERROR] Invalid Option.");
            }
        }
    }

    private void filterLogsByUser(){
        int userId = readIntInput("Enter User ID to filter (or 0 to cancel): ");

        if(userId == 0){
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        displayLogTable(logDao.getLogsByUserId(userId), " LOGS FOR USER ID " + userId + " ");
    }

    private void clearLogs(User admin){
        System.out.print("This will permanently delete ALL logs. Type YES to confirm: ");

        if(!scanner.nextLine().trim().equals("YES")){
            System.out.println(" -> Operation Cancelled. No logs were deleted.");
            return;
        }

        int deleted = logDao.clearLogs();

        if(deleted >= 0){
            System.out.println(" -> " + deleted + " log entries cleared.");
            // the clearing itself is recorded, so the audit trail is never silently empty
            logDao.logAction(admin.user_id(), "LOGS_CLEARED",
                    "Admin [" + admin.user_id() + "] cleared " + deleted + " log entries");
        }
    }

    private void displayLogTable(List<ActivityLog> logs, String title){
        System.out.println("\n=====================" + title + "========================");
        if (logs.isEmpty()){
            System.out.println("-- No Records Found");
            return;
        }

        // column widths: ID, USER ID, ACTION TYPE, DESCRIPTION, TIMESTAMP
        String border = "+" + "-".repeat(7) + "+" + "-".repeat(10) + "+" + "-".repeat(20)
                + "+" + "-".repeat(37) + "+" + "-".repeat(22) + "+";
        String format = "| %-5s | %-8s | %-18s | %-35s | %-20s |%n";

        System.out.println(border);
        System.out.printf(format, "ID", "USER ID", "ACTION TYPE", "DESCRIPTION", "TIMESTAMP");
        System.out.println(border);

        for (ActivityLog log : logs){
            // long descriptions continue on extra lines instead of being cut off
            List<String> lines = wrap(log.description(), 35);

            for (int i = 0; i < lines.size(); i++){
                if (i == 0){
                    System.out.printf(format,
                            log.log_id(),
                            log.user_id(),
                            cut(log.action_type(), 18),
                            lines.get(i),
                            cut(log.timestamp(), 20));
                } else {
                    System.out.printf(format, "", "", "", lines.get(i), "");
                }
            }
        }

        System.out.println(border);
        System.out.println("Total: " + logs.size());
    }

    // splits text into lines of at most `width` characters, breaking at spaces
    private List<String> wrap(String text, int width){
        List<String> lines = new ArrayList<>();

        if (text == null || text.isEmpty()){
            lines.add("");
            return lines;
        }

        StringBuilder line = new StringBuilder();

        for (String word : text.split(" ")){
            while (word.length() > width){
                if (line.length() > 0){
                    lines.add(line.toString());
                    line.setLength(0);
                }
                lines.add(word.substring(0, width));
                word = word.substring(width);
            }

            if (line.length() > 0 && line.length() + 1 + word.length() > width){
                lines.add(line.toString());
                line.setLength(0);
            }

            if (line.length() > 0){
                line.append(' ');
            }
            line.append(word);
        }

        if (line.length() > 0){
            lines.add(line.toString());
        }

        return lines;
    }

}