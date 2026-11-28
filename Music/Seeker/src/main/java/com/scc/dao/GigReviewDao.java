package com.scc.dao;

import com.scc.model.GigListing;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** The Student Employment Liaison's review of newly posted (or re-submitted) gigs. */
public class GigReviewDao {

    public static final String APPROVED = "Approved";
    public static final String REJECTED = "Rejected";

    /** Gigs waiting for a decision, oldest first. */
    public List<GigListing> getPendingReview(){
        List<GigListing> gigs = new ArrayList<>();
        String sql = "SELECT g.gig_id, g.title, g.category, g.description, g.pay_amount, g.deadline, "
                + "u.full_name AS employer_name "
                + "FROM Gigs g JOIN Users u ON g.employer_id = u.user_id "
                + "WHERE g.status = 'Pending Review' ORDER BY g.gig_id ASC";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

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
        } catch (SQLException e) {
            System.err.println("Error fetching gigs pending review: " + e.getMessage());
        }
        return gigs;
    }

    /** Pending Review -> Open (the gig goes live). Not allowed once the deadline has passed. */
    public boolean approveGig(int gigId, int liaisonId, String remarks){
        String gigSql = "UPDATE Gigs SET status = 'Open' "
                + "WHERE gig_id = ? AND status = 'Pending Review' AND deadline >= date('now', 'localtime')";

        return decide(gigId, liaisonId, gigSql, APPROVED, remarks,
                " -> [ERROR] This gig is no longer pending, or its deadline has already passed. Reject it instead.");
    }

    /** Pending Review -> Rejected. The employer sees the reason and can edit and resubmit. */
    public boolean rejectGig(int gigId, int liaisonId, String remarks){
        String gigSql = "UPDATE Gigs SET status = 'Rejected' WHERE gig_id = ? AND status = 'Pending Review'";

        return decide(gigId, liaisonId, gigSql, REJECTED, remarks,
                " -> [ERROR] This gig is no longer pending review.");
    }

    /** The Liaison's reason for rejecting a gig, or null if there is none. */
    public String getRejectionNote(int gigId){
        String sql = "SELECT remarks FROM Gig_Approvals WHERE gig_id = ? AND decision = 'Rejected'";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, gigId);

            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("remarks");
                }
            }
        } catch (SQLException e) {
            System.err.println("Error fetching review note: " + e.getMessage());
        }
        return null;
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    /** Changes the gig's status and records the decision in one transaction. */
    private boolean decide(int gigId, int liaisonId, String gigSql, String decision,
                           String remarks, String notAllowedMessage){

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);

            try (PreparedStatement gigStmt = conn.prepareStatement(gigSql)) {

                gigStmt.setInt(1, gigId);
                if (gigStmt.executeUpdate() == 0) {
                    rollbackQuietly(conn);
                    System.out.println(notAllowedMessage);
                    return false;
                }

                recordDecision(conn, gigId, liaisonId, decision, remarks);

                conn.commit();
                return true;

            } catch (SQLException e) {
                rollbackQuietly(conn);
                System.err.println("Error saving gig review: " + e.getMessage());
                return false;
            }
        } catch (SQLException e) {
            System.err.println("Error saving gig review: " + e.getMessage());
            return false;
        }
    }

    private void recordDecision(Connection conn, int gigId, int liaisonId,
                                String decision, String remarks) throws SQLException {
        String updateSql = "UPDATE Gig_Approvals SET decision = ?, remarks = ?, reviewed_by = ?, "
                + "date_reviewed = datetime('now', 'localtime') WHERE gig_id = ?";
        String insertSql = "INSERT INTO Gig_Approvals(gig_id, decision, remarks, reviewed_by) VALUES(?, ?, ?, ?)";

        try (PreparedStatement upd = conn.prepareStatement(updateSql)) {
            upd.setString(1, decision);
            upd.setString(2, remarks);
            upd.setInt(3, liaisonId);
            upd.setInt(4, gigId);
            if (upd.executeUpdate() > 0) {
                return;
            }
        }

        // first decision on this gig
        try (PreparedStatement ins = conn.prepareStatement(insertSql)) {
            ins.setInt(1, gigId);
            ins.setString(2, decision);
            ins.setString(3, remarks);
            ins.setInt(4, liaisonId);
            ins.executeUpdate();
        }
    }

    private void rollbackQuietly(Connection conn){
        try {
            conn.rollback();
        } catch (SQLException ignored) {
            // nothing more we can do
        }
    }
}