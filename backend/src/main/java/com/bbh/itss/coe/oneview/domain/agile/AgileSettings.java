package com.bbh.itss.coe.oneview.domain.agile;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import java.util.Objects;
import java.util.regex.Pattern;

import static com.bbh.itss.coe.oneview.domain.shared.Failures.staleVersion;
import static java.util.regex.Pattern.UNICODE_CHARACTER_CLASS;
import static org.apache.commons.lang3.ObjectUtils.getIfNull;
import static org.apache.commons.lang3.StringUtils.stripEnd;
import static org.apache.commons.lang3.StringUtils.trimToNull;

public record AgileSettings(int participationThreshold, int validityMonths, int reminderAfterDays, int responseDays,
                            String coachEmail, String portalUrl, String invitationText, Long version) {

    public static final int MAX_THRESHOLD = 100;
    public static final int MAX_VALIDITY_MONTHS = 60;
    public static final int MAX_REMINDER_DAYS = 90;
    public static final int MAX_RESPONSE_DAYS = 180;
    public static final int MAX_URL = 1000;
    public static final int MAX_INVITATION_TEXT = 4000;
    public static final boolean VALIDITY_CONFIRMED = false;
    public static final String PORTAL_URL_MESSAGE =
            "must be an http:// or https:// address without spaces, double quotes, backslashes, $ or backticks";
    public static final String DEFAULT_COACH_EMAIL = "agilecoreteam@bbh.com";
    public static final String DEFAULT_INVITATION_TEXT = "Hi,\n\nAgile Core Team invites you to participate in the "
            + "Agile maturity self-assessment of our team. It's a crucial step in understanding our current strengths "
            + "and identifying areas for further improvement - a great opportunity to directly influence the future of "
            + "our agile journey.\n\nThe survey is anonymous. Estimated time: 60 minutes. Please choose 'I don't know' "
            + "only if you really can't choose any other option.\n\nThank you!";
    public static final AgileSettings INITIAL = new AgileSettings(70, 6, 7, 14, DEFAULT_COACH_EMAIL, null,
            DEFAULT_INVITATION_TEXT, null);
    private static final Pattern URL = Pattern.compile("^https?://[^\\s\\x{FEFF}$`\"\\\\]+$", UNICODE_CHARACTER_CLASS);

    public AgileSettings {
        coachEmail = trimToNull(coachEmail);
        portalUrl = trimToNull(stripEnd(trimToNull(portalUrl), "/"));
        invitationText = getIfNull(trimToNull(invitationText), DEFAULT_INVITATION_TEXT);
    }

    public AgileSettings change(Long expectedVersion, Change changed) {
        if (!Objects.equals(expectedVersion, version)) {
            throw staleVersion();
        }
        ValidationProblems problems = new ValidationProblems();
        int threshold = within(problems, "participationThreshold", changed.participationThreshold(), MAX_THRESHOLD);
        int validity = within(problems, "validityMonths", changed.validityMonths(), MAX_VALIDITY_MONTHS);
        int reminder = within(problems, "reminderAfterDays", changed.reminderAfterDays(), MAX_REMINDER_DAYS);
        int response = within(problems, "responseDays", changed.responseDays(), MAX_RESPONSE_DAYS);
        AgileSettings next = new AgileSettings(threshold, validity, reminder, response, changed.coachEmail(),
                changed.portalUrl(), changed.invitationText(), version);
        EmailAddress.check(problems, "coachEmail", next.coachEmail());
        problems.fits("portalUrl", next.portalUrl(), MAX_URL);
        if (next.portalUrl() != null && !URL.matcher(next.portalUrl()).matches()) {
            problems.add("portalUrl", PORTAL_URL_MESSAGE);
        }
        problems.fits("invitationText", next.invitationText(), MAX_INVITATION_TEXT);
        problems.throwIfAny();
        return next;
    }

    public boolean validityConfirmed() {
        return VALIDITY_CONFIRMED;
    }

    public String questionnaireLink(String token) {
        return getIfNull(portalUrl, "") + "/agile/questionnaire/" + token;
    }

    private static int within(ValidationProblems problems, String field, Integer value, int max) {
        if (value == null || value < 1 || value > max) {
            problems.add(field, "must be between 1 and " + max);
            return 1;
        }
        return value;
    }

    public record Change(Integer participationThreshold, Integer validityMonths, Integer reminderAfterDays,
                         Integer responseDays, String coachEmail, String portalUrl, String invitationText) {
    }
}
