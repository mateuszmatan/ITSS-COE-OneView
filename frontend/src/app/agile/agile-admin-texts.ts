import { counted } from '@common/shared/formatting';
import {
  AgileApplication,
  AgileCategory,
  AgileDepartment,
  AgileModel,
  AgilePermission,
  AgileQuestion,
  AgileRole,
  DeliveryMode,
  DeliveryTestResult,
  RoleAssignment,
} from './agile-models';
import { permissionLabel, roleLabel } from './assessment-status';

export const TEAM_NAME_MAX = 200;
export const COACH_MAX = 200;
export const COACH_EMAIL_MAX = 320;
export const PILLAR_MAX = 200;

export const AGILE_APOLLO_ID_HINT =
  'The identifier shared with DevSecOps and QM Metrics; a change here shows there too';
export const AGILE_APOLLO_ID_HELP =
  'The ID of the product in Apollo, the application inventory of BBH. Agile COE, QM Metrics and DevSecOps know the product by it: it is stored once, with the product, so a change here shows in all three. No two products may carry the same one.';

export function configureNeeded(model?: AgileModel | null): string {
  return `You need the permission ${permissionLabel('CONFIGURE', model)}.`;
}

export function participation(application: AgileApplication): string {
  if (application.enabled) {
    return 'Takes part';
  }
  return application.setUp ? 'Does not take part' : 'Not set up';
}

export function teamsSummary(applications: readonly AgileApplication[]): string {
  const taking = applications.filter((application) => application.enabled).length;
  const verb = applications.length === 1 ? 'takes part' : 'take part';
  return `${taking} of ${counted(applications.length, 'product')} ${verb}`;
}

export function teamSavedText(saved: AgileApplication): string {
  return saved.enabled
    ? `The team of ${saved.name} saved. It takes part in Agile COE.`
    : `The team of ${saved.name} saved. It does not take part in Agile COE.`;
}

export function pillarsSummary(departments: readonly AgileDepartment[]): string {
  const assigned = departments.filter((department) => department.pillar).length;
  return `${assigned} of ${counted(departments.length, 'department')} ${departments.length === 1 ? 'has' : 'have'} a pillar`;
}

export function pillarReach(department: AgileDepartment): string {
  const count = department.productCount;
  if (count === 0) {
    return `${department.name} has no products in the catalog yet. Every product added to it shows this pillar in Agile COE.`;
  }
  return `${department.name} has ${counted(count, 'product')} in the catalog. ${count === 1 ? 'It shows' : 'Each of them shows'} this pillar in Agile COE.`;
}

export function pillarSavedText(saved: AgileDepartment): string {
  return saved.pillar
    ? `${saved.name} saved. It belongs to the pillar ${saved.pillar} now.`
    : `${saved.name} saved. It belongs to no pillar now.`;
}

export const CODE_MAX = 20;
export const CATEGORY_NAME_MAX = 200;
export const CATEGORY_DESCRIPTION_MAX = 2000;
export const QUESTION_TITLE_MAX = 500;
export const SHORT_TITLE_MAX = 200;
export const HELP_MAX = 1000;
export const LEVEL_TEXT_MAX = 1000;
export const RECOMMENDATION_MAX = 1000;
export const EMAIL_MAX = 320;
export const PORTAL_URL_MAX = 1000;
export const INVITATION_TEXT_MAX = 4000;
export const CODE_PATTERN = /^[A-Za-z0-9][A-Za-z0-9._-]*$/;
export const CODE_ERROR = 'Letters, digits and . _ - only, starting with a letter or a digit';

export const IDENTITY_NOTE =
  'Questions keep their identity: a new wording, a wording of a department or another position leaves the code and the question the same, so the results of earlier assessments and of every department stay comparable. A question that has answers cannot be deleted; make it inactive instead.';
export const PROVISIONAL_PERMISSIONS =
  'Provisional: the permissions of the roles are pending confirmation by the Agile COE.';
const RECORD_ONLY_TEXT =
  'Notifications are recorded only. Nobody receives them until the address of the flow is configured (ONEVIEW_AGILE_DELIVERY_URL).';
const WEBHOOK_TEXT = 'Notifications are sent through the configured flow.';

export const AGILE_ROLES: readonly AgileRole[] = [
  'ADMIN',
  'EXECUTIVE',
  'DEPARTMENT_HEAD',
  'SYSTEM_OWNER',
  'TEAM_OWNER',
  'TEAM_MEMBER',
  'AGILE_COACH',
];

export const AGILE_PERMISSIONS: readonly AgilePermission[] = [
  'VIEW_EXECUTIVE_DASHBOARD',
  'VIEW_DEPARTMENT_DASHBOARD',
  'VIEW_PRODUCT',
  'VIEW_RESULTS',
  'VIEW_REPORTS',
  'REQUEST_ASSESSMENT',
  'START_ASSESSMENT',
  'MANAGE_PARTICIPANTS',
  'SEND_REMINDERS',
  'REQUEST_REPORT',
  'REVIEW_ASSESSMENT',
  'MANAGE_METRICS',
  'CONFIGURE',
];

export type ScopeKind = 'EVERYWHERE' | 'PILLAR' | 'DEPARTMENT' | 'PRODUCT';

export const SCOPE_KINDS: readonly { key: ScopeKind; label: string }[] = [
  { key: 'EVERYWHERE', label: 'Everywhere' },
  { key: 'PILLAR', label: 'Pillar' },
  { key: 'DEPARTMENT', label: 'Department' },
  { key: 'PRODUCT', label: 'Product' },
];

