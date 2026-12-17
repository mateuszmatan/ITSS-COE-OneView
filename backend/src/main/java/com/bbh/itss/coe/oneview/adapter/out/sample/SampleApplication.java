package com.bbh.itss.coe.oneview.adapter.out.sample;

import com.bbh.itss.coe.oneview.domain.qa.DefectSeverity;
import lombok.RequiredArgsConstructor;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static com.bbh.itss.coe.oneview.domain.qa.DefectSeverity.CRITICAL;
import static com.bbh.itss.coe.oneview.domain.qa.DefectSeverity.HIGH;
import static com.bbh.itss.coe.oneview.domain.qa.DefectSeverity.LOW;
import static com.bbh.itss.coe.oneview.domain.qa.DefectSeverity.MEDIUM;
import static java.time.DayOfWeek.SATURDAY;
import static java.time.DayOfWeek.SUNDAY;

record SampleApplication(long productId, Shape shape, int testCases, int coverageTenths, int suiteGrowthPerMille,
                         int coverageGainTenths, int runsPerMille, int manualRunsPerMille, int failuresPerMille,
                         int minutesSavedPerRun, int criticalDefects, int backlog, int defectsPerMille,
                         int resolutionLeadPerMille) {

    static final int HISTORY_DAYS = 365;
    private static final int LOWEST_COVERAGE_TENTHS = 50;
    private static final int WEEKEND_RUNS_PERCENT = 30;
    private static final int SPRINT_DAYS = 14;
    private static final int FIRST_MONDAY = 4;
    private static final int RELEASE_TESTING_FROM = 9;
    private static final int RELEASE_TESTING_UNTIL = 11;
    private static final int RELEASE_TESTING_PERCENT = 220;
    private static final long RUNS_SCALE = 10_000_000L;
    private static final int HIGH_PERCENT = 22;
    private static final int MEDIUM_PERCENT = 43;
    private static final long SEED_STEP = 0x9E3779B97F4A7C15L;
    private static final long FIRST_MIX = 0xBF58476D1CE4E5B9L;
    private static final long SECOND_MIX = 0x94D049BB133111EBL;

    static SampleApplication of(long productId) {
        Shape shape = Shape.values()[(int) Math.floorMod(productId, (long) Shape.values().length)];
        return new SampleApplication(productId, shape,
                pick(productId, 1, 240, 1680),
                pick(productId, 2, shape.lowestCoverageTenths, shape.highestCoverageTenths),
                pick(productId, 3, 40, 180),
                pick(productId, 4, 60, 200),
                pick(productId, 5, 500, 1300),
                pick(productId, 6, 120, 300),
                pick(productId, 7, shape.fewestFailuresPerMille, shape.mostFailuresPerMille),
                pick(productId, 8, 2, 5),
                pick(productId, 9, shape.fewestCriticalDefects, shape.mostCriticalDefects),
                pick(productId, 10, 6, 34),
                pick(productId, 11, 150, 420),
                pick(productId, 12, -25, 25));
    }

    List<SampleDay> history(LocalDate today) {
        List<SampleDay> days = new ArrayList<>();
        long open = backlog;
        for (int daysAgo = HISTORY_DAYS - 1; daysAgo >= 0; daysAgo--) {
            LocalDate date = today.minusDays(daysAgo);
            long found = defects(date, 13, defectsPerMille);
            long resolved = Math.min(defects(date, 14, defectsPerMille + resolutionLeadPerMille),
                    open + found - criticalDefects);
            open += found - resolved;
            days.add(day(date, daysAgo, found, resolved, open));
        }
        return days;
    }

    Map<DefectSeverity, Long> bySeverity(long openDefects) {
        long other = openDefects - criticalDefects;
        long high = other * HIGH_PERCENT / 100;
        long medium = other * MEDIUM_PERCENT / 100;
        Map<DefectSeverity, Long> bySeverity = new EnumMap<>(DefectSeverity.class);
        bySeverity.put(CRITICAL, (long) criticalDefects);
        bySeverity.put(HIGH, high);
        bySeverity.put(MEDIUM, medium);
        bySeverity.put(LOW, other - high - medium);
        return bySeverity;
    }

    private SampleDay day(LocalDate date, int daysAgo, long found, long resolved, long open) {
        long cases = testCases - (long) testCases * suiteGrowthPerMille * daysAgo / (1000L * HISTORY_DAYS);
        long coverage = Math.max(LOWEST_COVERAGE_TENTHS,
                coverageTenths - (long) coverageGainTenths * daysAgo / HISTORY_DAYS);
        long automatedCases = cases * coverage / 1000;
        boolean weekend = weekend(date);
        long pipelineRuns = automatedCases * runsPerMille * (weekend ? WEEKEND_RUNS_PERCENT : 100);
        long automated = pipelineRuns * draw(date, 15, 85, 115) / RUNS_SCALE;
        int testingPercent = releaseTesting(date) ? RELEASE_TESTING_PERCENT : 100;
        long testerRuns = (cases - automatedCases) * manualRunsPerMille * testingPercent;
        long manual = weekend ? 0 : testerRuns * draw(date, 16, 85, 115) / RUNS_SCALE;
        long executions = automated + manual;
        long failed = Math.min(executions, executions * failuresPerMille * draw(date, 17, 60, 140) / 100_000);
        return new SampleDay(date, cases, automatedCases, automated, manual, failed, found, resolved, open);
    }

    private long defects(LocalDate date, int salt, int chancePerMille) {
        if (weekend(date)) {
            return 0;
        }
        int drawn = draw(date, salt, 0, 999);
        return (drawn < chancePerMille ? 1 : 0) + (drawn < chancePerMille / 5 ? 1 : 0);
    }

    private boolean releaseTesting(LocalDate date) {
        long sprintDay = Math.floorMod(date.toEpochDay() - FIRST_MONDAY + 7 * Math.floorMod(productId, 2L),
                (long) SPRINT_DAYS);
        return sprintDay >= RELEASE_TESTING_FROM && sprintDay <= RELEASE_TESTING_UNTIL;
    }

    private int draw(LocalDate date, int salt, int lowest, int highest) {
        return between(mixed(mixed(productId) + date.toEpochDay() * SEED_STEP + salt), lowest, highest);
    }

    private static boolean weekend(LocalDate date) {
        DayOfWeek day = date.getDayOfWeek();
        return day == SATURDAY || day == SUNDAY;
    }

    private static int pick(long productId, int salt, int lowest, int highest) {
        return between(mixed(productId * SEED_STEP + salt), lowest, highest);
    }

    private static int between(long seed, int lowest, int highest) {
        return lowest + (int) Math.floorMod(seed, (long) (highest - lowest + 1));
    }

    private static long mixed(long value) {
        long mixed = value + SEED_STEP;
        mixed = (mixed ^ (mixed >>> 30)) * FIRST_MIX;
        mixed = (mixed ^ (mixed >>> 27)) * SECOND_MIX;
        return mixed ^ (mixed >>> 31);
    }

    @RequiredArgsConstructor
    enum Shape {
        STEADY(840, 940, 12, 30, 0, 0),
        CATCHING_UP(520, 740, 20, 40, 0, 0),
        MATURE(820, 920, 15, 35, 0, 0),
        BLOCKED(660, 880, 35, 60, 1, 3),
        UNSTABLE(720, 900, 70, 110, 0, 0);

        private final int lowestCoverageTenths;
        private final int highestCoverageTenths;
        private final int fewestFailuresPerMille;
        private final int mostFailuresPerMille;
        private final int fewestCriticalDefects;
        private final int mostCriticalDefects;
    }
}
