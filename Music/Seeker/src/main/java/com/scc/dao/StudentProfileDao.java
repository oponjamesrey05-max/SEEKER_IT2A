package com.scc.dao;

import com.scc.model.StudentProfile;

import java.sql.*;

public class StudentProfileDao {

    /** Returns the student's profile, or null if they have not created one yet. */
    public StudentProfile getByUserId(int userId){
        String sql = "SELECT profile_id, user_id, course_year, skills, availability, bio "
                + "FROM Student_Profiles WHERE user_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, userId);

            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return new StudentProfile(
                            rs.getInt("profile_id"),
                            rs.getInt("user_id"),
                            rs.getString("course_year"),
                            rs.getString("skills"),
                            rs.getString("availability"),
                            rs.getString("bio")
                    );
                }
            }
        } catch (SQLException e) {
            System.err.println("Error fetching student profile: " + e.getMessage());
        }
        return null;
    }
}