import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { rxResource, toSignal } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { ActionHistoryApi } from '../core/api';
import { ActionLog } from '../core/models';
import { ACTION_HISTORY } from '../core/sections';
import { OneViewContext } from '@common/context/oneview-context';
import { text } from '@common/shared/form-controls';
import { Option, counted, labelOf } from '@common/shared/formatting';
import { FORM_FIELD } from '@common/ui/form-field';
import { GRID, GridColumn } from '@common/ui/grid';
import { LoadError } from '@common/ui/load-error';
import { OvLoading } from '@common/ui/loading';

export const ACTION_OPTIONS: Option<string>[] = [
  { value: 'ALL', label: 'All actions' },
  { value: 'CREATE_PRODUCT', label: 'Create product' },
  { value: 'UPDATE_PRODUCT', label: 'Update product' },
  { value: 'DELETE_PRODUCT', label: 'Delete product' },
  { value: 'CREATE_PIPELINE', label: 'Create pipeline' },
  { value: 'UPDATE_PIPELINE', label: 'Update pipeline' },
  { value: 'DELETE_PIPELINE', label: 'Delete pipeline' },
  { value: 'CREATE_JENKINS_JOB', label: 'Create Jenkins job' },
  { value: 'ROTATE_KEY', label: 'Issue new key' },
  { value: 'REVOKE_KEY', label: 'Invalidate key' },
  { value: 'CREATE_DEPARTMENT', label: 'Create business service' },
  { value: 'RENAME_DEPARTMENT', label: 'Rename business service' },
  { value: 'DELETE_DEPARTMENT', label: 'Delete business service' },
  { value: 'UPDATE_SERVICE_TEMPLATE', label: 'Update service template' },
  { value: 'UPDATE_GLOBAL_SETTINGS', label: 'Update Library defaults' },
  { value: 'UPDATE_JENKINS_AUTOMATION', label: 'Update Jenkins automation' },
  { value: 'UPDATE_BITBUCKET_AUTOMATION', label: 'Update Bitbucket automation' },
  { value: 'UPDATE_QA_DEFAULTS', label: 'Update BBH quality targets' },
  { value: 'UPDATE_QA_APPLICATION', label: 'Update QM Metrics application' },
  { value: 'UPDATE_QA_BUSINESS_SERVICE', label: 'Update QM Metrics business service' },
  { value: 'UPDATE_QA_GRAFANA', label: 'Update QM Metrics Grafana panels' },
  { value: 'UPDATE_APOLLO_ID', label: 'Update Apollo ID' },
  { value: 'UPDATE_AGILE_APPLICATION', label: 'Update agile team' },
  { value: 'UPDATE_AGILE_DEPARTMENT', label: 'Update Agile COE department' },
  { value: 'CREATE_AGILE_CATEGORY', label: 'Add maturity category' },
  { value: 'UPDATE_AGILE_CATEGORY', label: 'Update maturity category' },
  { value: 'DELETE_AGILE_CATEGORY', label: 'Delete maturity category' },
  { value: 'CREATE_AGILE_QUESTION', label: 'Add question' },
  { value: 'UPDATE_AGILE_QUESTION', label: 'Update question' },
  { value: 'DELETE_AGILE_QUESTION', label: 'Delete question' },
  { value: 'UPDATE_AGILE_QUESTION_WORDING', label: 'Update department wording' },
  { value: 'DELETE_AGILE_QUESTION_WORDING', label: 'Remove department wording' },
  { value: 'CREATE_AGILE_ROLE', label: 'Give Agile COE role' },
  { value: 'UPDATE_AGILE_ROLE', label: 'Update Agile COE role' },
  { value: 'DELETE_AGILE_ROLE', label: 'Remove Agile COE role' },
  { value: 'UPDATE_AGILE_PERMISSIONS', label: 'Update permissions of the roles' },
  { value: 'UPDATE_AGILE_SETTINGS', label: 'Update Agile COE settings' },
  { value: 'TEST_AGILE_DELIVERY', label: 'Send test notification' },
  { value: 'REQUEST_AGILE_ASSESSMENT', label: 'Request assessment' },
  { value: 'START_AGILE_ASSESSMENT', label: 'Start assessment' },
  { value: 'CANCEL_AGILE_ASSESSMENT', label: 'Cancel assessment' },
  { value: 'INVITE_AGILE_PARTICIPANTS', label: 'Invite participants' },
  { value: 'REMOVE_AGILE_PARTICIPANT', label: 'Remove participant' },
  { value: 'REMIND_AGILE_PARTICIPANTS', label: 'Send reminder' },
  { value: 'REQUEST_AGILE_REPORT', label: 'Request report' },
  { value: 'REVIEW_AGILE_ASSESSMENT', label: 'Review assessment' },
  { value: 'UPLOAD_AGILE_REPORT', label: 'Upload report' },
  { value: 'UPDATE_AGILE_METRIC', label: 'Update team metric' },
  { value: 'RECORD_AGILE_METRIC_VALUE', label: 'Record metric value' },
  { value: 'REMOVE_AGILE_METRIC_VALUE', label: 'Remove metric value' },
  { value: 'RECORD_AGILE_ASSESSMENT', label: 'Record agile assessment' },
  { value: 'DELETE_AGILE_ASSESSMENT', label: 'Delete agile assessment' },
  { value: 'INITIALIZE_PORTAL', label: 'Initialize portal' },
];