type Scoped = Pick<RoleAssignment, 'pillar' | 'departmentId' | 'productId'>;

export function scopeKindOf(assignment: Scoped): ScopeKind {
  if (assignment.productId !== null) {
    return 'PRODUCT';
  }
  if (assignment.departmentId !== null) {
    return 'DEPARTMENT';
  }
  return assignment.pillar ? 'PILLAR' : 'EVERYWHERE';
}

export function scopeText(assignment: RoleAssignment): string {
  switch (scopeKindOf(assignment)) {
    case 'PRODUCT':
      return `Product ${assignment.productName ?? assignment.productId}`;
    case 'DEPARTMENT':
      return `Department ${assignment.departmentName ?? assignment.departmentId}`;
    case 'PILLAR':
      return `Pillar ${assignment.pillar}`;
    default:
      return 'Everywhere';
  }
}

export function assignmentText(assignment: RoleAssignment, model?: AgileModel | null): string {
  const scope = scopeKindOf(assignment) === 'EVERYWHERE' ? 'everywhere' : scopeText(assignment);
  return `${assignment.email} as ${roleLabel(assignment.role, model)}, ${scope.charAt(0).toLowerCase()}${scope.slice(1)}`;
}

export function assignmentsSummary(assignments: readonly RoleAssignment[]): string {
  const people = new Set(assignments.map((assignment) => assignment.email.toLowerCase())).size;
  return `${counted(assignments.length, 'role')} of ${counted(people, 'person', 'people')}`;
}

export function byPersonAndRole(a: RoleAssignment, b: RoleAssignment): number {
  return (
    a.email.localeCompare(b.email, 'en', { sensitivity: 'base' }) ||
    AGILE_ROLES.indexOf(a.role) - AGILE_ROLES.indexOf(b.role) ||
    a.id - b.id
  );
}

export function questionsSummary(categories: readonly AgileCategory[]): string {
  const questions = categories.flatMap((category) => category.questions);
  const activeCategories = categories.filter((category) => category.active).length;
  const asked = categories
    .filter((category) => category.active)
    .flatMap((category) => category.questions)
    .filter((question) => question.active).length;
  return `${counted(categories.length, 'category', 'categories')}, ${counted(questions.length, 'question')} · ${activeCategories} active ${activeCategories === 1 ? 'category' : 'categories'} with ${counted(asked, 'question')} asked`;
}

export function wordingsText(variants: number): string {
  return variants === 0 ? 'None' : counted(variants, 'department');
}

const LEVEL_LABELS = ['Non-existent', 'Just started', 'Defined', 'Maturing', 'Seasoned'];

export function levelName(
  level: number,
  levels?: readonly { level: number; label: string }[] | null,
): string {
  const label = levels?.find((entry) => entry.level === level)?.label ?? LEVEL_LABELS[level];
  return label ? `Level ${level} · ${label}` : `Level ${level}`;
}

export function nextPosition(items: readonly { position: number }[]): number {
  return items.reduce((last, item) => Math.max(last, item.position), 0) + 1;
}

export function byPosition<T extends { position: number; id: number }>(items: readonly T[]): T[] {
  return [...items].sort((a, b) => a.position - b.position || a.id - b.id);
}

export function categorySavedText(saved: AgileCategory, created: boolean): string {
  const asked = saved.active ? '' : ' It is not asked for now.';
  return `${created ? 'Category added' : 'Category saved'}: ${saved.code} ${saved.name}.${asked}`;
}

export function questionSavedText(saved: AgileQuestion, created: boolean): string {
  const asked = saved.active ? '' : ' It is not asked for now.';
  return `${created ? 'Question added' : 'Question saved'}: ${saved.code} ${saved.title}${asked}`;
}

export function wordingSavedText(
  question: AgileQuestion,
  department: string,
  removed: boolean,
): string {
  return removed
    ? `${department} reads the common wording of ${question.code} again.`
    : `${department} reads its own wording of ${question.code} now.`;
}

export function deliveryModeText(mode: DeliveryMode): string {
  return mode === 'WEBHOOK' ? WEBHOOK_TEXT : RECORD_ONLY_TEXT;
}

export function testResultText(result: DeliveryTestResult, recipient: string): string {
  if (result.detail) {
    return result.detail;
  }
  switch (result.delivery) {
    case 'SENT':
      return `The test notification was sent to ${recipient}.`;
    case 'FAILED':
      return `The test notification to ${recipient} was not delivered.`;
    default:
      return `The test notification for ${recipient} was recorded, not sent.`;
  }
}

export interface PermissionCell {
  role: AgileRole;
  permission: AgilePermission;
  allowed: boolean;
  byDefault: boolean;
}

export function cellKey(role: AgileRole, permission: AgilePermission): string {
  return `${role}:${permission}`;
}

export function differsText(cell: PermissionCell, model?: AgileModel | null): string {
  const now = cell.allowed ? 'allowed' : 'not allowed';
  const before = cell.byDefault ? 'allowed' : 'not allowed';
  return `${roleLabel(cell.role, model)} · ${permissionLabel(cell.permission, model)}: ${now}, by default ${before}`;
}

export function matrixSavedText(matrix: readonly PermissionCell[]): string {
  const differing = matrix.filter((cell) => cell.allowed !== cell.byDefault).length;
  return differing === 0
    ? 'The permissions of the roles saved. They are the default again.'
    : `The permissions of the roles saved. ${counted(differing, 'entry', 'entries')} ${differing === 1 ? 'differs' : 'differ'} from the default.`;
}
