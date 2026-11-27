package com.scc.model;

/** One completed job in a student's work history. */
public record WorkEntry(String gig_title, String employer_name, double pay_amount, String date_completed) {
}