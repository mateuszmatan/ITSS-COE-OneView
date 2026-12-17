package com.bbh.itss.coe.oneview.domain.agile;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.IntStream;

import static com.bbh.itss.coe.oneview.domain.agile.QuestionScore.UNKNOWN;
import static java.util.Comparator.comparingInt;
import static java.util.stream.Collectors.toMap;

public record MaturityScore(int responses, List<CategoryScore> categories, Double overall, String overallLabel,
                            Double lowestCategory, Double highestCategory, Double satisfaction,
                            List<Integer> satisfactionDistribution, List<SupportTopicCount> supportTopics,
                            List<String> supportTexts, List<ScoredComment> comments, List<LabelCount> distribution,
                            UnknownAnswers unknown) {

    public static final String GENERAL = "General";
    private static final int LOWEST_SATISFACTION = 1;
    private static final int HIGHEST_SATISFACTION = 5;
    private static final Comparator<String> BY_TEXT = String.CASE_INSENSITIVE_ORDER
            .thenComparing(Comparator.naturalOrder());

    public MaturityScore {
        categories = List.copyOf(categories);
        satisfactionDistribution = List.copyOf(satisfactionDistribution);
        supportTopics = List.copyOf(supportTopics);
        supportTexts = List.copyOf(supportTexts);
        comments = List.copyOf(comments);
        distribution = List.copyOf(distribution);
    }

    public static MaturityScore of(Questionnaire questionnaire, Collection<ScoredResponse> responses) {
        return asked(questionnaire.active(), responses);
    }

    public static MaturityScore asked(Questionnaire questionnaire, Collection<ScoredResponse> responses) {
        List<QuestionnaireCategory> asked = questionnaire.categories();
        Map<Long, int[]> counts = counts(responses);
        List<CategoryScore> categories = asked.stream()
                .map(entry -> CategoryScore.of(entry.category(), entry.questions().stream()
                        .map(question -> QuestionScore.of(question,
                                counts.getOrDefault(question.id(), new int[UNKNOWN + 1])))
                        .toList()))
                .toList();
        List<Double> averages = categories.stream().map(CategoryScore::average).filter(Objects::nonNull).toList();
        Double overall = MaturityScale.mean(averages);
        List<Integer> satisfied = responses.stream().map(ScoredResponse::satisfaction)
                .filter(value -> value != null && value >= LOWEST_SATISFACTION && value <= HIGHEST_SATISFACTION)
                .toList();
        List<QuestionScore> questions = categories.stream().flatMap(category -> category.questions().stream())
                .toList();
        return new MaturityScore(responses.size(), categories, overall, MaturityScale.categoryLabel(overall),
                averages.stream().min(Double::compare).orElse(null),
                averages.stream().max(Double::compare).orElse(null),
                MaturityScale.mean(satisfied.stream().map(Integer::doubleValue).toList()),
                IntStream.rangeClosed(LOWEST_SATISFACTION, HIGHEST_SATISFACTION)
                        .map(value -> (int) satisfied.stream().filter(given -> given == value).count())
                        .boxed().toList(),
                supportTopics(responses),
                responses.stream().map(response -> SupportNeeds.trimmed(response.supportNeeds()))
                        .filter(text -> !SupportNeeds.none(text)).sorted(BY_TEXT).toList(),
                comments(asked, responses), distribution(questions), unknown(questions));
    }

    public MaturityScore recorded(AssessmentSnapshot snapshot) {
        if (snapshot == null) {
            return this;
        }
        Map<Long, CategorySnapshot> stored = snapshot.categories().stream()
                .collect(toMap(CategorySnapshot::categoryId, category -> category, (first, second) -> first));
        List<CategoryScore> recorded = categories.stream()
                .map(category -> {
                    CategorySnapshot saved = stored.get(category.category().id());
                    return saved == null ? category : new CategoryScore(category.category(), category.questions(),
                            saved.average(), MaturityScale.categoryLabel(saved.average()), saved.unknownShare());
                })
                .toList();
        List<Double> averages = recorded.stream().map(CategoryScore::average).filter(Objects::nonNull).toList();
        return new MaturityScore(snapshot.responses(), recorded, snapshot.overall(),
                MaturityScale.categoryLabel(snapshot.overall()), averages.stream().min(Double::compare).orElse(null),
                averages.stream().max(Double::compare).orElse(null), snapshot.satisfaction(),
                satisfactionDistribution, supportTopics, supportTexts, comments, distribution, unknown);
    }

    public List<QuestionScore> questions() {
        return categories.stream().flatMap(category -> category.questions().stream()).toList();
    }

    public int satisfactionAnswers() {
        return satisfactionDistribution.stream().mapToInt(Integer::intValue).sum();
    }

    private static Map<Long, int[]> counts(Collection<ScoredResponse> responses) {
        Map<Long, int[]> counts = new HashMap<>();
        responses.forEach(response -> response.answers().forEach(answer -> {
            int[] ofQuestion = counts.computeIfAbsent(answer.questionId(), id -> new int[UNKNOWN + 1]);
            if (!answer.known()) {
                ofQuestion[UNKNOWN]++;
            } else if (answer.level() >= 0 && answer.level() < UNKNOWN) {
                ofQuestion[answer.level()]++;
            }
        }));
        return counts;
    }

    private static List<SupportTopicCount> supportTopics(Collection<ScoredResponse> responses) {
        Map<String, List<String>> texts = new LinkedHashMap<>();
        Map<String, Integer> counted = new HashMap<>();
        responses.forEach(response -> {
            String text = SupportNeeds.trimmed(response.supportNeeds());
            SupportNeeds.topics(text).forEach(topic -> {
                counted.merge(topic, 1, Integer::sum);
                List<String> ofTopic = texts.computeIfAbsent(topic, name -> new ArrayList<>());
                if (!SupportNeeds.NONE.equals(topic)) {
                    ofTopic.add(text);
                }
            });
        });
        return texts.entrySet().stream()
                .map(topic -> new SupportTopicCount(topic.getKey(), counted.get(topic.getKey()),
                        (double) counted.get(topic.getKey()) / responses.size(),
                        topic.getValue().stream().sorted(BY_TEXT).toList()))
                .sorted(comparingInt(SupportTopicCount::count).reversed())
                .toList();
    }

    private static List<ScoredComment> comments(List<QuestionnaireCategory> asked,
                                                Collection<ScoredResponse> responses) {
        Map<Long, Integer> order = IntStream.range(0, asked.size()).boxed()
                .collect(toMap(index -> asked.get(index).category().id(), index -> index));
        Map<Long, String> names = asked.stream().map(QuestionnaireCategory::category)
                .collect(toMap(AgileCategory::id, AgileCategory::name));
        Comparator<ResponseComment> byCategory = comparingInt(comment -> order.getOrDefault(comment.categoryId(),
                asked.size()));
        return responses.stream()
                .flatMap(response -> response.comments().stream())
                .map(comment -> new ResponseComment(comment.categoryId(), SupportNeeds.trimmed(comment.text())))
                .filter(comment -> !comment.text().isEmpty())
                .sorted(byCategory.thenComparing(ResponseComment::text, BY_TEXT))
                .map(comment -> new ScoredComment(names.getOrDefault(comment.categoryId(), GENERAL), comment.text()))
                .toList();
    }

    private static List<LabelCount> distribution(List<QuestionScore> questions) {
        return AgileReference.LEVELS.stream()
                .map(level -> new LabelCount(level.level(), level.label(), (int) questions.stream()
                        .filter(question -> level.label().equals(question.label())).count()))
                .toList();
    }

    private static UnknownAnswers unknown(List<QuestionScore> questions) {
        int unknown = questions.stream().mapToInt(QuestionScore::unknownAnswers).sum();
        int total = questions.stream().mapToInt(QuestionScore::answers).sum();
        return new UnknownAnswers(unknown, total, total == 0 ? 0 : (double) unknown / total);
    }
}
