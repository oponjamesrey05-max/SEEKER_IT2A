package com.scc.dao;

import com.scc.model.Review;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ReviewDao {

    /** Saves a rating (1-5). One review per reviewer, student and gig. */
    public boolean addReview(int gigId, int reviewerId, int revieweeId, int rating, String comment){
        String sql = "INSERT INTO Reviews(gig_id, reviewer_id, reviewee_id, rating, comment) VALUES(?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, gigId);
            pstmt.setInt(2, reviewerId);
            pstmt.setInt(3, revieweeId);
            pstmt.setInt(4, rating);
            pstmt.setString(5, comment);
            pstmt.executeUpdate();
            return true;

        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().contains("UNIQUE")) {
                System.out.println(" -> [ERROR] You have already rated this student for this gig.");
            } else {
                System.err.println("Error saving review: " + e.getMessage());
            }
            return false;
        }
    }

    public List<Review> getReviewsForUser(int userId){
        List<Review> reviews = new ArrayList<>();
        String sql = "SELECT r.review_id, r.gig_id, g.title AS gig_title, r.reviewer_id, "
                + "u.full_name AS reviewer_name, r.reviewee_id, r.rating, r.comment, r.date_submitted "
                + "FROM Reviews r "
                + "JOIN Gigs g ON r.gig_id = g.gig_id "
                + "JOIN Users u ON r.reviewer_id = u.user_id "
                + "WHERE r.reviewee_id = ? ORDER BY r.review_id DESC";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, userId);

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    reviews.add(new Review(
                            rs.getInt("review_id"),
                            rs.getInt("gig_id"),
                            rs.getString("gig_title"),
                            rs.getInt("reviewer_id"),
                            rs.getString("reviewer_name"),
                            rs.getInt("reviewee_id"),
                            rs.getInt("rating"),
                            rs.getString("comment"),
                            rs.getString("date_submitted")
                    ));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error fetching reviews: " + e.getMessage());
        }
        return reviews;
    }

    /** Average rating (1.0 - 5.0), or -1 if the user has no ratings yet. */
    public double getAverageRating(int userId){
        String sql = "SELECT AVG(rating) AS avg_rating, COUNT(*) AS total FROM Reviews WHERE reviewee_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, userId);

            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next() && rs.getInt("total") > 0) {
                    return rs.getDouble("avg_rating");
                }
            }
        } catch (SQLException e) {
            System.err.println("Error computing rating: " + e.getMessage());
        }
        return -1;
    }
}