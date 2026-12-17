package com.bbh.itss.coe.oneview.domain.agile;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static java.util.Locale.ROOT;
import static org.apache.commons.collections4.ListUtils.emptyIfNull;
import static org.apache.commons.lang3.StringUtils.isBlank;
import static org.apache.commons.lang3.StringUtils.isNotBlank;
import static org.apache.commons.lang3.StringUtils.trimToNull;

public record Invitee(String email, String name) {

    public static final int MAX_NAME = 200;
    public static final String MISSING = "enter the e-mail address of the person";
    public static final String NOT_AN_ADDRESS = " is not an e-mail address such as name@bbh.com";
    private static final Pattern ADDRESS = Pattern.compile("[A-Za-z0-9._%+'-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern SEPARATORS = Pattern.compile("[\\n;,]+");
    private static final Pattern QUOTES = Pattern.compile("[<>\"]");

    public Invitee {
        email = EmailAddress.normalised(email);
        name = trimToNull(name);
    }

    public static List<Invitee> parse(ValidationProblems problems, String field, List<Person> given) {
        List<Invitee> parsed = new ArrayList<>();
        List<Person> people = emptyIfNull(given);
        for (int i = 0; i < people.size(); i++) {
            Person person = people.get(i);
            ValidationProblems at = problems.at(field + "[" + i + "]");
            if (person == null || isBlank(person.email())) {
                at.add("email", MISSING);
                continue;
            }
            List<String> parts = Arrays.stream(SEPARATORS.split(person.email())).filter(part -> !part.isBlank())
                    .map(String::trim).toList();
            parts.forEach(part -> parse(at, part, parts.size() == 1 ? person.name() : null, parsed));
        }
        return parsed;
    }

    private static void parse(ValidationProblems at, String part, String givenName, List<Invitee> parsed) {
        Matcher address = ADDRESS.matcher(part);
        if (!address.find() || address.group().length() > EmailAddress.MAX) {
            at.add("email", part + NOT_AN_ADDRESS);
            return;
        }
        String name = isNotBlank(givenName) ? givenName
                : QUOTES.matcher(part.replace(address.group(), "")).replaceAll("");
        Invitee invitee = new Invitee(address.group().toLowerCase(ROOT), name);
        at.fits("name", invitee.name(), MAX_NAME);
        parsed.add(invitee);
    }
}
