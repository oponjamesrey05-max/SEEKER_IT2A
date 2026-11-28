package com.scc.dao;

import com.scc.model.Gig;
import com.scc.model.GigListing;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class GigDao {

    /** The only categories a gig can have. Shared by the employer and student menus. */
    public static final String[] CATEGORIES = {
            "Graphic Design", "Encoding / Data Entry", "Tutoring", "Social Media", "Other"
    };

    public static final String STATUS_OPEN = "Open";
    public static final String STATUS_FILLED = "Filled";
    public static final String STATUS_COMPLETED = "Completed";
    public static final String STATUS_CLOSED = "Closed";
    public static final String STATUS_PENDING_REVIEW = "Pending Review";
    public static final String STATUS_REJECTED = "Rejected";

    /** A new gig waits for the Student Employment Liaison's approval before students can see it. */
    public static final String INITIAL_STATUS = STATUS_PENDING_REVIEW;

    /** Gigs in these statuses can still be edited or closed by their employer. */
    public static boolean canEditOrClose(String status){
        return STATUS_OPEN.equals(status)
                || STATUS_PENDING_REVIEW.equals(status)
                || STATUS_REJECTED.equals(status);
    }

    private static final String SELECT_GIGS =
            "SELECT gig_id, employer_id, title, category, description, pay_amount, deadline, status, date_posted FROM Gigs ";

    /** Inserts a gig and returns its new gig_id, or -1 on failure. */
    public int createGig(int employerId, String title, String category, String description,
                         double pay, String deadline){
        String sql = "INSERT INTO Gigs(employer_id, title, category, description, pay_amount, deadline, status) "
                + "VALUES(?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            pstmt.setInt(1, employerId);
            pstmt.setString(2, title);
            pstmt.setString(3, category);
            pstmt.setString(4, description);
            pstmt.setDouble(5, pay);
            pstmt.setString(6, deadline);
            pstmt.setString(7, INITIAL_STATUS);
            pstmt.executeUpdate();

            try (ResultSet keys = pstmt.getGeneratedKeys()) {
                if (keys.next()) return keys.getInt(1);
            }
        } catch (SQLException e) {
            System.err.println("Error posting gig: " + e.getMessage());
        }
        return -1;
    }

    public List<Gig> getByEmployer(int employerId){
        List<Gig> gigs = new ArrayList<>();
        String sql = SELECT_GIGS + "WHERE employer_id = ? ORDER BY gig_id DESC";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, employerId);

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    gigs.add(new Gig(
                            rs.getInt("gig_id"),
                            rs.getInt("employer_id"),
                            rs.getString("title"),
                            rs.getString("category"),
                            rs.getString("description"),
                            rs.getDouble("pay_amount"),
                            rs.getString("deadline"),
                            rs.getString("status"),
                            rs.getString("date_posted")
                    ));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error fetching gigs: " + e.getMessage());
        }
        return gigs;
    }

    /**
     * Edits a gig. Only the owner can edit it, and only while it is Open, Pending Review
     * or Rejected. Every edit sends the gig back to the Liaison for review.
     */
    public boolean updateGig(int gigId, int employerId, String title, String category,
                             String description, double pay, String deadline){
        String sql = "UPDATE Gigs SET title = ?, category = ?, description = ?, pay_amount = ?, deadline = ?, "
                + "status = 'Pending Review' "
                + "WHERE gig_id = ? AND employer_id = ? AND status IN ('Open', 'Pending Review', 'Rejected')";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, title);
            pstmt.setString(2, category);
            pstmt.setString(3, description);
            pstmt.setDouble(4, pay);
            pstmt.setString(5, deadline);
            pstmt.setInt(6, gigId);
            pstmt.setInt(7, employerId);

            return pstmt.executeUpdate() > 0;

        } catch (SQLException e) {
            System.err.println("Error updating gig: " + e.getMessage());
            return false;
        }
    }

    /** Soft delete: the row stays, its status becomes Closed. Works for Open, Pending Review and Rejected gigs. */
    public boolean closeGig(int gigId, int employerId){
        String sql = "UPDATE Gigs SET status = 'Closed' WHERE gig_id = ? AND employer_id = ? "
                + "AND status IN ('Open', 'Pending Review', 'Rejected')";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, gigId);
            pstmt.setInt(2, employerId);
            return pstmt.executeUpdate() > 0;

        } catch (SQLException e) {
            System.err.println("Error closing gig: " + e.getMessage());
            return false;
        }
    }

    /** Closes every unfinished gig (Open, Pending Review or Rejected) whose deadline has passed. Returns how many, or -1 on failure. */
    public int closeExpiredGigs(int employerId){
        String sql = "UPDATE Gigs SET status = 'Closed' "
                + "WHERE employer_id = ? AND status IN ('Open', 'Pending Review', 'Rejected') "
                + "AND deadline < date('now', 'localtime')";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, employerId);
            return pstmt.executeUpdate();

        } catch (SQLException e) {
            System.err.println("Error closing expired gigs: " + e.getMessage());
            return -1;
        }
    }

    /**
     * Gigs a student can apply to: Open, deadline not passed, employer account Active.
     * Every filter is optional; pass null to skip it.
     */
    public List<GigListing> searchOpenGigs(String category, Double minPay, Double maxPay, String dueOnOrBefore){
        List<GigListing> gigs = new ArrayList<>();
        List<Object> params = new ArrayList<>();

        StringBuilder sql = new StringBuilder(
                "SELECT g.gig_id, g.title, g.category, g.description, g.pay_amount, g.deadline, "
                        + "u.full_name AS employer_name "
                        + "FROM Gigs g JOIN Users u ON g.employer_id = u.user_id "
                        + "WHERE g.status = 'Open' AND g.deadline >= date('now', 'localtime') "
                        + "AND u.status = 'Active' ");

        if (category != null) {
            sql.append("AND g.category = ? ");
            params.add(category);
        }
        if (minPay != null) {
            sql.append("AND g.pay_amount >= ? ");
            params.add(minPay);
        }
        if (maxPay != null) {
            sql.append("AND g.pay_amount <= ? ");
            params.add(maxPay);
        }
        if (dueOnOrBefore != null) {
            sql.append("AND g.deadline <= ? ");
            params.add(dueOnOrBefore);
        }

        sql.append("ORDER BY g.deadline ASC, g.gig_id DESC");

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                pstmt.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    gigs.add(new GigListing(
                            rs.getInt("gig_id"),
                            rs.getString("title"),
                            rs.getString("category"),
                            rs.getString("description"),
                            rs.getDouble("pay_amount"),
                            rs.getString("deadline"),
                            rs.getString("employer_name")
                    ));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error searching gigs: " + e.getMessage());
        }
        return gigs;
    }
}