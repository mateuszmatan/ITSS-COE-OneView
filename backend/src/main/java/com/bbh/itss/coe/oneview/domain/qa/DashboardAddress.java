package com.bbh.itss.coe.oneview.domain.qa;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;
import lombok.NoArgsConstructor;

import java.util.regex.Pattern;

import static java.util.regex.Pattern.UNICODE_CHARACTER_CLASS;
import static lombok.AccessLevel.PRIVATE;

@NoArgsConstructor(access = PRIVATE)
final class DashboardAddress {

    static final int MAX = 1000;
    static final String MESSAGE =
            "must be an http:// or https:// address without spaces, double quotes, backslashes, $ or backticks";
    private static final Pattern VALID = Pattern.compile("^https?://[^\\s\\x{FEFF}$`\"\\\\]+$",
            UNICODE_CHARACTER_CLASS);

    static void check(ValidationProblems problems, String field, String address) {
        problems.fits(field, address, MAX);
        if (address != null && !VALID.matcher(address).matches()) {
            problems.add(field, MESSAGE);
        }
    }
}
