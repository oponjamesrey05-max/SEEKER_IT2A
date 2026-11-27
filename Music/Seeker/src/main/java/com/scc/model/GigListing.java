package com.scc.model;

/** A gig as a student sees it: only the fields they need, plus the employer's name. */
public record GigListing(int gig_id, String title, String category, String description,
                         double pay_amount, String deadline, String employer_name) {
}
