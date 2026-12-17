package com.bbh.itss.coe.oneview.domain.agile;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;
import lombok.NoArgsConstructor;

import java.util.regex.Pattern;

import static java.util.Locale.ROOT;
import static lombok.AccessLevel.PRIVATE;
import static org.apache.commons.lang3.StringUtils.lowerCase;
import static org.apache.commons.lang3.StringUtils.trimToNull;

@NoArgsConstructor(access = PRIVATE)
public final class EmailAddress {

    public static final int MAX = 320;
    public static final String MESSAGE = "must be an e-mail address such as name@bbh.com";
    private static final Pattern VALID = Pattern.compile("^[A-Za-z0-9._%+'-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    public static String normalised(String address) {
        return lowerCase(trimToNull(address), ROOT);
    }

    public static boolean valid(String address) {
        return address != null && address.length() <= MAX && VALID.matcher(address).matches();
    }

    public static boolean same(String address, String other) {
        return address != null && address.equalsIgnoreCase(other);
    }

    public static void check(ValidationProblems problems, String field, String address) {
        problems.fits(field, address, MAX);
        if (address != null && !VALID.matcher(address).matches()) {
            problems.add(field, MESSAGE);
        }
    }
}
