package com.bbh.itss.coe.oneview.domain.agile;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;
import lombok.NoArgsConstructor;

import java.util.List;

import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.DELIVERY_TEST;
import static lombok.AccessLevel.PRIVATE;
import static org.apache.commons.lang3.StringUtils.trimToNull;

@NoArgsConstructor(access = PRIVATE)
public final class DeliveryTest {

    public static final String SUBJECT = "Delivery test of Agile COE";
    public static final String CHOOSE_RECIPIENT = "enter the e-mail address that receives the test message";

    public static NotificationMessage message(String recipient, String sentBy) {
        String to = trimToNull(recipient);
        ValidationProblems problems = new ValidationProblems();
        if (to == null) {
            problems.add("recipient", CHOOSE_RECIPIENT);
        } else {
            EmailAddress.check(problems, "recipient", to);
        }
        problems.throwIfAny();
        String address = EmailAddress.normalised(to);
        return new NotificationMessage(DELIVERY_TEST, List.of(address), List.of(), SUBJECT,
                "Hi,\n\nthis is a test message of Agile COE in ITSS COE OneView, sent by " + sentBy + ". It shows "
                        + "that notifications of Agile COE reach " + address + ".\n\nNo action is needed.");
    }
}
