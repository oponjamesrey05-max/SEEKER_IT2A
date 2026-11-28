package com.scc.model;

/** One completed job, for the earnings CSV. rating is 0 when the employer has not rated it. */
public record EarningsDetail(int student_id, String student_name, String course_year, String gig_title,
                             String category, String employer_name, double pay_amount,
                             String date_completed, int rating) {
}