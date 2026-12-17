package com.bbh.itss.coe.oneview.domain.agile;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AgilePermission {

    VIEW_EXECUTIVE_DASHBOARD("View executive dashboard",
            "Open the Agile maturity overview of all departments the role covers."),
    VIEW_DEPARTMENT_DASHBOARD("View department dashboard",
            "Open the dashboard of a department with the assessments of its products."),
    VIEW_PRODUCT("View product", "Open the assessment page of a product."),
    VIEW_RESULTS("View results", "See the aggregated maturity results of an assessment."),
    VIEW_REPORTS("View reports", "See and download the final reports of an assessment."),
    REQUEST_ASSESSMENT("Request assessment", "Ask for an assessment of a product."),
    START_ASSESSMENT("Start assessment", "Start an assessment and open its questionnaire for responses."),
    MANAGE_PARTICIPANTS("Manage participants", "Invite people to an assessment and take an invitation back."),
    SEND_REMINDERS("Send reminders", "Remind the invited people who have not responded yet."),
    REQUEST_REPORT("Request report",
            "Ask the agile coaches for the report once the participation threshold is reached."),
    REVIEW_ASSESSMENT("Review assessment",
            "Review an assessment as an agile coach, read the comments and upload the final report."),
    MANAGE_METRICS("Manage metrics", "Record which agile metrics a product uses and what they measure."),
    CONFIGURE("Configure Agile COE",
            "Change the settings, the questionnaire, the teams, the departments, the roles and the permissions.");

    private final String label;
    private final String description;
}
