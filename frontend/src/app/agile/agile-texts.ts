import { formatDate } from '@angular/common';
import {
  AgileApplication,
  AgileAssessment,
  AgileChoice,
  AgileDimension,
  AgileFramework,
} from '../core/models';

export const AGILE_MAX_LEVEL = 5;

export function latestAssessment(application: AgileApplication): AgileAssessment | null {
  return application.assessments[0] ?? null;
}

export function levelText(level: number | null | undefined): string {
  return typeof level === 'number' ? level.toFixed(1) : '–';
}

export function averageLevel(levels: readonly (number | null | undefined)[]): number | null {
  const known = levels.filter((level): level is number => typeof level === 'number');
  if (known.length === 0) {
    return null;
  }
  return Math.round((known.reduce((sum, level) => sum + level, 0) / known.length) * 10) / 10;
}

export function averageOf(
  applications: readonly AgileApplication[],
  dimension: AgileDimension,
): number | null {
  return averageLevel(
    applications.map((application) => latestAssessment(application)?.levels[dimension]),
  );
}

export function frameworkLabel(
  frameworks: readonly AgileChoice<AgileFramework>[],
  code: AgileFramework | null,
): string {
  if (code === null) {
    return 'Not set';
  }
  return frameworks.find((framework) => framework.code === code)?.label ?? code;
}

export function agileParticipation(application: AgileApplication): string {
  if (application.enabled) {
    return 'Takes part';
  }
  return application.version === null ? 'Not set up' : 'Does not take part';
}

export function firstStepToAssess(application: AgileApplication): string {
  return application.version === null
    ? `Set up the team of ${application.name} first`
    : `Edit the team of ${application.name} and tick Takes part first`;
}

export function notTakingPartText(application: AgileApplication): string {
  return application.version === null
    ? `The team of ${application.name} does not take part in Agile Assessment & Adoption yet. An administrator sets it up in OneView Admin with the team, its way of working and its agile coach.`
    : `The team of ${application.name} no longer takes part in Agile Assessment & Adoption. An administrator brings it back in OneView Admin by editing its team and ticking Takes part.`;
}

export function dayText(day: string | null | undefined): string {
  return day ? formatDate(day, 'd MMM y', 'en-US') : '–';
}

export function levelShare(level: number | null | undefined, maxLevel: number): number {
  return typeof level === 'number' && maxLevel > 0
    ? Math.max(0, Math.min(100, (level / maxLevel) * 100))
    : 0;
}

export function today(now: Date = new Date()): string {
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${now.getFullYear()}-${month}-${day}`;
}
