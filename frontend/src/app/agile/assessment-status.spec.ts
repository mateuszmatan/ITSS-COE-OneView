import { ComponentFixture, TestBed } from '@angular/core/testing';
import { text } from '@common/testing/dom';
import { agileModel } from '../testing/fixtures';
import { AgileFramework, AgilePermission, AgileRole, AssessmentStatus } from './agile-models';
import {
  ASSESSMENT_STATUSES,
  AssessmentStatusChip,
  OPEN_STAGES,
  THRESHOLD_REACHED_STATUSES,
  frameworkLabel,
  maturityText,
  permissionLabel,
  requestBlocked,
  roleLabel,
  statusLabel,
  statusLook,
  statusOf,
} from './assessment-status';

describe('assessment status', () => {
  it('has the eight statuses in the order of the lifecycle', () => {
    expect(ASSESSMENT_STATUSES).toEqual([
      'NOT_STARTED',
      'REQUESTED',
      'IN_PROGRESS',
      'READY_FOR_REVIEW',
      'REPORT_REQUESTED',
      'UNDER_REVIEW',
      'COMPLETED',
      'OVERDUE',
    ]);
  });

  it.each([
    ['NOT_STARTED', 'Not started', 'neutral'],
    ['REQUESTED', 'Requested', 'info'],
    ['IN_PROGRESS', 'In progress', 'info'],
    ['READY_FOR_REVIEW', 'Ready for review', 'warning'],
    ['REPORT_REQUESTED', 'Report requested', 'info'],
    ['UNDER_REVIEW', 'Under review', 'info'],
    ['COMPLETED', 'Completed', 'success'],
    ['OVERDUE', 'Overdue', 'danger'],
  ] as const)('shows %s as "%s" in the tone %s', (status, label, tone) => {
    expect(statusLook(status)).toEqual({ label, tone });
    expect(statusLabel(status)).toBe(label);
  });

  it('takes the label of a status from the model and keeps its tone', () => {
    const model = agileModel({
      statuses: [{ key: 'READY_FOR_REVIEW', label: 'Ready for report' }],
    });

    expect(statusLook('READY_FOR_REVIEW', model)).toEqual({
      label: 'Ready for report',
      tone: 'warning',
    });
    expect(statusLabel('OVERDUE', model)).toBe('Overdue');
    expect(statusLabel('OVERDUE', null)).toBe('Overdue');
  });

  it('still shows a status the page does not know yet', () => {
    expect(statusLook('ON_HOLD' as AssessmentStatus)).toEqual({
      label: 'On hold',
      tone: 'neutral',
    });
  });

  it('reads a status from the address and ignores anything else', () => {
    expect(statusOf('OVERDUE')).toBe('OVERDUE');
    expect(statusOf('overdue')).toBeNull();
    expect(statusOf('CANCELLED')).toBeNull();
    expect(statusOf('')).toBeNull();
    expect(statusOf(null)).toBeNull();
    expect(statusOf(undefined)).toBeNull();
  });

  it('knows which stages mean an open assessment, and which statuses that the threshold is reached', () => {
    expect(OPEN_STAGES).toEqual(['REQUESTED', 'IN_PROGRESS', 'REPORT_REQUESTED', 'UNDER_REVIEW']);
    expect(THRESHOLD_REACHED_STATUSES).toEqual([
      'READY_FOR_REVIEW',
      'REPORT_REQUESTED',
      'UNDER_REVIEW',
      'COMPLETED',
    ]);
  });
});

