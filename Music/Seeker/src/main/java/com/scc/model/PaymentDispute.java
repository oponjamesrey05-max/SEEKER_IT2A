package com.scc.model;

/** A payment dispute on one application, with the gig, people and filer's details already joined in. */
public record PaymentDispute(int dispute_id, int application_id, String gig_title, String student_name,
                             String employer_name, double pay_amount, String application_status,
                             int filed_by, String filed_by_name, String filed_by_role, String reason,
                             String status, String outcome, String resolution,
                             String date_filed, String date_resolved) {
}