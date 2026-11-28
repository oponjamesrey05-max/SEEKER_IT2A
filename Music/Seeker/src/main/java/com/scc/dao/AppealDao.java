package com.scc.dao;

import com.scc.model.RatingAppeal;

import java.sql.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class AppealDao {

    public static final String OPEN = "Open";
    public static final String GRANTED = "Granted";
    public static final String DENIED = "Denied";

    private static final String SELECT_APPEAL =
            "SELECT ap.appeal_id, ap.review_id, g.title AS gig_title, ap.student_id, "
                    + "su.full_name AS student_name, eu.full_name AS employer_name, ap.original_rating, "
                    + "rv.comment AS review_comment, ap.reason, ap.status, ap.new_rating, ap.resolution, "
                    + "ap.date_filed, ap.date_resolved "
                    + "FROM Rating_Appeals ap "
                    + "JOIN Reviews rv ON ap.review_id = rv.review_id "
                    + "JOIN Gigs g ON rv.gig_id = g.gig_id "
                    + "JOIN Users su ON ap.student_id = su.user_id "
                    + "JOIN Users eu ON rv.reviewer_id = eu.user_id ";

    /** A student appeals a rating they received. Each rating can be appealed once. */
    public boolean fileAppeal(int reviewId, int studentId, String reason){
        String sql = "INSERT INTO Rating_Appeals(review_id, student_id, reason, original_rating) "
                + "SELECT r.review_id, ?, ?, r.rating FROM Reviews r "
                + "WHERE r.review_id = ? AND r.reviewee_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, studentId);
            pstmt.setString(2, reason);
            pstmt.setInt(3, reviewId);
            pstmt.setInt(4, studentId);

            if (pstmt.executeUpdate() > 0) return true;

            System.out.println(" -> [ERROR] That rating could not be found.");

        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().contains("UNIQUE")) {
                System.out.println(" -> [ERROR] You have already appealed this rating.");
            } else {
                System.err.println("Error filing appeal: " + e.getMessage());
            }
        }
        return false;
    }

    /** IDs of this student's ratings that already have an appeal. */
    public Set<Integer> getAppealedReviewIds(int studentId){
        Set<Integer> ids = new HashSet<>();
        String sql = "SELECT review_id FROM Rating_Appeals WHERE student_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, studentId);

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getInt("review_id"));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error fetching appeals: " + e.getMessage());
        }
        return ids;
    }

    /** Every appeal, open ones first. */
    public List<RatingAppeal> getAll(){
        return query(SELECT_APPEAL
                + "ORDER BY CASE ap.status WHEN 'Open' THEN 0 ELSE 1 END, ap.appeal_id DESC");
    }

    public List<RatingAppeal> getOpen(){
        return query(SELECT_APPEAL + "WHERE ap.status = 'Open' ORDER BY ap.appeal_id ASC");
    }

    public List<RatingAppeal> getByStudent(int studentId){
        return query(SELECT_APPEAL + "WHERE ap.student_id = ? ORDER BY ap.appeal_id DESC", studentId);
    }

    /**
     * The Liaison decides an appeal. If granted, the rating on the review is changed
     * to newRating. If denied, the rating stays as it was (newRating is ignored).
     */
    public boolean resolve(int appealId, int liaisonId, boolean granted, int newRating, String resolution){
        String appealSql = "UPDATE Rating_Appeals SET status = ?, new_rating = ?, resolution = ?, "
                + "resolved_by = ?, date_resolved = datetime('now', 'localtime') "
                + "WHERE appeal_id = ? AND status = 'Open'";
        String reviewSql = "UPDATE Reviews SET rating = ? "
                + "WHERE review_id = (SELECT review_id FROM Rating_Appeals WHERE appeal_id = ?)";

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);

            try (PreparedStatement appealStmt = conn.prepareStatement(appealSql);
                 PreparedStatement reviewStmt = conn.prepareStatement(reviewSql)) {

                appealStmt.setString(1, granted ? GRANTED : DENIED);
                if (granted) {
                    appealStmt.setInt(2, newRating);
                } else {
                    appealStmt.setNull(2, Types.INTEGER);
                }
                appealStmt.setString(3, resolution);
                appealStmt.setInt(4, liaisonId);
                appealStmt.setInt(5, appealId);

                if (appealStmt.executeUpdate() == 0) {
                    rollbackQuietly(conn);
                    System.out.println(" -> [ERROR] This appeal is no longer open.");
                    return false;
                }

                if (granted) {
                    reviewStmt.setInt(1, newRating);
                    reviewStmt.setInt(2, appealId);
                    reviewStmt.executeUpdate();
                }

                conn.commit();
                return true;

            } catch (SQLException e) {
                rollbackQuietly(conn);
                System.err.println("Error resolving appeal: " + e.getMessage());
                return false;
            }
        } catch (SQLException e) {
            System.err.println("Error resolving appeal: " + e.getMessage());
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

    private List<RatingAppeal> query(String sql, Object... params){
        List<RatingAppeal> list = new ArrayList<>();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            for (int i = 0; i < params.length; i++) {
                pstmt.setObject(i + 1, params[i]);
            }

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    list.add(new RatingAppeal(
                            rs.getInt("appeal_id"),
                            rs.getInt("review_id"),
                            rs.getString("gig_title"),
                            rs.getInt("student_id"),
                            rs.getString("student_name"),
                            rs.getString("employer_name"),
                            rs.getInt("original_rating"),
                            rs.getString("review_comment"),
                            rs.getString("reason"),
                            rs.getString("status"),
                            rs.getInt("new_rating"),
                            rs.getString("resolution"),
                            rs.getString("date_filed"),
                            rs.getString("date_resolved")
                    ));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error fetching appeals: " + e.getMessage());
        }
        return list;
    }
}