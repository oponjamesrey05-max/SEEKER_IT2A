package com.scc.model;

/** An application as the student who sent it sees it, with the gig and employer details joined in. */
public record MyApplication(int application_id, int gig_id, String gig_title, String employer_name,
                            double pay_amount, String deadline, String date_applied,
                            String status, String message) {
}