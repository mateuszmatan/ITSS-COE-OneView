package com.bbh.itss.coe.oneview.domain.agile;

import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.ASSESSMENT_REQUEST;
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.INVITATION;
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.REMINDER;
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.THRESHOLD_REACHED;
import static lombok.AccessLevel.PRIVATE;

@NoArgsConstructor(access = PRIVATE)
public final class AssessmentMessages {

    public static final String SURVEY = "Agile maturity self-assessment - ";
    public static final String LINK = "\n\nYour personal survey link:\n";
    public static final String PERSONAL_LINK = "[personal link, sent only to the participant]";
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    public static String team(String teamName, String productName) {
        return teamName == null ? productName : teamName;
    }

    public static String day(LocalDate day) {
        return DAY.format(day);
    }

    public static NotificationMessage request(String team, String product, String requestedBy, String note,
                                              List<String> to) {
        String text = "Hi,\n\n" + requestedBy + " requested an Agile maturity self-assessment of " + product
                + (team.equals(product) ? "" : " (team " + team + ")") + "."
                + (note == null ? "" : "\n\nNote: " + note)
                + "\n\nOpen the product in Agile COE and choose \"Start assessment\" to invite the team.";
        return new NotificationMessage(ASSESSMENT_REQUEST, to, List.of(), "Assessment request: " + SURVEY + team,
                text);
    }

    public static NotificationMessage invitation(String team, String message, String link, LocalDate dueOn,
                                                 String to) {
        String due = dueOn == null ? "" : "\n\nPlease complete the survey by " + day(dueOn) + ".";
        return new NotificationMessage(INVITATION, List.of(to), List.of(), "Invitation: " + SURVEY + team,
                message + LINK + link + due, message + LINK + PERSONAL_LINK + due);
    }

    public static NotificationMessage reminder(String team, LocalDate dueOn, String link, String to) {
        String text = "Hi,\n\nThis is a friendly reminder to complete the Agile maturity self-assessment for team "
                + team + (dueOn == null ? "" : " by " + day(dueOn))
                + ". It's anonymous and your input really matters." + LINK;
        return new NotificationMessage(REMINDER, List.of(to), List.of(), "Reminder: " + SURVEY + team, text + link,
                text + PERSONAL_LINK);
    }

    public static NotificationMessage thresholdReached(String team, Participation participation,
                                                       int thresholdPercent, String to) {
        String rate = MaturityScale.share(participation.share());
        String text = "Good news! " + participation.responded() + " of " + participation.invited()
                + " invited people (" + rate + ") completed the survey - the required " + thresholdPercent
                + "% threshold has been reached.\n\nOpen the product in Agile COE and choose \"Request report\" to "
                + "send the results to the agile coaches.";
        return new NotificationMessage(THRESHOLD_REACHED, List.of(to), List.of(),
                team + ": " + rate + " of invited people completed the Agile maturity survey", text);
    }
}
