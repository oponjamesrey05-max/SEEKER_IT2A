package com.scc.model;

/**
 * One student as the Liaison sees them in the verification screens.
 * status is "Not Reviewed", "Verified" or "Rejected".
 */
public record VerificationEntry(int student_id, String student_name, String email, String course_year,
                                String status, String remarks, String verified_by, String date_verified) {
}