export const RESOURCE_OPTIONS: Option<string>[] = [
  { value: 'ALL', label: 'All resources' },
  { value: 'PRODUCT', label: 'Product' },
  { value: 'PIPELINE', label: 'Pipeline' },
  { value: 'PIPELINE_KEY', label: 'Pipeline key' },
  { value: 'DEPARTMENT', label: 'Business service' },
  { value: 'SETTINGS', label: 'Settings' },
  { value: 'QA_SETTINGS', label: 'Quality targets' },
  { value: 'QA_APPLICATION', label: 'QM Metrics application' },
  { value: 'QA_BUSINESS_SERVICE', label: 'QM Metrics business service' },
  { value: 'AGILE_APPLICATION', label: 'Agile team' },
  { value: 'AGILE_DEPARTMENT', label: 'Agile COE department' },
  { value: 'AGILE_CATEGORY', label: 'Maturity category' },
  { value: 'AGILE_QUESTION', label: 'Question' },
  { value: 'AGILE_QUESTION_WORDING', label: 'Department wording' },
  { value: 'AGILE_ROLE', label: 'Agile COE role' },
  { value: 'AGILE_PERMISSIONS', label: 'Permissions of the roles' },
  { value: 'AGILE_SETTINGS', label: 'Agile COE settings' },
  { value: 'AGILE_ASSESSMENT', label: 'Agile assessment' },
  { value: 'AGILE_PARTICIPANTS', label: 'Participants' },
  { value: 'AGILE_REPORT', label: 'Maturity report' },
  { value: 'AGILE_METRIC', label: 'Team metric' },
  { value: 'PORTAL', label: 'Portal' },
];

export function actionInScope(
  row: ActionLog,
  departmentId: number | null,
  productId: number | null,
  departmentName: string | null,
): boolean {
  if (productId !== null) {
    return row.productId === productId;
  }
  if (departmentId === null) {
    return true;
  }
  return row.departmentId != null
    ? row.departmentId === departmentId
    : departmentName !== null && row.departmentName === departmentName;
}

export const STATUS_OPTIONS: Option<string>[] = [
  { value: 'ALL', label: 'All statuses' },
  { value: 'SUCCESS', label: 'Success' },
  { value: 'FAILURE', label: 'Failure' },
];

