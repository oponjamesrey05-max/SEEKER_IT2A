package com.scc.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseInitializer {

    public static void initializer() {
        // Users must exist before UserDao seeds the default admin.
        // Every other table has a foreign key to Users, and Applications/Reviews
        // also point to Gigs, so the order below matters.
        createTable("Users",
                "CREATE TABLE IF NOT EXISTS Users ("
                        + "user_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + "full_name TEXT NOT NULL, "
                        + "email TEXT NOT NULL UNIQUE, "
                        + "password TEXT NOT NULL, "
                        + "role TEXT NOT NULL, "
                        + "status TEXT NOT NULL DEFAULT 'Pending', "
                        + "date_created DATETIME DEFAULT (datetime('now', 'localtime'))"
                        + ")");

        new UserDao();

        createTable("Student_Profiles",
                "CREATE TABLE IF NOT EXISTS Student_Profiles ("
                        + "profile_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + "user_id INTEGER NOT NULL UNIQUE, "
                        + "course_year TEXT, "
                        + "skills TEXT, "
                        + "availability TEXT, "
                        + "bio TEXT, "
                        + "FOREIGN KEY (user_id) REFERENCES Users(user_id)"
                        + ")");

        createTable("Student_Verifications",
                "CREATE TABLE IF NOT EXISTS Student_Verifications ("
                        + "verification_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + "student_id INTEGER NOT NULL UNIQUE, "
                        + "status TEXT NOT NULL, "
                        + "remarks TEXT, "
                        + "verified_by INTEGER NOT NULL, "
                        + "date_verified DATETIME DEFAULT (datetime('now', 'localtime')), "
                        + "FOREIGN KEY (student_id) REFERENCES Users(user_id), "
                        + "FOREIGN KEY (verified_by) REFERENCES Users(user_id)"
                        + ")");

        createTable("Gigs",
                "CREATE TABLE IF NOT EXISTS Gigs ("
                        + "gig_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + "employer_id INTEGER NOT NULL, "
                        + "title TEXT NOT NULL, "
                        + "category TEXT NOT NULL, "
                        + "description TEXT NOT NULL, "
                        + "pay_amount REAL NOT NULL, "
                        + "deadline TEXT NOT NULL, "
                        + "status TEXT NOT NULL DEFAULT 'Open', "
                        + "date_posted DATETIME DEFAULT (datetime('now', 'localtime')), "
                        + "FOREIGN KEY (employer_id) REFERENCES Users(user_id)"
                        + ")");

        createTable("Gig_Approvals",
                "CREATE TABLE IF NOT EXISTS Gig_Approvals ("
                        + "approval_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + "gig_id INTEGER NOT NULL UNIQUE, "
                        + "decision TEXT NOT NULL, "
                        + "remarks TEXT, "
                        + "reviewed_by INTEGER NOT NULL, "
                        + "date_reviewed DATETIME DEFAULT (datetime('now', 'localtime')), "
                        + "FOREIGN KEY (gig_id) REFERENCES Gigs(gig_id), "
                        + "FOREIGN KEY (reviewed_by) REFERENCES Users(user_id)"
                        + ")");

        createTable("Applications",
                "CREATE TABLE IF NOT EXISTS Applications ("
                        + "application_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + "gig_id INTEGER NOT NULL, "
                        + "student_id INTEGER NOT NULL, "
                        + "date_applied DATETIME DEFAULT (datetime('now', 'localtime')), "
                        + "status TEXT NOT NULL DEFAULT 'Pending', "
                        + "message TEXT, "
                        + "date_completed DATETIME, "
                        + "UNIQUE (gig_id, student_id), "
                        + "FOREIGN KEY (gig_id) REFERENCES Gigs(gig_id), "
                        + "FOREIGN KEY (student_id) REFERENCES Users(user_id)"
                        + ")");

        createTable("Reviews",
                "CREATE TABLE IF NOT EXISTS Reviews ("
                        + "review_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + "gig_id INTEGER NOT NULL, "
                        + "reviewer_id INTEGER NOT NULL, "
                        + "reviewee_id INTEGER NOT NULL, "
                        + "rating INTEGER NOT NULL CHECK (rating BETWEEN 1 AND 5), "
                        + "comment TEXT, "
                        + "date_submitted DATETIME DEFAULT (datetime('now', 'localtime')), "
                        + "UNIQUE (gig_id, reviewer_id, reviewee_id), "
                        + "FOREIGN KEY (gig_id) REFERENCES Gigs(gig_id), "
                        + "FOREIGN KEY (reviewer_id) REFERENCES Users(user_id), "
                        + "FOREIGN KEY (reviewee_id) REFERENCES Users(user_id)"
                        + ")");

        createTable("Payment_Disputes",
                "CREATE TABLE IF NOT EXISTS Payment_Disputes ("
                        + "dispute_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + "application_id INTEGER NOT NULL, "
                        + "filed_by INTEGER NOT NULL, "
                        + "reason TEXT NOT NULL, "
                        + "status TEXT NOT NULL DEFAULT 'Open', "
                        + "outcome TEXT, "
                        + "resolution TEXT, "
                        + "resolved_by INTEGER, "
                        + "date_filed DATETIME DEFAULT (datetime('now', 'localtime')), "
                        + "date_resolved DATETIME, "
                        + "FOREIGN KEY (application_id) REFERENCES Applications(application_id), "
                        + "FOREIGN KEY (filed_by) REFERENCES Users(user_id), "
                        + "FOREIGN KEY (resolved_by) REFERENCES Users(user_id)"
                        + ")");

        createTable("Rating_Appeals",
                "CREATE TABLE IF NOT EXISTS Rating_Appeals ("
                        + "appeal_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + "review_id INTEGER NOT NULL UNIQUE, "
                        + "student_id INTEGER NOT NULL, "
                        + "reason TEXT NOT NULL, "
                        + "original_rating INTEGER NOT NULL, "
                        + "new_rating INTEGER CHECK (new_rating BETWEEN 1 AND 5), "
                        + "status TEXT NOT NULL DEFAULT 'Open', "
                        + "resolution TEXT, "
                        + "resolved_by INTEGER, "
                        + "date_filed DATETIME DEFAULT (datetime('now', 'localtime')), "
                        + "date_resolved DATETIME, "
                        + "FOREIGN KEY (review_id) REFERENCES Reviews(review_id), "
                        + "FOREIGN KEY (student_id) REFERENCES Users(user_id), "
                        + "FOREIGN KEY (resolved_by) REFERENCES Users(user_id)"
                        + ")");

        createTable("activity_logs",
                "CREATE TABLE IF NOT EXISTS activity_logs ("
                        + "log_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + "user_id INTEGER NOT NULL, "
                        + "action_type TEXT NOT NULL, "
                        + "description TEXT NOT NULL, "
                        + "timestamp DATETIME DEFAULT (datetime('now', 'localtime')), "
                        + "FOREIGN KEY (user_id) REFERENCES Users(user_id)"
                        + ")");

        System.out.println(" -- Database tables verified");
    }

    private static void createTable(String name, String sql) {
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement()) {

            stmt.execute(sql);

        } catch (SQLException e) {
            System.err.println("Error creating " + name + " table: " + e.getMessage());
        }
    }
}