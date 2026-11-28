package com.scc.dao;

import com.scc.model.User;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.*;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

public class UserDao {

    private static final String HASH_PREFIX = "sha256:";

    public UserDao(){
        try(Connection conn = DatabaseConnection.getConnection()){
            defaultAdminGenerator(conn);
        }catch(SQLException e){
            System.err.println("Error seeding default admin: " + e.getMessage());
        }
    }

    public void defaultAdminGenerator(Connection conn){
        String checkSql = "SELECT COUNT(*) FROM Users WHERE role = 'Administrator'";
        String insertSql = "INSERT INTO Users(full_name, email, password, role, status) " +
                "VALUES('admin', 'admin@seeker.com', ?, 'Administrator', 'Active')";

        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(checkSql)){
            if (rs.next() && rs.getInt(1) == 0){
                try (PreparedStatement pstmt = conn.prepareStatement(insertSql)){
                    pstmt.setString(1, hashPassword("admin123"));
                    pstmt.executeUpdate();
                }
                System.out.println("-> Default Admin Created (Email: admin@seeker.com | Password: admin123)");
            }
        } catch (SQLException e){
            System.err.println("Error seeding default admin: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // PASSWORD HASHING  (stored as "sha256:<salt>:<hash>", both Base64)
    // ------------------------------------------------------------------

    private String hashPassword(String password){
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        String saltB64 = Base64.getEncoder().encodeToString(salt);
        return HASH_PREFIX + saltB64 + ":" + digest(saltB64, password);
    }

    private String digest(String saltB64, String password){
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest((saltB64 + password).getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is guaranteed to exist on every Java platform
            throw new IllegalStateException(e);
        }
    }

    private boolean isHashed(String stored){
        return stored != null && stored.startsWith(HASH_PREFIX);
    }

    private boolean verifyPassword(String password, String stored){
        if (stored == null) return false;

        // legacy account created before hashing was added: plain-text comparison
        if (!isHashed(stored)){
            return stored.equals(password);
        }

        String[] parts = stored.substring(HASH_PREFIX.length()).split(":");
        if (parts.length != 2) return false;

        String expected = parts[1];
        String actual = digest(parts[0], password);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8));
    }

    // ------------------------------------------------------------------
    // REGISTER / CREATE
    // ------------------------------------------------------------------

    public boolean registerUser(String fullName, String email, String password, String role) {

        String sql = "INSERT INTO Users(full_name, email, password, role, status) VALUES(?, ?, ?, ?, 'Pending')";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, fullName);
            pstmt.setString(2, email);
            pstmt.setString(3, hashPassword(password));
            pstmt.setString(4, role);
            pstmt.executeUpdate();

