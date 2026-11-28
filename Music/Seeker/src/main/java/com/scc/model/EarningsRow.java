package com.scc.model;

/** A student's totals over completed jobs. avg_rating is -1 when the student has no ratings. */
public record EarningsRow(int student_id, String student_name, String course_year, int jobs,
                          double earned, double avg_rating, int rating_count) {
}