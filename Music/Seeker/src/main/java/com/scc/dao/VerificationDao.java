package com.scc.dao;

import com.scc.model.VerificationEntry;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class VerificationDao {

    public static final String VERIFIED = "Verified";
    public static final String REJECTED = "Rejected";
    public static final String NOT_REVIEWED = "Not Reviewed";

    private static final String SELECT_ENTRY =
            "SELECT u.user_id AS student_id, u.full_name AS student_name, u.email AS email, "
                    + "sp.course_year AS course_year, COALESCE(v.status, 'Not Reviewed') AS status, "
                    + "v.remarks AS remarks, vb.full_name AS verified_by, v.date_verified AS date_verified "
                    + "FROM Users u "
                    + "LEFT JOIN Student_Profiles sp ON sp.user_id = u.user_id "
                    + "LEFT JOIN Student_Verifications v ON v.student_id = u.user_id "
                    + "LEFT JOIN Users vb ON v.verified_by = vb.user_id "
                    + "WHERE u.role = 'Student Freelancer' ";

    /** Active students who have not been verified yet (never reviewed, or rejected earlier). */
    public List<VerificationEntry> getAwaiting(){
        return query(SELECT_ENTRY
                + "AND u.status = 'Active' AND (v.status IS NULL OR v.status = 'Rejected') "
                + "ORDER BY u.user_id");
    }

    public List<VerificationEntry> getVerified(){
        return query(SELECT_ENTRY
                + "AND v.status = 'Verified' "
                + "ORDER BY v.date_verified DESC, u.user_id");
    }

    /** True if a Liaison has verified this student's enrollment and academic standing. */
    public boolean isVerified(int studentId){
        String sql = "SELECT 1 FROM Student_Verifications WHERE student_id = ? AND status = 'Verified'";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, studentId);

            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            System.err.println("Error checking verification: " + e.getMessage());
            return false;
        }
    }

    /** Saves the Liaison's decision (Verified or Rejected). A student can be reviewed again later. */
    public boolean saveVerification(int studentId, int liaisonId, String status, String remarks){
        String updateSql = "UPDATE Student_Verifications SET status = ?, remarks = ?, verified_by = ?, "
                + "date_verified = datetime('now', 'localtime') WHERE student_id = ?";
        String insertSql = "INSERT INTO Student_Verifications(student_id, status, remarks, verified_by) "
                + "VALUES(?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection()) {

            try (PreparedStatement upd = conn.prepareStatement(updateSql)) {
                upd.setString(1, status);
                upd.setString(2, remarks);
                upd.setInt(3, liaisonId);
                upd.setInt(4, studentId);
                if (upd.executeUpdate() > 0) {
                    return true;
                }
            }

            // no row was updated, so this student has never been reviewed
            try (PreparedStatement ins = conn.prepareStatement(insertSql)) {
                ins.setInt(1, studentId);
                ins.setString(2, status);
                ins.setString(3, remarks);
                ins.setInt(4, liaisonId);
                ins.executeUpdate();
                return true;
            }

        } catch (SQLException e) {
            System.err.println("Error saving verification: " + e.getMessage());
            return false;
        }
    }

    private List<VerificationEntry> query(String sql){
        List<VerificationEntry> list = new ArrayList<>();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                list.add(new VerificationEntry(
                        rs.getInt("student_id"),
                        rs.getString("student_name"),
                        rs.getString("email"),
                        rs.getString("course_year"),
                        rs.getString("status"),
                        rs.getString("remarks"),
                        rs.getString("verified_by"),
                        rs.getString("date_verified")
                ));
            }
        } catch (SQLException e) {
            System.err.println("Error fetching students: " + e.getMessage());
        }
        return list;
    }
}