package com.scc.model;

public record Gig(int gig_id, int employer_id, String title, String category, String description,
                  double pay_amount, String deadline, String status, String date_posted) {
}
