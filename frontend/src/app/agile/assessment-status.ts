import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { NONE, scoreText } from './agile-figures';
import {
  AgileFramework,
  AgileModel,
  AgilePermission,
  AgileRole,
  AssessmentStage,
  AssessmentStatus,
} from './agile-models';

type StatusTone = 'info' | 'success' | 'warning' | 'danger' | 'neutral';

interface StatusLook {
  label: string;
  tone: StatusTone;
}

const ASSESSMENT_STATUS: Record<AssessmentStatus, StatusLook> = {
  NOT_STARTED: { label: 'Not started', tone: 'neutral' },
  REQUESTED: { label: 'Requested', tone: 'info' },
  IN_PROGRESS: { label: 'In progress', tone: 'info' },
  READY_FOR_REVIEW: { label: 'Ready for review', tone: 'warning' },
  REPORT_REQUESTED: { label: 'Report requested', tone: 'info' },
  UNDER_REVIEW: { label: 'Under review', tone: 'info' },
  COMPLETED: { label: 'Completed', tone: 'success' },
  OVERDUE: { label: 'Overdue', tone: 'danger' },
};

export const ASSESSMENT_STATUSES = Object.keys(ASSESSMENT_STATUS) as AssessmentStatus[];

export const OPEN_STAGES: readonly AssessmentStage[] = [
  'REQUESTED',
  'IN_PROGRESS',
  'REPORT_REQUESTED',
  'UNDER_REVIEW',
];

export const THRESHOLD_REACHED_STATUSES: readonly AssessmentStatus[] = [
  'READY_FOR_REVIEW',
  'REPORT_REQUESTED',
  'UNDER_REVIEW',
  'COMPLETED',
];

const ROLES: Record<AgileRole, string> = {
  ADMIN: 'Administrator',
  EXECUTIVE: 'Executive / Pillar manager',
  DEPARTMENT_HEAD: 'Department head',
  SYSTEM_OWNER: 'System owner',
  TEAM_OWNER: 'Team owner',
  TEAM_MEMBER: 'Team member',
  AGILE_COACH: 'Agile coach',
};

export const FRAMEWORKS: AgileModel['frameworks'] = [
  { key: 'SCRUM', label: 'Scrum' },
  { key: 'KANBAN', label: 'Kanban' },
  { key: 'SAFE', label: 'SAFe' },
  { key: 'OTHER', label: 'Other' },
];

type Labels = Partial<Pick<AgileModel, 'statuses' | 'roles' | 'permissions' | 'frameworks'>>;

function readable(key: string): string {
  const words = key.toLowerCase().replace(/_/g, ' ');
  return words.charAt(0).toUpperCase() + words.slice(1);
}

export function statusOf(value: string | null | undefined): AssessmentStatus | null {
  return ASSESSMENT_STATUSES.find((status) => status === value) ?? null;
}

export function statusLook(status: AssessmentStatus, model?: Labels | null): StatusLook {
  const look = ASSESSMENT_STATUS[status] ?? { label: readable(status), tone: 'neutral' };
  const label = model?.statuses?.find((entry) => entry.key === status)?.label;
  return label ? { ...look, label } : look;
}

export function statusLabel(status: AssessmentStatus, model?: Labels | null): string {
  return statusLook(status, model).label;
}

export function roleLabel(role: AgileRole, model?: Labels | null): string {
  return model?.roles?.find((entry) => entry.key === role)?.label ?? ROLES[role] ?? readable(role);
}

export function permissionLabel(permission: AgilePermission, model?: Labels | null): string {
  return (
    model?.permissions?.find((entry) => entry.key === permission)?.label ??
    (permission === 'CONFIGURE' ? 'Configure Agile COE' : readable(permission))
  );
}

export function requestBlocked(
  product: string,
  permissions: readonly AgilePermission[],
  open: boolean,
  model?: Labels | null,
): string | null {
  if (!permissions.includes('REQUEST_ASSESSMENT')) {
    return `You need the permission ${permissionLabel('REQUEST_ASSESSMENT', model)} for ${product}.`;
  }
  return open ? `An assessment of ${product} is already open.` : null;
}

export function frameworkLabel(framework: AgileFramework | null, model?: Labels | null): string {
  if (framework === null) {
    return 'Not set';
  }
  const known = (entries?: AgileModel['frameworks']) =>
    entries?.find((entry) => entry.key === framework)?.label;
  return known(model?.frameworks) ?? known(FRAMEWORKS) ?? readable(framework);
}

export function maturityText(score: number | null | undefined, label?: string | null): string {
  if (typeof score !== 'number') {
    return NONE;
  }
  return label ? `${scoreText(score)} ${label}` : scoreText(score);
}

@Component({
  selector: 'ov-assessment-status',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<span class="chip status" [class]="look().tone">{{ label() ?? look().label }}</span>`,
  styles: `
    .chip.info {
      background: var(--ov-info-bg);
      color: var(--ov-info);
    }
  `,
})
export class AssessmentStatusChip {
  readonly status = input.required<AssessmentStatus>();
  readonly label = input<string | null>();

  protected readonly look = computed(() => statusLook(this.status()));
}
