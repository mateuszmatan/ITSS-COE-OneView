package com.bbh.itss.coe.oneview.domain.agile;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import static java.util.Comparator.comparingDouble;
import static java.util.Locale.ROOT;
import static java.util.stream.Collectors.joining;
import static org.apache.commons.lang3.ObjectUtils.getIfNull;

public record MaturityAnalysis(MaturityLevel level, String overview, String satisfaction, String support,
                               String strengths, String uncertainty, List<String> lowHanging,
                               List<String> highestNeeds, List<String> strengthList, List<String> gapList,
                               List<String> recommendations, List<String> leadershipAsks,
                               List<Challenge> challenges) {

    public static final String VALUE_DELIVERY_ADVICE = "As there is lack of knowledge about value delivery tracking, "
            + "meet with Product Management to learn about customer satisfaction trends and business value "
            + "measurement.";
    private static final double MATURING_FROM = 2.6;
    private static final double TOO_UNKNOWN_FOR_A_STRENGTH = 0.3;
    public static final double UNCERTAIN_QUESTION = 0.25;
    public static final double UNCERTAIN_PERCENT = MaturityScale.percent(UNCERTAIN_QUESTION);
    private static final double UNCERTAIN_CATEGORY = 0.2;
    private static final double MANY_DISSATISFIED = 0.25;
    private static final double SATISFIED_FROM = 4;
    private static final int STRENGTHS = 3;
    private static final int GAPS = 3;
    private static final int LOW_HANGING = 2;
    private static final int UNCERTAIN_QUESTIONS = 5;
    private static final int NEEDS = 4;
    private static final int LEADERSHIP_ASKS = 5;
    private static final int RECOMMENDATIONS = 7;
    private static final int SUPPORT_TOPICS = 4;
    private static final int CHALLENGES = 3;
    private static final int WEAKEST_OF_CATEGORY = 2;
    private static final int DISSATISFIED_VALUES = 2;
    private static final Comparator<QuestionScore> WEAKEST_FIRST = comparingDouble(QuestionScore::average);
    private static final Comparator<CategoryScore> LOWEST_FIRST = comparingDouble(CategoryScore::average);

    public MaturityAnalysis {
        lowHanging = List.copyOf(lowHanging);
        highestNeeds = List.copyOf(highestNeeds);
        strengthList = List.copyOf(strengthList);
        gapList = List.copyOf(gapList);
        recommendations = List.copyOf(recommendations);
        leadershipAsks = List.copyOf(leadershipAsks);
        challenges = List.copyOf(challenges);
    }

    public static MaturityAnalysis of(MaturityScore score) {
        MaturityLevel level = getIfNull(MaturityScale.ofCategory(score.overall()), AgileReference.level(0));
        List<QuestionScore> scored = score.questions().stream().filter(question -> question.average() != null)
                .toList();
        List<QuestionScore> weakestFirst = scored.stream().sorted(WEAKEST_FIRST).toList();
        List<QuestionScore> strengths = scored.stream().sorted(WEAKEST_FIRST.reversed())
                .filter(question -> question.unknownShare() < TOO_UNKNOWN_FOR_A_STRENGTH)
                .limit(STRENGTHS)
                .toList();
        List<CategoryScore> scoredCategories = score.categories().stream()
                .filter(category -> category.average() != null)
                .toList();
        List<CategoryScore> highestFirst = scoredCategories.stream().sorted(LOWEST_FIRST.reversed()).toList();
        return new MaturityAnalysis(level, overview(score, level), satisfaction(score), support(score),
                strengths(highestFirst, strengths), uncertainty(score), lowHanging(score, weakestFirst),
                highestNeeds(highestFirst, weakestFirst),
                strengths.stream().map(MaturityAnalysis::name).toList(),
                weakestFirst.stream().limit(GAPS).map(MaturityAnalysis::scored).toList(),
                weakestFirst.stream().limit(RECOMMENDATIONS).map(MaturityAnalysis::recommendation)
                        .filter(Objects::nonNull).toList(),
                weakestFirst.stream().filter(question -> !teamControlled(question) && belowMaturing(question))
                        .limit(LEADERSHIP_ASKS).filter(MaturityAnalysis::advised).map(MaturityAnalysis::ask).toList(),
                scoredCategories.stream().sorted(LOWEST_FIRST).limit(CHALLENGES).map(MaturityAnalysis::challenge)
                        .toList());
    }

    private static String overview(MaturityScore score, MaturityLevel level) {
        String uncertain = score.categories().stream()
                .filter(category -> category.unknownShare() >= UNCERTAIN_CATEGORY)
                .map(category -> category.category().name() + " (" + MaturityScale.share(category.unknownShare())
                        + ")")
                .collect(joining(", "));
        return "General level of the team's maturity is \"" + level.label() + "\" (average "
                + MaturityScale.score(score.overall()) + " of 4; category averages "
                + MaturityScale.score(score.lowestCategory()) + "-" + MaturityScale.score(score.highestCategory())
                + "). " + level.description()
                + (uncertain.isEmpty() ? "" : " Some education or at least better communication with stakeholders "
                + "is required, as the share of \"I don't know\" answers is higher than expected in: " + uncertain
                + ".");
    }

    private static String satisfaction(MaturityScore score) {
        List<Integer> distribution = score.satisfactionDistribution();
        int answers = score.satisfactionAnswers();
        double dissatisfied = answers == 0 ? 0
                : (double) distribution.stream().limit(DISSATISFIED_VALUES).mapToInt(Integer::intValue).sum()
                / answers;
        double stronglySatisfied = answers == 0 ? 0 : (double) distribution.get(distribution.size() - 1) / answers;
        return "Average satisfaction with the current way of working is "
                + MaturityScale.score(score.satisfaction()) + "/5. " + MaturityScale.share(dissatisfied)
                + " of respondents are dissatisfied (1-2/5) and " + MaturityScale.share(stronglySatisfied)
                + " are strongly satisfied (5/5). " + conclusion(score.satisfaction(), dissatisfied);
    }

    private static String conclusion(Double satisfaction, double dissatisfied) {
        if (dissatisfied >= MANY_DISSATISFIED) {
            return "It means the team sees a big space for improvements.";
        }
        return satisfaction != null && satisfaction >= SATISFIED_FROM
                ? "The team is generally satisfied with its way of working."
                : "There is moderate space for improvements.";
    }

    private static String support(MaturityScore score) {
        String topics = score.supportTopics().stream()
                .filter(topic -> !SupportNeeds.NONE.equals(topic.name()) && !SupportNeeds.OTHER.equals(topic.name()))
                .limit(SUPPORT_TOPICS)
                .map(topic -> topic.name().toLowerCase(ROOT) + " (" + MaturityScale.share(topic.share()) + ")")
                .collect(joining(", "));
        return topics.isEmpty() ? "Team members did not point out specific areas where they need support."
                : "Team members point out that they could use support mainly with: " + topics + ".";
    }

    private static String strengths(List<CategoryScore> highestFirst, List<QuestionScore> strengths) {
        if (highestFirst.isEmpty()) {
            return "";
        }
        CategoryScore best = highestFirst.get(0);
        return "The team is most mature in the \"" + best.category().name() + "\" category ("
                + MaturityScale.score(best.average()) + "). The strongest areas are: "
                + strengths.stream().map(MaturityAnalysis::scored).collect(joining(", ")) + ".";
    }

    public static boolean uncertain(double unknownShare) {
        return unknownShare >= UNCERTAIN_QUESTION;
    }

    private static String uncertainty(MaturityScore score) {
        String uncertain = score.questions().stream()
                .filter(question -> uncertain(question.unknownShare()))
                .sorted(comparingDouble(QuestionScore::unknownShare).reversed())
                .limit(UNCERTAIN_QUESTIONS)
                .map(question -> name(question) + " (" + MaturityScale.share(question.unknownShare()) + ")")
                .collect(joining(", "));
        return uncertain.isEmpty() ? ""
                : "High uncertainty (\"I don't know\" >= " + MaturityScale.share(UNCERTAIN_QUESTION) + ") in: "
                + uncertain
                + " - good to align knowledge within the team.";
    }

    private static List<String> lowHanging(MaturityScore score, List<QuestionScore> weakestFirst) {
        Stream<String> fruits = weakestFirst.stream()
                .filter(question -> teamControlled(question) && belowMaturing(question))
                .limit(LOW_HANGING)
                .filter(MaturityAnalysis::advised)
                .map(question -> recommendation(question) + " (" + name(question) + ": "
                        + MaturityScale.score(question.average()) + ").");
        boolean valueUnknown = !score.categories().isEmpty()
                && score.categories().get(0).unknownShare() >= UNCERTAIN_CATEGORY;
        return Stream.concat(fruits, valueUnknown ? Stream.of(VALUE_DELIVERY_ADVICE) : Stream.empty()).toList();
    }

    private static List<String> highestNeeds(List<CategoryScore> highestFirst, List<QuestionScore> weakestFirst) {
        CategoryScore lowest = highestFirst.isEmpty() ? null : highestFirst.get(highestFirst.size() - 1);
        String lowestCategory = "The lowest category is \"" + (lowest == null ? "" : lowest.category().name())
                + "\" (" + MaturityScale.score(lowest == null ? null : lowest.average()) + ").";
        return Stream.concat(Stream.of(lowestCategory),
                        weakestFirst.stream().filter(question -> !teamControlled(question)).limit(NEEDS)
                                .map(MaturityAnalysis::need))
                .toList();
    }

    private static String need(QuestionScore question) {
        return scored(question) + (advised(question) ? " - " + recommendation(question) + "." : ".");
    }

    private static String ask(QuestionScore question) {
        String recommendation = recommendation(question);
        return "Support: " + recommendation.substring(0, 1).toLowerCase(ROOT) + recommendation.substring(1);
    }

    private static Challenge challenge(CategoryScore category) {
        String weakest = category.questions().stream()
                .filter(question -> question.average() != null)
                .sorted(WEAKEST_FIRST)
                .limit(WEAKEST_OF_CATEGORY)
                .map(MaturityAnalysis::scored)
                .collect(joining(", "));
        return new Challenge(category.category().name(), "Category average "
                + MaturityScale.score(category.average()) + " (" + category.label() + "). Weakest areas: " + weakest
                + "." + (category.unknownShare() >= UNCERTAIN_CATEGORY
                ? " ~" + MaturityScale.share(category.unknownShare()) + " of answers were \"I don't know\"." : ""));
    }

    private static boolean teamControlled(QuestionScore question) {
        return question.question().teamControlled();
    }

    private static boolean belowMaturing(QuestionScore question) {
        return question.average() < MATURING_FROM;
    }

    private static boolean advised(QuestionScore question) {
        return recommendation(question) != null;
    }

    private static String recommendation(QuestionScore question) {
        return question.question().recommendation();
    }

    private static String scored(QuestionScore question) {
        return name(question) + " (" + MaturityScale.score(question.average()) + ")";
    }

    private static String name(QuestionScore question) {
        return question.question().shortName();
    }

    public record Challenge(String title, String text) {
    }
}
