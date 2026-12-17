import { formatDate } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { figure } from '@common/shared/formatting';

export { notFound } from '@common/core/errors';
export { figure, percentText } from '@common/shared/formatting';

export const NONE = '–';
export const MAX_MATURITY = 4;
export const DEFAULT_PERIOD = 'LATEST';

const DAY = 86_400_000;
const PERIOD = /^\d{4}-H[12]$/;
const MONTH = /^\d{4}-(0[1-9]|1[0-2])$/;

export function scoreText(value: number | null | undefined): string {
  return typeof value === 'number' ? value.toFixed(2) : NONE;
}

export function dayText(day: string | null | undefined): string {
  return day ? formatDate(day, 'd MMM y', 'en-US') : NONE;
}

export function monthLabel(month: string): string {
  return MONTH.test(month) ? formatDate(`${month}-01`, 'MMM y', 'en-US') : month;
}

export function daysUntil(day: string, now: Date = new Date()): number {
  const [year, month, date] = day.split('-').map(Number);
  const target = Date.UTC(year, month - 1, date);
  const from = Date.UTC(now.getFullYear(), now.getMonth(), now.getDate());
  return Math.round((target - from) / DAY);
}

export function periodOf(value: string | null | undefined): string {
  return value && PERIOD.test(value) ? value : DEFAULT_PERIOD;
}

export function respondedText(responded: number, invited: number): string {
  if (invited === 0) {
    return 'Nobody is invited yet';
  }
  return `${figure(responded)} of ${figure(invited)} invited ${invited === 1 ? 'person' : 'people'} responded`;
}

export function forbidden(error: unknown): boolean {
  return error instanceof HttpErrorResponse && error.status === 403;
}
