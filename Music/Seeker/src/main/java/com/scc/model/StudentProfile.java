package com.scc.model;

public record StudentProfile(int profile_id, int user_id, String course_year, String skills,
                             String availability, String bio) {
}