            System.out.println("-- Successful Registration, Waiting for Approval");
            return true;

        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().contains("UNIQUE")){
                System.out.println(" -- [ERROR] That email is already registered.");
            } else {
                System.err.println("Failed: " + e.getMessage());
            }
            return false;
        }
    }

    /** Inserts a user directly with the given status. Returns the new user_id, or -1 on failure. */
    public int createUser(String fullName, String email, String password, String role, String status){
        String normRole = normalizeRole(role.toUpperCase());
        String normStatus = normalizeStatus(status.toUpperCase());
        if (normRole == null || normStatus == null) return -1;

        String sql = "INSERT INTO Users(full_name, email, password, role, status) VALUES(?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            pstmt.setString(1, fullName);
            pstmt.setString(2, email);
            pstmt.setString(3, hashPassword(password));
            pstmt.setString(4, normRole);
            pstmt.setString(5, normStatus);
            pstmt.executeUpdate();

            try (ResultSet keys = pstmt.getGeneratedKeys()) {
                if (keys.next()) return keys.getInt(1);
            }
        } catch (SQLException e) {
            System.err.println("Error creating user: " + e.getMessage());
        }
        return -1;
    }

    // ------------------------------------------------------------------
    // LOGIN  (by email)
    // ------------------------------------------------------------------

    public User login(String email, String password){

        String sql = "SELECT user_id, full_name, email, password, role, status, date_created "
                + "FROM Users WHERE LOWER(email) = LOWER(?)";

        User found = null;
        boolean needsUpgrade = false;

        try(Connection conn = DatabaseConnection.getConnection();
            PreparedStatement pstmt = conn.prepareStatement(sql)){

            pstmt.setString(1, email == null ? "" : email.trim());

            try(ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    String stored = rs.getString("password");

                    // check the password first so status is never revealed for a wrong password
                    if (verifyPassword(password, stored)) {
                        needsUpgrade = !isHashed(stored);
                        found = new User(
                                rs.getInt("user_id"),
                                rs.getString("full_name"),
                                rs.getString("email"),
                                stored,
                                rs.getString("role"),
                                rs.getString("status"),
                                rs.getString("date_created")
                        );
                    }
                }
            }
        }catch(SQLException e){
            System.err.println("Error during login: " + e.getMessage());
            return null;
        }

        if (found == null) {
            System.out.println(" -- INVALID email or password -- ");
            return null;
        }

        String status = found.status();

        if ("PENDING".equalsIgnoreCase(status)) {
            System.out.println(" -- Account is pending, waiting for Approval");
            return null;
        }
        if ("DEACTIVATED".equalsIgnoreCase(status) || "INACTIVE".equalsIgnoreCase(status)) {
            System.out.println(" -- Account is " + status.toLowerCase() + ". Contact an administrator.");
            return null;
        }

        // first successful login of an old plain-text account: store it hashed from now on
        // (done after the SELECT is closed so SQLite is not locked)
        if (needsUpgrade) {
            upgradePassword(found.user_id(), password);
        }

        return found;
    }

    private void upgradePassword(int userId, String password){
        String sql = "UPDATE Users SET password = ? WHERE user_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, hashPassword(password));
            pstmt.setInt(2, userId);
            pstmt.executeUpdate();

        } catch (SQLException e) {
            System.err.println("Error upgrading password: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // READ
    // ------------------------------------------------------------------

    public List<User> getAllUser(){
        List<User> userList = new ArrayList<>();
        String sql = "SELECT user_id, full_name, email, password, role, status, date_created FROM Users";

        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()){
                userList.add(new User(
                        rs.getInt("user_id"),
                        rs.getString("full_name"),
                        rs.getString("email"),
                        rs.getString("password"),
                        rs.getString("role"),
                        rs.getString("status"),
                        rs.getString("date_created")
                ));
            }

        } catch (SQLException e) {
            System.err.println("Error fetching all users: " + e.getMessage());
        }

        return userList;
    }

    public List<User> getPendingUser(){
        List<User> pendingList = new ArrayList<>();
        String sql = "SELECT user_id, full_name, email, password, role, status, date_created "
                + "FROM Users WHERE status = 'Pending'";

        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while(rs.next()){
                pendingList.add(new User(
                        rs.getInt("user_id"),
                        rs.getString("full_name"),
                        rs.getString("email"),
                        rs.getString("password"),
                        rs.getString("role"),
                        rs.getString("status"),
                        rs.getString("date_created")
                ));
            }

        } catch (SQLException e) {
            System.err.println("Error fetching users: " +e.getMessage());
        }
        return pendingList;
    }

    // ------------------------------------------------------------------
    // UPDATE
    // ------------------------------------------------------------------

    public boolean approveUser(int userId){
        String sql = "UPDATE Users SET status = 'Active' WHERE user_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)){

            pstmt.setInt(1, userId);
            int rowsUpdated = pstmt.executeUpdate();

            if(rowsUpdated > 0){
                System.out.println(" -- User ID: "+userId+" has been set as ACTIVE successfully! --");
                return true;
            }else{
                System.out.println(" -- ID not found. ");
            }

        } catch (SQLException e) {
            System.err.println("Error approving users: " +e.getMessage());
        }

        return false;
    }

    public boolean updateUserAndStatus (int user_id, String newRole, String newStatus){

        String role = normalizeRole(newRole.toUpperCase());
        String status = normalizeStatus(newStatus.toUpperCase());

        if(role == null || status == null){
            System.out.println(" -> [ERROR] Invalid role or status.");
            return false;
        }

        String sql = "UPDATE Users SET role = ?, status = ? WHERE user_id = ?";

        try(
                Connection conn = DatabaseConnection.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)){

            pstmt.setString(1, role);
            pstmt.setString(2, status);
            pstmt.setInt(3, user_id);

            int rowsUpdated = pstmt.executeUpdate();

            if(rowsUpdated > 0){
                System.out.println(" -> User ID: "+user_id+" updated successfully!");
                return true;
            }else{
                System.out.println(" -> User ID not found.");
            }
            return false;
        } catch (SQLException e) {
            System.err.println("Error updating user: "+e.getMessage());
        }
        return false;

    }

    // ------------------------------------------------------------------
    // DELETE (permanent)
    // ------------------------------------------------------------------

    /**
     * Permanently removes a user. Their activity-log rows are removed first
     * (they have a foreign key to Users). Everything runs in one transaction,
     * so it either fully succeeds or nothing changes.
     */
    public boolean deleteUserPermanently(int userId){
        String deleteLogs = "DELETE FROM activity_logs WHERE user_id = ?";
        String deleteProfile = "DELETE FROM Student_Profiles WHERE user_id = ?";
        String deleteVerification = "DELETE FROM Student_Verifications WHERE student_id = ?";
        String deleteUser = "DELETE FROM Users WHERE user_id = ?";

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);

            try (PreparedStatement logStmt = conn.prepareStatement(deleteLogs);
                 PreparedStatement profileStmt = conn.prepareStatement(deleteProfile);
                 PreparedStatement verifyStmt = conn.prepareStatement(deleteVerification);
                 PreparedStatement userStmt = conn.prepareStatement(deleteUser)) {

                logStmt.setInt(1, userId);
                logStmt.executeUpdate();

                profileStmt.setInt(1, userId);
                profileStmt.executeUpdate();

                verifyStmt.setInt(1, userId);
                verifyStmt.executeUpdate();

                userStmt.setInt(1, userId);
                int rows = userStmt.executeUpdate();

                if (rows > 0) {
                    conn.commit();
                    System.out.println(" -> User ID: " + userId + " permanently deleted.");
                    return true;
                }

                conn.rollback();
                System.out.println(" -> User ID not found.");
                return false;

            } catch (SQLException e) {
                try { conn.rollback(); } catch (SQLException ignored) { }

                if (e.getMessage() != null && e.getMessage().toLowerCase().contains("foreign key")) {
                    System.out.println(" -> [ERROR] This user still has related records (gigs, applications, etc.). Deactivate the account instead.");
                } else {
                    System.err.println("Error deleting user: " + e.getMessage());
                }
                return false;
            }

        } catch (SQLException e) {
            System.err.println("Error deleting user: " + e.getMessage());
            return false;
        }
    }

    private String normalizeRole(String upperInput){
        return switch (upperInput){
            case "ADMINISTRATOR" -> "Administrator";
            case "EMPLOYER" -> "Employer";
            case "STUDENT FREELANCER" -> "Student Freelancer";
            case "STUDENT EMPLOYMENT LIAISON" -> "Student Employment Liaison";
            default -> null;
        };
    }

    private String normalizeStatus(String upperInput){
        return switch (upperInput){
            case "PENDING" -> "Pending";
            case "ACTIVE" -> "Active";
            case "INACTIVE" -> "Inactive";
            case "DEACTIVATED" -> "Deactivated";
            default -> null;
        };
    }

}