package com.bbh.itss.coe.oneview.domain.agile

import spock.lang.Specification

class MaturityScaleSpec extends Specification {

    def "a question with an average of #average is #label"() {
        expect:
        MaturityScale.questionLabel(average) == label
        MaturityScale.ofQuestion(average).level() == level

        where:
        average || level | label
        0.0d    || 0     | 'Non-existent'
        0.59d   || 0     | 'Non-existent'
        0.6d    || 1     | 'Just started'
        1.59d   || 1     | 'Just started'
        1.6d    || 2     | 'Defined'
        2.59d   || 2     | 'Defined'
        2.6d    || 3     | 'Maturing'
        3.59d   || 3     | 'Maturing'
        3.6d    || 4     | 'Seasoned'
        4.0d    || 4     | 'Seasoned'
    }

    def "a category or the whole team with an average of #average is #label"() {
        expect:
        MaturityScale.categoryLabel(average) == label
        MaturityScale.ofCategory(average).level() == level

        where:
        average || level | label
        0.0d    || 0     | 'Non-existent'
        0.79d   || 0     | 'Non-existent'
        0.8d    || 1     | 'Just started'
        1.79d   || 1     | 'Just started'
        1.8d    || 2     | 'Defined'
        2.79d   || 2     | 'Defined'
        2.8d    || 3     | 'Maturing'
        3.79d   || 3     | 'Maturing'
        3.8d    || 4     | 'Seasoned'
        4.0d    || 4     | 'Seasoned'
    }

    def "an average on a limit that double arithmetic puts just below it carries the level of the limit"() {
        expect:
        (0.01d + 3.59d) / 2 < 1.8d
        MaturityScale.categoryLabel((0.01d + 3.59d) / 2) == 'Defined'
        MaturityScale.categoryLabel((0.3d + 1.3d) / 2) == 'Just started'
        MaturityScale.questionLabel((0.6d + 2.6d) / 2 - 1e-12d) == 'Defined'
        MaturityScale.categoryLabel(1.7999994d) == 'Just started'
    }

    def "without an average there is no level and no label"() {
        expect:
        MaturityScale.ofQuestion(value) == null
        MaturityScale.ofCategory(value) == null
        MaturityScale.questionLabel(value) == null
        MaturityScale.categoryLabel(value) == null

        where:
        value << [null, Double.NaN]
    }

    def "the mean leaves out what is unknown and is nothing when all is unknown"() {
        expect:
        MaturityScale.mean(values) == mean

        where:
        values                    || mean
        [1.0d, 2.0d, 4.5d]        || 2.5d
        [null, 3.0d, Double.NaN]  || 3.0d
        [0.0d, null]              || 0.0d
        [null, null]              || null
        []                        || null
    }

    def "the mean adds the values one after the other, as the workbook of the mockup does"() {
        expect:
        MaturityScale.mean([0.1d, 0.2d, 0.3d]) == (0.1d + 0.2d + 0.3d) / 3
        MaturityScale.mean([0.1d, 0.2d, 0.3d]) != 0.2d
    }

    def "a share of #share is answered as #percent percent, to a tenth"() {
        expect:
        MaturityScale.percent(share) == percent

        where:
        share        || percent
        0.0d         || 0.0d
        0.2005d      || 20.1d
        0.25d        || 25.0d
        2d / 3       || 66.7d
        1.0d         || 100.0d
    }

    def "#value is written as the score #score, rounded to #rounded and as the share #share"() {
        expect:
        MaturityScale.score(value) == score
        MaturityScale.rounded(value) == rounded
        MaturityScale.share(value) == share

        where:
        value                 || score  | rounded | share
        2.2111111111111112d   || '2.21' | 2.21d   | '221%'
        1.790731424148607d    || '1.79' | 1.79d   | '179%'
        3.5238095238095237d   || '3.52' | 3.52d   | '352%'
        2.0d                  || '2.00' | 2.0d    | '200%'
        0.0d                  || '0.00' | 0.0d    | '0%'
        0.045d                || '0.05' | 0.05d   | '5%'
        0.004d                || '0.00' | 0.0d    | '0%'
        1.005d                || '1.00' | 1.0d    | '100%'
        0.3095238095238095d   || '0.31' | 0.31d   | '31%'
        0.23809523809523808d  || '0.24' | 0.24d   | '24%'
        0.125d                || '0.13' | 0.13d   | '13%'
        null                  || 'n/a'  | null    | 'n/a'
        Double.NaN            || 'n/a'  | null    | 'n/a'
    }
}
