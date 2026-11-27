package com.scc.model;

/** One student's application to one gig, with the gig title and student details already joined in. */
public record Application(int application_id, int gig_id, String gig_title, int student_id,
                          String student_name, String course_year, String date_applied,
                          String status, String message) {
}
