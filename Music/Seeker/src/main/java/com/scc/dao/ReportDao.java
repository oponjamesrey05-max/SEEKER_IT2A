package com.scc.dao;

import com.scc.model.EarningsDetail;
import com.scc.model.EarningsRow;
import com.scc.model.PlacementRow;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ReportDao {

    /** Every active student freelancer with their application counts. */
    public List<PlacementRow> getPlacementRows(){
        List<PlacementRow> rows = new ArrayList<>();

        String sql = "SELECT u.user_id AS student_id, u.full_name AS student_name, sp.course_year AS course_year, "
                + "COALESCE(v.status, 'Not Reviewed') AS verification, "
                + "(SELECT COUNT(*) FROM Applications a WHERE a.student_id = u.user_id) AS applied, "
                + "(SELECT COUNT(*) FROM Applications a WHERE a.student_id = u.user_id AND a.status IN "
                + "('Accepted', 'Work Submitted', 'Employer Approved', 'Payment Marked Received', 'Completed & Closed')) AS placed, "
                + "(SELECT COUNT(*) FROM Applications a WHERE a.student_id = u.user_id "
                + "AND a.status = 'Completed & Closed') AS completed "
                + "FROM Users u "
                + "LEFT JOIN Student_Profiles sp ON sp.user_id = u.user_id "
                + "LEFT JOIN Student_Verifications v ON v.student_id = u.user_id "
                + "WHERE u.role = 'Student Freelancer' AND u.status = 'Active' "
                + "ORDER BY completed DESC, placed DESC, u.user_id ASC";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                rows.add(new PlacementRow(
                        rs.getInt("student_id"),
                        rs.getString("student_name"),
                        rs.getString("course_year"),
                        rs.getString("verification"),
                        rs.getInt("applied"),
                        rs.getInt("placed"),
                        rs.getInt("completed")
                ));
            }
        } catch (SQLException e) {
            System.err.println("Error building placement report: " + e.getMessage());
        }
        return rows;
    }

    /** Students with at least one completed job, highest earner first. */
    public List<EarningsRow> getEarningsRows(){
        List<EarningsRow> rows = new ArrayList<>();

        String sql = "SELECT u.user_id AS student_id, u.full_name AS student_name, sp.course_year AS course_year, "
                + "COUNT(a.application_id) AS jobs, COALESCE(SUM(g.pay_amount), 0) AS earned, "
                + "(SELECT AVG(r.rating) FROM Reviews r WHERE r.reviewee_id = u.user_id) AS avg_rating, "
                + "(SELECT COUNT(*) FROM Reviews r WHERE r.reviewee_id = u.user_id) AS rating_count "
                + "FROM Users u "
                + "LEFT JOIN Student_Profiles sp ON sp.user_id = u.user_id "
                + "JOIN Applications a ON a.student_id = u.user_id AND a.status = 'Completed & Closed' "
                + "JOIN Gigs g ON a.gig_id = g.gig_id "
                + "WHERE u.role = 'Student Freelancer' "
                + "GROUP BY u.user_id "
                + "ORDER BY earned DESC, u.user_id ASC";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                int ratingCount = rs.getInt("rating_count");
                rows.add(new EarningsRow(
                        rs.getInt("student_id"),
                        rs.getString("student_name"),
                        rs.getString("course_year"),
                        rs.getInt("jobs"),
                        rs.getDouble("earned"),
                        ratingCount > 0 ? rs.getDouble("avg_rating") : -1,
                        ratingCount
                ));
            }
        } catch (SQLException e) {
            System.err.println("Error building earnings report: " + e.getMessage());
        }
        return rows;
    }

    /** One row per completed job, with the employer's rating for it if there is one. */
    public List<EarningsDetail> getEarningsDetail(){
        List<EarningsDetail> rows = new ArrayList<>();

        String sql = "SELECT u.user_id AS student_id, u.full_name AS student_name, sp.course_year AS course_year, "
                + "g.title AS gig_title, g.category AS category, eu.full_name AS employer_name, "
                + "g.pay_amount AS pay_amount, a.date_completed AS date_completed, r.rating AS rating "
                + "FROM Applications a "
                + "JOIN Users u ON a.student_id = u.user_id "
                + "LEFT JOIN Student_Profiles sp ON sp.user_id = u.user_id "
                + "JOIN Gigs g ON a.gig_id = g.gig_id "
                + "JOIN Users eu ON g.employer_id = eu.user_id "
                + "LEFT JOIN Reviews r ON r.gig_id = g.gig_id AND r.reviewee_id = a.student_id "
                + "WHERE a.status = 'Completed & Closed' "
                + "ORDER BY u.full_name ASC, a.date_completed ASC";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                rows.add(new EarningsDetail(
                        rs.getInt("student_id"),
                        rs.getString("student_name"),
                        rs.getString("course_year"),
                        rs.getString("gig_title"),
                        rs.getString("category"),
                        rs.getString("employer_name"),
                        rs.getDouble("pay_amount"),
                        rs.getString("date_completed"),
                        rs.getInt("rating")
                ));
            }
        } catch (SQLException e) {
            System.err.println("Error building earnings detail: " + e.getMessage());
        }
        return rows;
    }
}