describe('role and permission labels', () => {
  it.each([
    ['ADMIN', 'Administrator'],
    ['EXECUTIVE', 'Executive / Pillar manager'],
    ['DEPARTMENT_HEAD', 'Department head'],
    ['SYSTEM_OWNER', 'System owner'],
    ['TEAM_OWNER', 'Team owner'],
    ['TEAM_MEMBER', 'Team member'],
    ['AGILE_COACH', 'Agile coach'],
  ] as const)('calls the role %s "%s"', (role, label) => {
    expect(roleLabel(role)).toBe(label);
    expect(roleLabel(role, agileModel())).toBe(label);
  });

  it('prefers the label of a role in the model and makes one for a role it does not know', () => {
    const model = agileModel({ roles: [{ key: 'TEAM_OWNER', label: 'Product owner' }] });

    expect(roleLabel('TEAM_OWNER', model)).toBe('Product owner');
    expect(roleLabel('AGILE_COACH', model)).toBe('Agile coach');
    expect(roleLabel('RELEASE_MANAGER' as AgileRole)).toBe('Release manager');
  });

  it('takes the label of a permission from the model', () => {
    const model = agileModel();

    expect(permissionLabel('REQUEST_ASSESSMENT', model)).toBe('Request assessment');
    expect(permissionLabel('CONFIGURE', model)).toBe('Configure Agile COE');
  });

  it('makes a readable label for a permission while the model is not read', () => {
    expect(permissionLabel('REQUEST_ASSESSMENT')).toBe('Request assessment');
    expect(permissionLabel('VIEW_EXECUTIVE_DASHBOARD', null)).toBe('View executive dashboard');
    expect(permissionLabel('CONFIGURE')).toBe('Configure Agile COE');
    expect(permissionLabel('MANAGE_METRICS', { permissions: [] })).toBe('Manage metrics');
  });

  it('labels the way of working, with the model first', () => {
    const model = agileModel();

    expect(frameworkLabel('SAFE', model)).toBe('SAFe');
    expect(
      frameworkLabel('SAFE', agileModel({ frameworks: [{ key: 'SAFE', label: 'Scaled' }] })),
    ).toBe('Scaled');
    expect(frameworkLabel('SAFE')).toBe('SAFe');
    expect(frameworkLabel('KANBAN', { frameworks: [] })).toBe('Kanban');
    expect(frameworkLabel('LEAN' as AgileFramework)).toBe('Lean');
    expect(frameworkLabel(null, model)).toBe('Not set');
  });
});

describe('requestBlocked', () => {
  const allowed: AgilePermission[] = ['VIEW_PRODUCT', 'REQUEST_ASSESSMENT'];

  it('lets a person with the permission request an assessment of a product without an open one', () => {
    expect(requestBlocked('Ledger', allowed, false)).toBeNull();
  });

  it('says which permission is missing, in the words of the model', () => {
    expect(requestBlocked('Ledger', ['VIEW_PRODUCT'], false)).toBe(
      'You need the permission Request assessment for Ledger.',
    );
    expect(
      requestBlocked(
        'Ledger',
        [],
        true,
        agileModel({
          permissions: [
            { key: 'REQUEST_ASSESSMENT', label: 'Ask for an assessment', description: '' },
          ],
        }),
      ),
    ).toBe('You need the permission Ask for an assessment for Ledger.');
  });

  it('says that an assessment is already open', () => {
    expect(requestBlocked('Ledger', allowed, true)).toBe(
      'An assessment of Ledger is already open.',
    );
  });
});

describe('maturity', () => {
  it('writes a score with two decimals and its label', () => {
    expect(maturityText(2.5, 'Defined')).toBe('2.50 Defined');
    expect(maturityText(2.471, 'Defined')).toBe('2.47 Defined');
    expect(maturityText(3)).toBe('3.00');
    expect(maturityText(0, null)).toBe('0.00');
    expect(maturityText(null, 'Defined')).toBe('–');
    expect(maturityText(undefined)).toBe('–');
  });
});

describe('AssessmentStatusChip', () => {
  let fixture: ComponentFixture<AssessmentStatusChip>;

  beforeEach(() => {
    fixture = TestBed.createComponent(AssessmentStatusChip);
  });

  const chip = () => (fixture.nativeElement as HTMLElement).querySelector('.chip')!;

  it.each([
    ['NOT_STARTED', 'Not started', 'chip status neutral'],
    ['READY_FOR_REVIEW', 'Ready for review', 'chip status warning'],
    ['COMPLETED', 'Completed', 'chip status success'],
    ['OVERDUE', 'Overdue', 'chip status danger'],
    ['UNDER_REVIEW', 'Under review', 'chip status info'],
  ] as const)('shows %s as a chip that says "%s"', async (status, label, classes) => {
    fixture.componentRef.setInput('status', status);
    await fixture.whenStable();

    expect(text(chip())).toBe(label);
    expect(chip().className).toBe(classes);
  });

  it('follows the status and takes another text when one is given', async () => {
    fixture.componentRef.setInput('status', 'IN_PROGRESS');
    await fixture.whenStable();
    expect(text(chip())).toBe('In progress');

    fixture.componentRef.setInput('status', 'READY_FOR_REVIEW');
    fixture.componentRef.setInput('label', 'Ready for report');
    await fixture.whenStable();

    expect(text(chip())).toBe('Ready for report');
    expect(chip().className).toBe('chip status warning');
  });
});
