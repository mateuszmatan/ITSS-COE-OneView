package com.bbh.itss.coe.oneview.domain.agile;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static com.bbh.itss.coe.oneview.domain.agile.AgreementQuestion.ORGANIZATION_RESULTS;
import static com.bbh.itss.coe.oneview.domain.agile.AgreementQuestion.SHARE_DETAILS;
import static com.bbh.itss.coe.oneview.domain.agile.AgreementQuestion.TEAM_RESULTS;
import static org.apache.commons.collections4.ListUtils.emptyIfNull;
import static org.apache.commons.collections4.MapUtils.emptyIfNull;
import static org.apache.commons.lang3.StringUtils.trimToNull;

public record QuestionnaireSubmission(List<String> roles, String organization,
                                      Map<AgreementQuestion, Agreement> agreements, String contact,
                                      Integer satisfaction, String supportNeeds, List<Answer> answers,
                                      List<Comment> comments) {

    public static final int MAX_ORGANIZATION = 200;
    public static final int MAX_CONTACT = 320;
    public static final int MAX_TEXT = 4000;
    public static final String CHOOSE_ROLE = "choose at least one role";
    public static final String UNKNOWN_ROLE = "choose one of the roles of the questionnaire";
    public static final String CHOOSE_AGREEMENT = "choose Yes, No or Not sure";
    public static final String CHOOSE_SATISFACTION = "choose a value from 1 to 5";
    public static final String ANSWER = "answer the question";
    public static final String CHOOSE_LEVEL = "choose a level from 0 to 4 or I don't know";
    public static final String UNANSWERED = "answer the question or choose I don't know";
    public static final String NOT_ASKED = "is not a question of this questionnaire";
    public static final String TWICE = "is answered more than once";
    public static final String NO_QUESTION = "name the question of every answer";
    public static final String NOT_A_CATEGORY = "is not a category of this questionnaire";
    public static final String COMMENTED_TWICE = "is commented more than once";
    public static final String NO_CATEGORY = "name the category of every comment";
    private static final int LOWEST_SATISFACTION = 1;
    private static final int HIGHEST_SATISFACTION = 5;

    public QuestionnaireSubmission {
        roles = emptyIfNull(roles).stream().filter(Objects::nonNull).map(String::trim).distinct().toList();
        organization = trimToNull(organization);
        agreements = Map.copyOf(emptyIfNull(agreements).entrySet().stream()
                .filter(entry -> entry.getKey() != null && entry.getValue() != null)
                .collect(LinkedHashMap::new, (map, entry) -> map.put(entry.getKey(), entry.getValue()), Map::putAll));
        contact = trimToNull(contact);
        supportNeeds = trimToNull(supportNeeds);
        answers = List.copyOf(emptyIfNull(answers).stream().filter(Objects::nonNull).toList());
        comments = List.copyOf(emptyIfNull(comments).stream().filter(Objects::nonNull).toList());
    }

    public AnonymousResponse validated(long id, long assessmentId, Questionnaire questionnaire) {
        ValidationProblems problems = new ValidationProblems();
        if (roles.isEmpty()) {
            problems.add("roles", CHOOSE_ROLE);
        }
        for (int i = 0; i < roles.size(); i++) {
            if (!AgileReference.RESPONDENT_ROLES.contains(roles.get(i))) {
                problems.add("roles[" + i + "]", UNKNOWN_ROLE);
            }
        }
        problems.fits("organization", organization, MAX_ORGANIZATION);
        for (AgreementQuestion question : AgreementQuestion.values()) {
            problems.require("agreements." + question.name(), agreements.get(question), CHOOSE_AGREEMENT);
        }
        problems.fits("contact", contact, MAX_CONTACT);
        if (satisfaction == null || satisfaction < LOWEST_SATISFACTION || satisfaction > HIGHEST_SATISFACTION) {
            problems.add("satisfaction", CHOOSE_SATISFACTION);
        }
        problems.require("supportNeeds", supportNeeds, ANSWER).fits("supportNeeds", supportNeeds, MAX_TEXT);
        List<ResponseAnswer> answered = answers(problems, questionnaire.active());
        List<ResponseComment> commented = comments(problems, questionnaire.active());
        problems.throwIfAny();
        return new AnonymousResponse(id, assessmentId, roles, organization, agreements.get(TEAM_RESULTS),
                agreements.get(ORGANIZATION_RESULTS), agreements.get(SHARE_DETAILS), contact, satisfaction,
                supportNeeds, answered, commented);
    }

    private List<ResponseAnswer> answers(ValidationProblems problems, Questionnaire asked) {
        Set<Long> questions = new HashSet<>(asked.questions().stream().map(AgileQuestion::id).toList());
        Map<Long, ResponseAnswer> given = new LinkedHashMap<>();
        Set<Long> twice = new HashSet<>();
        answers.forEach(answer -> {
            if (answer.questionId() == null) {
                problems.add("answers", NO_QUESTION);
            } else if (!questions.contains(answer.questionId())) {
                problems.add(answerField(answer.questionId()), NOT_ASKED);
            } else if (given.containsKey(answer.questionId())) {
                if (twice.add(answer.questionId())) {
                    problems.add(answerField(answer.questionId()), TWICE);
                }
            } else if (answer.level() != null
                    && (answer.level() < 0 || answer.level() >= AgileQuestion.LEVELS)) {
                problems.add(answerField(answer.questionId()), CHOOSE_LEVEL);
                given.put(answer.questionId(), ResponseAnswer.dontKnow(answer.questionId()));
            } else {
                given.put(answer.questionId(), new ResponseAnswer(answer.questionId(), answer.level()));
            }
        });
        List<ResponseAnswer> answered = new ArrayList<>();
        asked.questions().forEach(question -> {
            if (given.containsKey(question.id())) {
                answered.add(given.get(question.id()));
            } else {
                problems.add(answerField(question.id()), UNANSWERED);
            }
        });
        return answered;
    }

    private List<ResponseComment> comments(ValidationProblems problems, Questionnaire asked) {
        Set<Long> categories = new HashSet<>(asked.categories().stream()
                .map(entry -> entry.category().id()).toList());
        Map<Long, ResponseComment> given = new LinkedHashMap<>();
        Set<Long> twice = new HashSet<>();
        comments.forEach(comment -> {
            String text = trimToNull(comment.text());
            if (text == null) {
                return;
            }
            if (comment.categoryId() == null) {
                problems.add("comments", NO_CATEGORY);
            } else if (!categories.contains(comment.categoryId())) {
                problems.add(commentField(comment.categoryId()), NOT_A_CATEGORY);
            } else if (given.containsKey(comment.categoryId())) {
                if (twice.add(comment.categoryId())) {
                    problems.add(commentField(comment.categoryId()), COMMENTED_TWICE);
                }
            } else {
                problems.fits(commentField(comment.categoryId()), text, MAX_TEXT);
                given.put(comment.categoryId(), new ResponseComment(comment.categoryId(), text));
            }
        });
        return List.copyOf(given.values());
    }

    private static String answerField(long questionId) {
        return "answers[" + questionId + "]";
    }

    private static String commentField(long categoryId) {
        return "comments[" + categoryId + "]";
    }

    public record Answer(Long questionId, Integer level) {
    }

    public record Comment(Long categoryId, String text) {
    }
}
