package com.scc.dao;

import com.scc.model.Application;
import com.scc.model.MyApplication;
import com.scc.model.WorkEntry;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ApplicationDao {

    // The application workflow from the spec:
    // Pending -> Accepted -> Work Submitted -> Employer Approved -> Payment Marked Received -> Completed & Closed
    // (Pending can also become Rejected.)
    public static final String PENDING = "Pending";
    public static final String ACCEPTED = "Accepted";
    public static final String REJECTED = "Rejected";
    public static final String WORK_SUBMITTED = "Work Submitted";
    public static final String EMPLOYER_APPROVED = "Employer Approved";
    public static final String PAYMENT_RECEIVED = "Payment Marked Received";
    public static final String COMPLETED = "Completed & Closed";

    private static final String SELECT_APP =
            "SELECT a.application_id, a.gig_id, g.title AS gig_title, a.student_id, "
                    + "u.full_name AS student_name, sp.course_year AS course_year, "
                    + "a.date_applied, a.status, a.message "
                    + "FROM Applications a "
                    + "JOIN Gigs g ON a.gig_id = g.gig_id "
                    + "JOIN Users u ON a.student_id = u.user_id "
                    + "LEFT JOIN Student_Profiles sp ON sp.user_id = a.student_id ";

    // ------------------------------------------------------------------
    // READ
    // ------------------------------------------------------------------

    /** All applications to this employer's gigs. Pass a status to filter, or null for every status. */
    public List<Application> getByEmployer(int employerId, String status){
        if (status == null) {
            return query(SELECT_APP + "WHERE g.employer_id = ? ORDER BY a.application_id DESC",
                    employerId);
        }
        return query(SELECT_APP + "WHERE g.employer_id = ? AND a.status = ? ORDER BY a.application_id DESC",
                employerId, status);
    }

    /** Completed jobs of this employer that the employer has not rated yet. */
    public List<Application> getUnratedCompleted(int employerId){
        return query(SELECT_APP
                        + "WHERE g.employer_id = ? AND a.status = 'Completed & Closed' "
                        + "AND NOT EXISTS (SELECT 1 FROM Reviews r WHERE r.gig_id = a.gig_id "
                        + "AND r.reviewer_id = g.employer_id AND r.reviewee_id = a.student_id) "
                        + "ORDER BY a.application_id DESC",
                employerId);
    }

    /** A student's completed jobs, newest first. */
    public List<WorkEntry> getWorkHistory(int studentId){
        List<WorkEntry> history = new ArrayList<>();
        String sql = "SELECT g.title AS gig_title, u.full_name AS employer_name, g.pay_amount, a.date_completed "
                + "FROM Applications a "
                + "JOIN Gigs g ON a.gig_id = g.gig_id "
                + "JOIN Users u ON g.employer_id = u.user_id "
                + "WHERE a.student_id = ? AND a.status = 'Completed & Closed' "
                + "ORDER BY a.date_completed DESC";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, studentId);

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    history.add(new WorkEntry(
                            rs.getString("gig_title"),
                            rs.getString("employer_name"),
                            rs.getDouble("pay_amount"),
                            rs.getString("date_completed")
                    ));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error fetching work history: " + e.getMessage());
        }
        return history;
    }

    // ------------------------------------------------------------------
    // STATUS CHANGES (employer side)
    // Each method only succeeds if the gig belongs to this employer and the
    // application is currently in the expected status. Errors are printed here;
    // the caller prints the success message.
    // ------------------------------------------------------------------

    /** Pending -> Accepted, and the gig becomes Filled. One accepted student per gig. */
    public boolean acceptApplication(int applicationId, int employerId){
        String gigSql = "UPDATE Gigs SET status = 'Filled' "
                + "WHERE employer_id = ? AND status = 'Open' "
                + "AND gig_id = (SELECT gig_id FROM Applications WHERE application_id = ?)";
        String appSql = "UPDATE Applications SET status = 'Accepted' "
                + "WHERE application_id = ? AND status = 'Pending'";

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);

            try (PreparedStatement gigStmt = conn.prepareStatement(gigSql);
                 PreparedStatement appStmt = conn.prepareStatement(appSql)) {

                gigStmt.setInt(1, employerId);
                gigStmt.setInt(2, applicationId);
                if (gigStmt.executeUpdate() == 0) {
                    rollbackQuietly(conn);
                    System.out.println(" -> [ERROR] This gig is no longer open, so another student can't be accepted.");
                    return false;
                }

                appStmt.setInt(1, applicationId);
                if (appStmt.executeUpdate() == 0) {
                    rollbackQuietly(conn);
                    System.out.println(" -> [ERROR] This application is no longer pending.");
                    return false;
                }

                conn.commit();
                return true;

            } catch (SQLException e) {
                rollbackQuietly(conn);
                System.err.println("Error accepting application: " + e.getMessage());
                return false;
            }
        } catch (SQLException e) {
            System.err.println("Error accepting application: " + e.getMessage());
            return false;
        }
    }

    /** Pending -> Rejected. */
    public boolean rejectApplication(int applicationId, int employerId){
        return transition(applicationId, employerId, PENDING, REJECTED);
    }

    /** Work Submitted -> Employer Approved. */
    public boolean approveWork(int applicationId, int employerId){
        return transition(applicationId, employerId, WORK_SUBMITTED, EMPLOYER_APPROVED);
    }

    /** Payment Marked Received -> Completed & Closed, records the completion date, and the gig becomes Completed. */
    public boolean completeAndClose(int applicationId, int employerId){
        String appSql = "UPDATE Applications SET status = 'Completed & Closed', "
                + "date_completed = datetime('now', 'localtime') "
                + "WHERE application_id = ? AND status = 'Payment Marked Received' "
                + "AND gig_id IN (SELECT gig_id FROM Gigs WHERE employer_id = ?)";
        String gigSql = "UPDATE Gigs SET status = 'Completed' "
                + "WHERE gig_id = (SELECT gig_id FROM Applications WHERE application_id = ?)";

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);

            try (PreparedStatement appStmt = conn.prepareStatement(appSql);
                 PreparedStatement gigStmt = conn.prepareStatement(gigSql)) {

                appStmt.setInt(1, applicationId);
                appStmt.setInt(2, employerId);
                if (appStmt.executeUpdate() == 0) {
                    rollbackQuietly(conn);
                    System.out.println(" -> [ERROR] Payment has not been marked as received for this application.");
                    return false;
                }

                gigStmt.setInt(1, applicationId);
                gigStmt.executeUpdate();

                conn.commit();
                return true;

            } catch (SQLException e) {
                rollbackQuietly(conn);
                System.err.println("Error completing application: " + e.getMessage());
                return false;
            }
        } catch (SQLException e) {
            System.err.println("Error completing application: " + e.getMessage());
            return false;
        }
    }

    // ------------------------------------------------------------------
    // STUDENT SIDE
    // ------------------------------------------------------------------

    /**
     * A student applies to a gig. Fails if the gig is no longer open or the
     * student already applied. Errors are printed here; the caller prints success.
     */
    public boolean apply(int gigId, int studentId, String message){
        String sql = "INSERT INTO Applications(gig_id, student_id, message) "
                + "SELECT g.gig_id, ?, ? FROM Gigs g "
                + "WHERE g.gig_id = ? AND g.status = 'Open' AND g.deadline >= date('now', 'localtime')";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, studentId);
            pstmt.setString(2, message);
            pstmt.setInt(3, gigId);

            if (pstmt.executeUpdate() > 0) return true;

            System.out.println(" -> [ERROR] This gig is no longer open for applications.");

        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().contains("UNIQUE")) {
                System.out.println(" -> [ERROR] You have already applied to this gig.");
            } else {
                System.err.println("Error submitting application: " + e.getMessage());
            }
        }
        return false;
    }

    /** All of this student's applications, newest first. Pass a status to filter, or null for every status. */
    public List<MyApplication> getByStudent(int studentId, String status){
        List<MyApplication> list = new ArrayList<>();

        String sql = "SELECT a.application_id, a.gig_id, g.title AS gig_title, u.full_name AS employer_name, "
                + "g.pay_amount, g.deadline, a.date_applied, a.status, a.message "
                + "FROM Applications a "
                + "JOIN Gigs g ON a.gig_id = g.gig_id "
                + "JOIN Users u ON g.employer_id = u.user_id "
                + "WHERE a.student_id = ? "
                + (status != null ? "AND a.status = ? " : "")
                + "ORDER BY a.application_id DESC";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, studentId);
            if (status != null) {
                pstmt.setString(2, status);
            }

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    list.add(new MyApplication(
                            rs.getInt("application_id"),
                            rs.getInt("gig_id"),
                            rs.getString("gig_title"),
                            rs.getString("employer_name"),
                            rs.getDouble("pay_amount"),
                            rs.getString("deadline"),
                            rs.getString("date_applied"),
                            rs.getString("status"),
                            rs.getString("message")
                    ));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error fetching your applications: " + e.getMessage());
        }
        return list;
    }

    /** Accepted -> Work Submitted. */
    public boolean submitWork(int applicationId, int studentId){
        return studentTransition(applicationId, studentId, ACCEPTED, WORK_SUBMITTED);
    }

    /** Employer Approved -> Payment Marked Received. */
    public boolean markPaymentReceived(int applicationId, int studentId){
        return studentTransition(applicationId, studentId, EMPLOYER_APPROVED, PAYMENT_RECEIVED);
    }

    private boolean studentTransition(int applicationId, int studentId, String from, String to){
        String sql = "UPDATE Applications SET status = ? "
                + "WHERE application_id = ? AND student_id = ? AND status = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, to);
            pstmt.setInt(2, applicationId);
            pstmt.setInt(3, studentId);
            pstmt.setString(4, from);

            if (pstmt.executeUpdate() > 0) return true;

            System.out.println(" -> [ERROR] This application is no longer '" + from + "'.");

        } catch (SQLException e) {
            System.err.println("Error updating application: " + e.getMessage());
        }
        return false;
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    private boolean transition(int applicationId, int employerId, String from, String to){
        String sql = "UPDATE Applications SET status = ? "
                + "WHERE application_id = ? AND status = ? "
                + "AND gig_id IN (SELECT gig_id FROM Gigs WHERE employer_id = ?)";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, to);
            pstmt.setInt(2, applicationId);
            pstmt.setString(3, from);
            pstmt.setInt(4, employerId);

            if (pstmt.executeUpdate() > 0) return true;

            System.out.println(" -> [ERROR] This application is no longer '" + from + "'.");

        } catch (SQLException e) {
            System.err.println("Error updating application: " + e.getMessage());
        }
        return false;
    }

    private void rollbackQuietly(Connection conn){
        try {
            conn.rollback();
        } catch (SQLException ignored) {
            // nothing more we can do
        }
    }

    private List<Application> query(String sql, Object... params){
        List<Application> list = new ArrayList<>();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            for (int i = 0; i < params.length; i++) {
                pstmt.setObject(i + 1, params[i]);
            }

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    list.add(new Application(
                            rs.getInt("application_id"),
                            rs.getInt("gig_id"),
                            rs.getString("gig_title"),
                            rs.getInt("student_id"),
                            rs.getString("student_name"),
                            rs.getString("course_year"),
                            rs.getString("date_applied"),
                            rs.getString("status"),
                            rs.getString("message")
                    ));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error fetching applications: " + e.getMessage());
        }
        return list;
    }
}