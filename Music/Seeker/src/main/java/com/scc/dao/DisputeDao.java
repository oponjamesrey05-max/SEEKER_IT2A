package com.scc.dao;

import com.scc.model.PaymentDispute;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class DisputeDao {

    public static final String OPEN = "Open";
    public static final String RESOLVED = "Resolved";

    public static final String PAYMENT_CONFIRMED = "Payment Confirmed";
    public static final String NO_CHANGE = "No Change";

    private static final String SELECT_DISPUTE =
            "SELECT d.dispute_id, d.application_id, g.title AS gig_title, su.full_name AS student_name, "
                    + "eu.full_name AS employer_name, g.pay_amount, a.status AS application_status, "
                    + "d.filed_by, fu.full_name AS filed_by_name, fu.role AS filed_by_role, d.reason, d.status, "
                    + "d.outcome, d.resolution, d.date_filed, d.date_resolved "
                    + "FROM Payment_Disputes d "
                    + "JOIN Applications a ON d.application_id = a.application_id "
                    + "JOIN Gigs g ON a.gig_id = g.gig_id "
                    + "JOIN Users su ON a.student_id = su.user_id "
                    + "JOIN Users eu ON g.employer_id = eu.user_id "
                    + "JOIN Users fu ON d.filed_by = fu.user_id ";

    /** A payment dispute only makes sense once the work is approved and payment is pending or claimed. */
    public static boolean canDispute(String applicationStatus){
        return ApplicationDao.EMPLOYER_APPROVED.equals(applicationStatus)
                || ApplicationDao.PAYMENT_RECEIVED.equals(applicationStatus);
    }

    /**
     * The student or the employer of an application reports a payment problem.
     * Fails if the filer isn't one of them, the application isn't at the payment stage,
     * or a dispute on it is already open. Errors are printed here; the caller prints success.
     */
    public boolean fileDispute(int applicationId, int filedBy, String reason){
        String sql = "INSERT INTO Payment_Disputes(application_id, filed_by, reason) "
                + "SELECT a.application_id, ?, ? FROM Applications a "
                + "JOIN Gigs g ON a.gig_id = g.gig_id "
                + "WHERE a.application_id = ? AND (a.student_id = ? OR g.employer_id = ?) "
                + "AND a.status IN ('Employer Approved', 'Payment Marked Received') "
                + "AND NOT EXISTS (SELECT 1 FROM Payment_Disputes d "
                + "WHERE d.application_id = a.application_id AND d.status = 'Open')";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, filedBy);
            pstmt.setString(2, reason);
            pstmt.setInt(3, applicationId);
            pstmt.setInt(4, filedBy);
            pstmt.setInt(5, filedBy);

            if (pstmt.executeUpdate() > 0) return true;

            System.out.println(" -> [ERROR] A dispute can't be filed for this application. "
                    + "A dispute may already be open, or it isn't at the payment stage.");

        } catch (SQLException e) {
            System.err.println("Error filing dispute: " + e.getMessage());
        }
        return false;
    }

    /** Every dispute, open ones first. */
    public List<PaymentDispute> getAll(){
        return query(SELECT_DISPUTE
                + "ORDER BY CASE d.status WHEN 'Open' THEN 0 ELSE 1 END, d.dispute_id DESC");
    }

    public List<PaymentDispute> getOpen(){
        return query(SELECT_DISPUTE + "WHERE d.status = 'Open' ORDER BY d.dispute_id ASC");
    }

    /** Disputes on this user's applications, whether they filed them or the other side did. */
    public List<PaymentDispute> getByUser(int userId){
        return query(SELECT_DISPUTE
                        + "WHERE a.student_id = ? OR g.employer_id = ? ORDER BY d.dispute_id DESC",
                userId, userId);
    }

    /**
     * The Liaison closes a dispute. With outcome PAYMENT_CONFIRMED the application moves from
     * Employer Approved to Payment Marked Received, so the employer can close the gig.
     */
    public boolean resolve(int disputeId, int liaisonId, String outcome, String resolution){
        String disputeSql = "UPDATE Payment_Disputes SET status = 'Resolved', outcome = ?, resolution = ?, "
                + "resolved_by = ?, date_resolved = datetime('now', 'localtime') "
                + "WHERE dispute_id = ? AND status = 'Open'";
        String appSql = "UPDATE Applications SET status = 'Payment Marked Received' "
                + "WHERE status = 'Employer Approved' "
                + "AND application_id = (SELECT application_id FROM Payment_Disputes WHERE dispute_id = ?)";

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);

            try (PreparedStatement disputeStmt = conn.prepareStatement(disputeSql);
                 PreparedStatement appStmt = conn.prepareStatement(appSql)) {

                disputeStmt.setString(1, outcome);
                disputeStmt.setString(2, resolution);
                disputeStmt.setInt(3, liaisonId);
                disputeStmt.setInt(4, disputeId);

                if (disputeStmt.executeUpdate() == 0) {
                    rollbackQuietly(conn);
                    System.out.println(" -> [ERROR] This dispute is no longer open.");
                    return false;
                }

                if (PAYMENT_CONFIRMED.equals(outcome)) {
                    appStmt.setInt(1, disputeId);
                    appStmt.executeUpdate();
                }

                conn.commit();
                return true;

            } catch (SQLException e) {
                rollbackQuietly(conn);
                System.err.println("Error resolving dispute: " + e.getMessage());
                return false;
            }
        } catch (SQLException e) {
            System.err.println("Error resolving dispute: " + e.getMessage());
            return false;
        }
    }

    private void rollbackQuietly(Connection conn){
        try {
            conn.rollback();
        } catch (SQLException ignored) {
            // nothing more we can do
        }
    }

    private List<PaymentDispute> query(String sql, Object... params){
        List<PaymentDispute> list = new ArrayList<>();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            for (int i = 0; i < params.length; i++) {
                pstmt.setObject(i + 1, params[i]);
            }

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    list.add(new PaymentDispute(
                            rs.getInt("dispute_id"),
                            rs.getInt("application_id"),
                            rs.getString("gig_title"),
                            rs.getString("student_name"),
                            rs.getString("employer_name"),
                            rs.getDouble("pay_amount"),
                            rs.getString("application_status"),
                            rs.getInt("filed_by"),
                            rs.getString("filed_by_name"),
                            rs.getString("filed_by_role"),
                            rs.getString("reason"),
                            rs.getString("status"),
                            rs.getString("outcome"),
                            rs.getString("resolution"),
                            rs.getString("date_filed"),
                            rs.getString("date_resolved")
                    ));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error fetching disputes: " + e.getMessage());
        }
        return list;
    }
}