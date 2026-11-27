package com.scc.dao;

import com.scc.model.Gig;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class GigDao {

    public static final String STATUS_OPEN = "Open";
    public static final String STATUS_FILLED = "Filled";
    public static final String STATUS_COMPLETED = "Completed";
    public static final String STATUS_CLOSED = "Closed";

    /**
     * Status a newly posted gig starts with. It is "Open" for now because the
     * Liaison's review screen does not exist yet. Once it does, change this to
     * "Pending Review" so gigs only go live after the Liaison approves them.
     */
    public static final String INITIAL_STATUS = STATUS_OPEN;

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

    /** Edits a gig. Only the owner can edit it, and only while it is still Open. */
    public boolean updateGig(int gigId, int employerId, String title, String category,
                             String description, double pay, String deadline){
        String sql = "UPDATE Gigs SET title = ?, category = ?, description = ?, pay_amount = ?, deadline = ? "
                + "WHERE gig_id = ? AND employer_id = ? AND status = 'Open'";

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

    /** Soft delete: the row stays, its status becomes Closed. Only Open gigs can be closed. */
    public boolean closeGig(int gigId, int employerId){
        String sql = "UPDATE Gigs SET status = 'Closed' WHERE gig_id = ? AND employer_id = ? AND status = 'Open'";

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

    /** Closes every Open gig of this employer whose deadline has passed. Returns how many, or -1 on failure. */
    public int closeExpiredGigs(int employerId){
        String sql = "UPDATE Gigs SET status = 'Closed' "
                + "WHERE employer_id = ? AND status = 'Open' AND deadline < date('now', 'localtime')";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, employerId);
            return pstmt.executeUpdate();

        } catch (SQLException e) {
            System.err.println("Error closing expired gigs: " + e.getMessage());
            return -1;
        }
    }
}