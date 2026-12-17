package com.bbh.itss.coe.oneview.domain.qa

import com.bbh.itss.coe.oneview.domain.qa.QualityRange.Bucket
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import java.time.LocalDate

import static com.bbh.itss.coe.oneview.domain.qa.QualityRange.DAYS_180
import static com.bbh.itss.coe.oneview.domain.qa.QualityRange.DAYS_30
import static com.bbh.itss.coe.oneview.domain.qa.QualityRange.DAYS_365
import static com.bbh.itss.coe.oneview.domain.qa.QualityRange.DAYS_7
import static com.bbh.itss.coe.oneview.domain.qa.QualityRange.DAYS_90

class QualityRangeSpec extends Specification {

    static final LocalDate TODAY = LocalDate.parse('2026-12-15')

    def "the periods are 7, 30, 90, 180 and 365 days, written as in the address of the page"() {
        expect:
        QualityRange.values()*.code() == ['7d', '30d', '90d', '180d', '365d']
        QualityRange.values()*.days() == [7, 30, 90, 180, 365]
        QualityRange.of(code) == range

        where:
        code    || range
        '7d'    || DAYS_7
        '30d'   || DAYS_30
        ' 90d ' || DAYS_90
        '180d'  || DAYS_180
        '365d'  || DAYS_365
    }

    def "a request without a period takes the last 30 days"() {
        expect:
        QualityRange.DEFAULT == DAYS_30
        QualityRange.of(given) == DAYS_30

        where:
        given << [null, '', '  ']
    }

    def "a period that is #problem is refused against the range"() {
        when:
        QualityRange.of(code)

        then:
        def e = thrown(InvalidRequestException)
        e.problems() == [new FieldProblem('range', 'use one of 7d, 30d, 90d, 180d, 365d')]

        where:
        problem                | code
        'another number'       | '14d'
        'longer than a year'   | '730d'
        'written without unit' | '30'
        'in other letters'     | '30D'
        'not a period'         | 'last month'
    }

    def "a period starts so that it covers its days up to today"() {
        expect:
        DAYS_7.start(TODAY) == LocalDate.parse('2026-12-09')
        DAYS_30.start(TODAY) == LocalDate.parse('2026-11-16')
        DAYS_365.start(TODAY) == LocalDate.parse('2025-12-16')
    }

    def "up to 30 days the trend has one bucket a day, oldest first"() {
        when:
        def week = DAYS_7.buckets(TODAY)
        def month = DAYS_30.buckets(TODAY)

        then:
        week*.from() == (9..15).collect { LocalDate.of(2026, 12, it) }
        week.every { it.from() == it.to() }
        month.size() == 30
        month.first() == new Bucket(LocalDate.parse('2026-11-16'), LocalDate.parse('2026-11-16'))
        month.last() == new Bucket(TODAY, TODAY)
    }

    def "up to 180 days the trend has weekly buckets that end today, the oldest holding the days that are left"() {
        when:
        def quarter = DAYS_90.buckets(TODAY)
        def halfYear = DAYS_180.buckets(TODAY)

        then:
        quarter.size() == 13
        quarter.first() == new Bucket(LocalDate.parse('2026-09-17'), LocalDate.parse('2026-09-22'))
        quarter[1] == new Bucket(LocalDate.parse('2026-09-23'), LocalDate.parse('2026-09-29'))
        quarter.last() == new Bucket(LocalDate.parse('2026-12-09'), TODAY)
        halfYear.size() == 26
        halfYear.first() == new Bucket(LocalDate.parse('2026-06-19'), LocalDate.parse('2026-06-23'))
        halfYear.last() == new Bucket(LocalDate.parse('2026-12-09'), TODAY)
    }

    def "365 days have twelve monthly buckets that end on today's day of the month"() {
        when:
        def year = DAYS_365.buckets(TODAY)

        then:
        year.size() == 12
        year.first() == new Bucket(LocalDate.parse('2025-12-16'), LocalDate.parse('2026-01-15'))
        year[1] == new Bucket(LocalDate.parse('2026-01-16'), LocalDate.parse('2026-02-15'))
        year.last() == new Bucket(LocalDate.parse('2026-11-16'), TODAY)
    }

    def "monthly buckets follow the length of the months and a leap day shortens only the oldest one"() {
        when:
        def endOfMarch = DAYS_365.buckets(LocalDate.parse('2027-03-31'))
        def leapYear = DAYS_365.buckets(LocalDate.parse('2028-12-15'))

        then:
        endOfMarch[-1] == new Bucket(LocalDate.parse('2027-03-01'), LocalDate.parse('2027-03-31'))
        endOfMarch[-2] == new Bucket(LocalDate.parse('2027-02-01'), LocalDate.parse('2027-02-28'))
        endOfMarch[-3] == new Bucket(LocalDate.parse('2027-01-01'), LocalDate.parse('2027-01-31'))
        endOfMarch.size() == 12
        leapYear.size() == 12
        leapYear.first() == new Bucket(LocalDate.parse('2027-12-17'), LocalDate.parse('2028-01-15'))
    }

    def "the buckets of #range cover every day of the period exactly once"() {
        when:
        def days = range.buckets(today).collectMany { it.days().toList() }

        then:
        days == range.start(today).datesUntil(today.plusDays(1)).toList()
        days.size() == range.days()

        where:
        [range, today] << [QualityRange.values().toList(),
                           [TODAY, LocalDate.parse('2028-02-29'), LocalDate.parse('2027-03-31'),
                            LocalDate.parse('2027-01-01')]].combinations()
    }
}
