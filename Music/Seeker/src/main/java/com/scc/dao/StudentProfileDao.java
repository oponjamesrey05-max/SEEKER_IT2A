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

    /** Creates the student's profile, or updates it if one already exists. */
    public boolean saveProfile(int userId, String courseYear, String skills, String availability, String bio){
        String updateSql = "UPDATE Student_Profiles SET course_year = ?, skills = ?, availability = ?, bio = ? "
                + "WHERE user_id = ?";
        String insertSql = "INSERT INTO Student_Profiles(user_id, course_year, skills, availability, bio) "
                + "VALUES(?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection()) {

            try (PreparedStatement upd = conn.prepareStatement(updateSql)) {
                upd.setString(1, courseYear);
                upd.setString(2, skills);
                upd.setString(3, availability);
                upd.setString(4, bio);
                upd.setInt(5, userId);
                if (upd.executeUpdate() > 0) {
                    return true;
                }
            }

            // no row was updated, so this student has no profile yet
            try (PreparedStatement ins = conn.prepareStatement(insertSql)) {
                ins.setInt(1, userId);
                ins.setString(2, courseYear);
                ins.setString(3, skills);
                ins.setString(4, availability);
                ins.setString(5, bio);
                ins.executeUpdate();
                return true;
            }

        } catch (SQLException e) {
            System.err.println("Error saving student profile: " + e.getMessage());
            return false;
        }
    }
}