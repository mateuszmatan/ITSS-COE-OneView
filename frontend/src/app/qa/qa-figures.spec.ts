import { HttpErrorResponse } from '@angular/common/http';
import {
  DEFAULT_RANGE,
  QUALITY_CATEGORIES,
  QUALITY_RANGES,
  figure,
  hours,
  notFound,
  percent,
  periodText,
  rangeOf,
  statusLook,
} from './qa-figures';
import { QualityStatus } from './qa-models';

describe('quality figures', () => {
  it('offers the five time periods, 30 days first when nothing is chosen', () => {
    expect(QUALITY_RANGES).toEqual([
      { value: '7d', label: '7 days' },
      { value: '30d', label: '30 days' },
      { value: '90d', label: '90 days' },
      { value: '180d', label: '180 days' },
      { value: '365d', label: '365 days' },
    ]);
    expect(DEFAULT_RANGE).toBe('30d');
  });

  it('reads the period of the address and falls back to 30 days for anything else', () => {
    expect(rangeOf('7d')).toBe('7d');
    expect(rangeOf('365d')).toBe('365d');
    expect(rangeOf('14d')).toBe('30d');
    expect(rangeOf('')).toBe('30d');
    expect(rangeOf(null)).toBe('30d');
    expect(rangeOf(undefined)).toBe('30d');
  });

  it('names a period in a sentence', () => {
    expect(periodText('7d')).toBe('the last 7 days');
    expect(periodText('180d')).toBe('the last 180 days');
  });

  it('gives every quality status a text and a tone, so that colour is never the only sign', () => {
    const looks = (['ON_TARGET', 'NEEDS_ATTENTION', 'AT_RISK', 'NO_DATA'] as QualityStatus[]).map(
      statusLook,
    );

    expect(looks).toEqual([
      { label: 'On target', tone: 'success' },
      { label: 'Needs attention', tone: 'warning' },
      { label: 'At risk', tone: 'danger' },
      { label: 'No data', tone: 'neutral' },
    ]);
    expect(statusLook('LATER' as QualityStatus)).toEqual({ label: 'No data', tone: 'neutral' });
  });

  it('names the four chart categories of an application in their order', () => {
    expect(QUALITY_CATEGORIES.map((category) => category.title)).toEqual([
      'Test execution',
      'Automated testing',
      'Manual testing',
      'Quality issues',
    ]);
  });

  it('writes counts, percentages and hours the British way, and a dash for no value', () => {
    expect(figure(12480)).toBe('12,480');
    expect(figure(0)).toBe('0');
    expect(figure(null)).toBe('–');
    expect(percent(72.5)).toBe('72.5%');
    expect(percent(96)).toBe('96%');
    expect(percent(68.14)).toBe('68.1%');
    expect(percent(null)).toBe('–');
    expect(hours(1560)).toBe('1,560 h');
    expect(hours(undefined)).toBe('–');
  });

  it('tells an answer of not found from every other failure', () => {
    expect(notFound(new HttpErrorResponse({ status: 404 }))).toBe(true);
    expect(notFound(new HttpErrorResponse({ status: 500 }))).toBe(false);
    expect(notFound(new Error('Not found'))).toBe(false);
    expect(notFound(undefined)).toBe(false);
  });
});