@Component({
  selector: 'ov-action-history',
  imports: [ReactiveFormsModule, DatePipe, FORM_FIELD, GRID, OvLoading, LoadError],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page">
      <header class="page-header">
        <div>
          <h1>{{ section.heading }}</h1>
          <p class="page-description">{{ section.description }}</p>
        </div>
        <div class="actions">
          <button type="button" class="btn btn-outline-primary" (click)="reload()">Refresh</button>
        </div>
      </header>

      <section class="card toolbar">
        <form [formGroup]="filters" class="filters-row">
          <ov-form-field
            class="search-field"
            help="Shows the actions whose user, e-mail address, business service, action, resource name or details contain this text, in any letter case."
          >
            <ov-label>Search</ov-label>
            <input
              ovInput
              formControlName="search"
              placeholder="User, resource, details..."
              autocomplete="off"
            />
          </ov-form-field>

          <ov-form-field
            class="select-field"
            help="Shows only one kind of action, for example product updates or issued pipeline keys."
          >
            <ov-label>Action</ov-label>
            <select ovInput formControlName="actionType">
              @for (option of actionOptions; track option.value) {
                <option [value]="option.value">{{ option.label }}</option>
              }
            </select>
          </ov-form-field>

          <ov-form-field
            class="select-field"
            help="Shows only the actions on one kind of resource, such as products, pipelines or business services."
          >
            <ov-label>Resource</ov-label>
            <select ovInput formControlName="resourceType">
              @for (option of resourceOptions; track option.value) {
                <option [value]="option.value">{{ option.label }}</option>
              }
            </select>
          </ov-form-field>

          <ov-form-field
            class="select-field"
            help="Shows only the actions that succeeded, or only those that failed. A failed action gives its reason under Details."
          >
            <ov-label>Status</ov-label>
            <select ovInput formControlName="status">
              @for (option of statusOptions; track option.value) {
                <option [value]="option.value">{{ option.label }}</option>
              }
            </select>
          </ov-form-field>
        </form>
      </section>

      @if (logsResource.isLoading() && !logsResource.hasValue()) {
        <ov-loading />
      } @else if (logsResource.error(); as error) {
        <ov-load-error what="The action history" [error]="error" (retry)="reload()" />
      } @else {
        @if (all().length) {
          <section class="card list">
            <header class="card-header">
              <h2>{{ listTitle() }}</h2>
              <span class="muted shown">{{ shown() }}</span>
            </header>
            <ov-grid
              label="Action history"
              empty="No action matches the filters."
              [rows]="filteredRows()"
              [columns]="columns"
              [rowId]="rowId"
            >
              <ng-template ovCell="time" let-row>
                <span class="time-cell">{{ row.createdAt | date: 'd MMM y, HH:mm:ss' }}</span>
              </ng-template>
              <ng-template ovCell="user" let-row>
                <strong [title]="row.userEmail ?? ''">{{
                  row.userDisplayName || row.username
                }}</strong>
              </ng-template>
              <ng-template ovCell="resource" let-row>
                <span class="resource-type">{{ resourceLabel(row) }}</span>
                {{ row.resourceName || '–' }}
              </ng-template>
              <ng-template ovCell="status" let-row>
                <span class="status" [class.failure]="row.status !== 'SUCCESS'">{{
                  statusLabel(row)
                }}</span>
              </ng-template>
            </ov-grid>
          </section>
        } @else {
          <div class="card empty-state">
            @if (level() === 'bbh') {
              <h3>No action history entries</h3>
              <p>
                All user actions on products, services, pipelines and keys, quality targets and
                agile assessments will be recorded here.
              </p>
            } @else {
              <h3>No actions on {{ scopeName() }} yet</h3>
              <p>Choose All business services above to see every action in OneView.</p>
            }
          </div>
        }
      }
    </div>
  `,
  styles: `
    .toolbar {
      margin-bottom: 12px;
      padding: 10px 12px;
    }

    .filters-row {
      display: flex;
      flex-wrap: wrap;
      gap: 16px;
      align-items: flex-end;
    }

    .search-field {
      flex: 1 1 240px;
    }

    .select-field {
      flex: 0 1 180px;
    }

    .list {
      padding: 10px 14px 0;
    }

    .shown {
      font-size: 12px;
    }

    .time-cell {
      white-space: nowrap;
      font-size: 12.5px;
    }

    .resource-type {
      color: var(--ov-muted);
      margin-right: 6px;
    }

    .status {
      font-weight: 500;
      color: var(--ov-success);

      &.failure {
        color: var(--ov-danger);
      }
    }
  `,
})
export class ActionHistoryPage {
  private readonly api = inject(ActionHistoryApi);
  private readonly context = inject(OneViewContext);

  protected readonly section = ACTION_HISTORY;
  protected readonly actionOptions = ACTION_OPTIONS;
  protected readonly resourceOptions = RESOURCE_OPTIONS;
  protected readonly statusOptions = STATUS_OPTIONS;

  protected readonly filters = new FormGroup({
    search: text(''),
    actionType: new FormControl<string>('ALL', { nonNullable: true }),
    resourceType: new FormControl<string>('ALL', { nonNullable: true }),
    status: new FormControl<string>('ALL', { nonNullable: true }),
  });

  private readonly filterValue = toSignal(this.filters.valueChanges, {
    initialValue: this.filters.getRawValue(),
  });

  protected readonly logsResource = rxResource({
    stream: () => this.api.list(),
  });

  protected readonly columns: GridColumn<ActionLog>[] = [
    {
      key: 'time',
      header: 'Time',
      sortValue: (row) => Date.parse(row.createdAt) || 0,
      width: 170,
    },
    {
      key: 'user',
      header: 'User',
      value: (row) => row.userDisplayName || row.username,
      sortValue: (row) => (row.userDisplayName || row.username).toLowerCase(),
      width: 190,
    },
    {
      key: 'department',
      header: 'Business Service',
      value: (row) => row.departmentName || '–',
      sortValue: (row) => (row.departmentName || '').toLowerCase(),
      width: 150,
    },
    {
      key: 'action',
      header: 'Action',
      value: (row) => labelOf(ACTION_OPTIONS, row.actionType),
      width: 160,
    },
    {
      key: 'resource',
      header: 'Resource',
      value: (row) => `${this.resourceLabel(row)} ${row.resourceName || ''}`,
      width: 200,
    },
    {
      key: 'details',
      header: 'Details',
      value: (row) => row.details || '–',
      minWidth: 240,
    },
    {
      key: 'status',
      header: 'Status',
      value: (row) => this.statusLabel(row),
      width: 100,
    },
  ];

  protected readonly rowId = (row: ActionLog) => String(row.id);
  protected readonly resourceLabel = (row: ActionLog) =>
    labelOf(RESOURCE_OPTIONS, row.resourceType);
  protected readonly statusLabel = (row: ActionLog) => labelOf(STATUS_OPTIONS, row.status);

  protected readonly level = this.context.level;
  protected readonly scopeName = this.context.scopeName;
  protected readonly listTitle = computed(() =>
    this.level() === 'bbh' ? 'Actions' : `Actions on ${this.scopeName()}`,
  );

  protected readonly all = computed(() => {
    const { departmentId, productId } = this.context.scope();
    const departmentName = this.context.department()?.name ?? null;
    const logs = this.logsResource.hasValue() ? this.logsResource.value() : [];
    return logs.filter((row) => actionInScope(row, departmentId, productId, departmentName));
  });

  constructor() {
    this.context.ensureLoaded();
  }

  protected readonly filteredRows = computed(() => {
    const all = this.all();
    const f = this.filterValue();
    const query = (f.search ?? '').trim().toLowerCase();
    const action = f.actionType;
    const resource = f.resourceType;
    const status = f.status;

    return all.filter((item) => {
      if (action && action !== 'ALL' && item.actionType !== action) {
        return false;
      }
      if (resource && resource !== 'ALL' && item.resourceType !== resource) {
        return false;
      }
      if (status && status !== 'ALL' && item.status !== status) {
        return false;
      }
      if (query) {
        const textToSearch = [
          item.username,
          item.userDisplayName,
          item.userEmail,
          item.resourceName,
          item.details,
          item.departmentName,
          labelOf(ACTION_OPTIONS, item.actionType),
        ]
          .filter(Boolean)
          .join(' ')
          .toLowerCase();
        if (!textToSearch.includes(query)) {
          return false;
        }
      }
      return true;
    });
  });

  protected readonly shown = computed(() => {
    const all = counted(this.all().length, 'action');
    return this.filteredRows().length === this.all().length
      ? all
      : `${this.filteredRows().length} of ${all} shown`;
  });

  protected reload(): void {
    this.logsResource.reload();
  }
}
