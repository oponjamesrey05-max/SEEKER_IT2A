package com.scc.model;

/** One active student in the placement report. "Placed" means at least one accepted job. */
public record PlacementRow(int student_id, String student_name, String course_year, String verification,
                           int applied, int placed, int completed) {
}