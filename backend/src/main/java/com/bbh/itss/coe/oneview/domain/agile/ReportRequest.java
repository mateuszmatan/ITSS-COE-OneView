package com.bbh.itss.coe.oneview.domain.agile;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import java.util.List;
import java.util.regex.Pattern;

import static org.apache.commons.collections4.ListUtils.emptyIfNull;
import static org.apache.commons.lang3.StringUtils.trimToNull;

public record ReportRequest(String recipient, List<String> copyTo, String subject, String note) {

    public static final int MAX_SUBJECT = AgileNotification.MAX_SUBJECT;
    public static final int MAX_NOTE = MaturityAssessment.MAX_NOTE;
    public static final String CHOOSE_RECIPIENT = "enter the e-mail address of the agile coaches";
    private static final Pattern SEPARATORS = Pattern.compile("[\\s;,]+");

    public ReportRequest {
        recipient = EmailAddress.normalised(recipient);
        copyTo = emptyIfNull(copyTo).stream().map(EmailAddress::normalised).distinct().toList();
        subject = trimToNull(subject);
        note = trimToNull(note);
    }

    public static ReportRequest of(String recipient, String copyTo, String subject, String note) {
        ValidationProblems problems = new ValidationProblems();
        String to = trimToNull(recipient);
        if (to == null) {
            problems.add("recipient", CHOOSE_RECIPIENT);
        } else {
            EmailAddress.check(problems, "recipient", to);
        }
        List<String> copies = copyTo == null ? List.of()
                : SEPARATORS.splitAsStream(copyTo).filter(address -> !address.isBlank()).toList();
        copies.stream().filter(address -> !EmailAddress.valid(address))
                .forEach(address -> problems.add("copyTo", address + Invitee.NOT_AN_ADDRESS));
        problems.fits("copyTo", String.join(AgileNotification.SEPARATOR, copies), AgileNotification.MAX_RECIPIENTS)
                .fits("subject", subject, MAX_SUBJECT).fits("note", note, MAX_NOTE).throwIfAny();
        return new ReportRequest(to, copies, subject, note);
    }

    public List<String> to() {
        return List.of(recipient);
    }
}
