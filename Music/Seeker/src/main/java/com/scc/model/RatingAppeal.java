package com.scc.model;

/** A student's appeal against a rating they received. new_rating is 0 unless the appeal was granted. */
public record RatingAppeal(int appeal_id, int review_id, String gig_title, int student_id,
                           String student_name, String employer_name, int original_rating,
                           String review_comment, String reason, String status, int new_rating,
                           String resolution, String date_filed, String date_resolved) {
}