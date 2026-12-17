package com.bbh.itss.coe.oneview.domain.agile;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.UnaryOperator;

import static java.util.function.Function.identity;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toSet;

public record Questionnaire(List<QuestionnaireCategory> categories) {

    public Questionnaire {
        categories = List.copyOf(categories);
    }

    public static Questionnaire of(Collection<AgileCategory> categories, Collection<AgileQuestion> questions) {
        Map<Long, List<AgileQuestion>> byCategory = questions.stream().collect(groupingBy(AgileQuestion::categoryId));
        return new Questionnaire(categories.stream()
                .sorted(AgileCategory.BY_POSITION)
                .map(category -> new QuestionnaireCategory(category,
                        byCategory.getOrDefault(category.id(), List.of()).stream()
                                .sorted(AgileQuestion.BY_POSITION)
                                .toList()))
                .toList());
    }

    public Questionnaire active() {
        return new Questionnaire(categories.stream()
                .filter(entry -> entry.category().active())
                .map(entry -> new QuestionnaireCategory(entry.category(),
                        entry.questions().stream().filter(AgileQuestion::active).toList()))
                .toList());
    }

    public Questionnaire takenWith(AssessmentSnapshot snapshot, Collection<ScoredResponse> responses) {
        Set<Long> recorded = snapshot.categories().stream().map(CategorySnapshot::categoryId).collect(toSet());
        Set<Long> answered = responses.stream().flatMap(response -> response.answers().stream())
                .map(ResponseAnswer::questionId).collect(toSet());
        return new Questionnaire(categories.stream()
                .filter(entry -> recorded.contains(entry.category().id()))
                .map(entry -> new QuestionnaireCategory(entry.category(),
                        entry.questions().stream().filter(question -> answered.contains(question.id())).toList()))
                .toList());
    }

    public Questionnaire forDepartment(Long departmentId, Collection<QuestionVariant> variants) {
        Map<Long, QuestionVariant> wording = variants.stream()
                .filter(variant -> Objects.equals(variant.departmentId(), departmentId))
                .collect(toMap(QuestionVariant::questionId, identity()));
        UnaryOperator<AgileQuestion> worded = question -> wording.containsKey(question.id())
                ? question.worded(wording.get(question.id())) : question;
        return new Questionnaire(categories.stream()
                .map(entry -> new QuestionnaireCategory(entry.category(),
                        entry.questions().stream().map(worded).toList()))
                .toList());
    }

    public List<AgileQuestion> questions() {
        return categories.stream().flatMap(entry -> entry.questions().stream()).toList();
    }
}
