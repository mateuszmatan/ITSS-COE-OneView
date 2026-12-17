import { HttpErrorResponse } from '@angular/common/http';
import {
  DEFAULT_PERIOD,
  MAX_MATURITY,
  dayText,
  daysUntil,
  figure,
  forbidden,
  monthLabel,
  notFound,
  percentText,
  periodOf,
  respondedText,
  scoreText,
} from './agile-figures';

describe('agile figures', () => {
  it('writes counts without decimals and with thousands separators', () => {
    expect(figure(0)).toBe('0');
    expect(figure(12)).toBe('12');
    expect(figure(1234)).toBe('1,234');
    expect(figure(null)).toBe('–');
    expect(figure(undefined)).toBe('–');
  });

  it('writes percentages with at most one decimal', () => {
    expect(percentText(64.5)).toBe('64.5%');
    expect(percentText(80)).toBe('80%');
    expect(percentText(0)).toBe('0%');
    expect(percentText(66.67)).toBe('66.7%');
    expect(percentText(null)).toBe('–');
  });

  it('writes maturity scores with two decimals on a scale up to four', () => {
    expect(MAX_MATURITY).toBe(4);
    expect(scoreText(2.5)).toBe('2.50');
    expect(scoreText(2.471)).toBe('2.47');
    expect(scoreText(0)).toBe('0.00');
    expect(scoreText(null)).toBe('–');
    expect(scoreText(undefined)).toBe('–');
  });

  it('writes a day or a moment as a date', () => {
    expect(dayText('2026-11-20')).toBe('20 Nov 2026');
    expect(dayText('2026-05-04T09:00:00Z')).toBe('4 May 2026');
    expect(dayText(null)).toBe('–');
    expect(dayText('')).toBe('–');
  });

  it('labels a month by its short name and year', () => {
    expect(monthLabel('2026-09')).toBe('Sep 2026');
    expect(monthLabel('2027-01')).toBe('Jan 2027');
    expect(monthLabel('2026-12')).toBe('Dec 2026');
    expect(monthLabel('2026-13')).toBe('2026-13');
    expect(monthLabel('soon')).toBe('soon');
  });

  it('counts the whole days until a day, whatever the time of day', () => {
    expect(daysUntil('2026-11-18', new Date(2026, 10, 16, 23, 59))).toBe(2);
    expect(daysUntil('2026-11-18', new Date(2026, 10, 18, 0, 1))).toBe(0);
    expect(daysUntil('2026-11-18', new Date(2026, 10, 19, 8))).toBe(-1);
    expect(daysUntil('2027-01-02', new Date(2026, 11, 30, 12))).toBe(3);
  });

  it('takes a half-year from the address and falls back to the latest assessment', () => {
    expect(DEFAULT_PERIOD).toBe('LATEST');
    expect(periodOf('2026-H2')).toBe('2026-H2');
    expect(periodOf('2025-H1')).toBe('2025-H1');
    expect(periodOf('LATEST')).toBe('LATEST');
    expect(periodOf('2026-H3')).toBe('LATEST');
    expect(periodOf('2026')).toBe('LATEST');
    expect(periodOf('')).toBe('LATEST');
    expect(periodOf(null)).toBe('LATEST');
    expect(periodOf(undefined)).toBe('LATEST');
  });

  it('says how many of the invited people responded', () => {
    expect(respondedText(0, 0)).toBe('Nobody is invited yet');
    expect(respondedText(0, 1)).toBe('0 of 1 invited person responded');
    expect(respondedText(5, 10)).toBe('5 of 10 invited people responded');
  });

  it('tells a refusal and a missing record from other failures', () => {
    const answer = (status: number) => new HttpErrorResponse({ status });

    expect(forbidden(answer(403))).toBe(true);
    expect(forbidden(answer(404))).toBe(false);
    expect(forbidden(new Error('403'))).toBe(false);
    expect(forbidden(undefined)).toBe(false);
    expect(notFound(answer(404))).toBe(true);
    expect(notFound(answer(403))).toBe(false);
    expect(notFound(null)).toBe(false);
  });
});
