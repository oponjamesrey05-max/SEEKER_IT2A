package com.scc.model;

public record Review(int review_id, int gig_id, String gig_title, int reviewer_id, String reviewer_name,
                     int reviewee_id, int rating, String comment, String date_submitted) {
}