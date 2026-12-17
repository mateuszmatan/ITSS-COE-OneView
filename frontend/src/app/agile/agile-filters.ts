import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { OneViewContext } from '@common/context/oneview-context';
import { FORM_FIELD } from '@common/ui/form-field';
import { DEFAULT_PERIOD } from './agile-figures';
import { AgilePeriod, AssessmentStatus } from './agile-models';
import { ASSESSMENT_STATUSES, statusLabel } from './assessment-status';

export interface DepartmentChoice {
  departmentId: number | null;
  name: string;
}

@Component({
  selector: 'ov-agile-filters',
  imports: [FORM_FIELD],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'ov-agile-filters', role: 'group', 'aria-label': 'Filters' },
  template: `
    @if (pillars(); as names) {
      <ov-form-field
        class="filter pillar"
        help="Shows only the departments of one pillar. An administrator sets the pillar of a department in OneView Admin."
      >
        <ov-label>Pillar</ov-label>
        <select ovInput (change)="set('pillar', $any($event.target).value)">
          <option value="" [selected]="!pillar()">All pillars</option>
          @for (name of names; track name) {
            <option [value]="name" [selected]="name === pillar()">{{ name }}</option>
          }
        </select>
      </ov-form-field>
    }
    @if (departments()) {
      <ov-form-field
        class="filter department"
        help="Opens the dashboard of one department, like the choice in the bar above. The list follows the pillar."
      >
        <ov-label>Department</ov-label>
        <select ovInput (change)="openDepartment($any($event.target).value)">
          <option value="" selected>All departments</option>
          @for (row of choices(); track row.departmentId) {
            <option [value]="row.departmentId">{{ row.name }}</option>
          }
        </select>
      </ov-form-field>
    }
    <ov-form-field
      class="filter period"
      help="Latest assessment shows where every product stands today. A half-year shows the assessments requested in it; a product without one counts as not started for that period."
    >
      <ov-label>Assessment period</ov-label>
      <select ovInput (change)="set('period', $any($event.target).value)">
        @for (option of periods(); track option.key) {
          <option [value]="option.key" [selected]="option.key === period()">
            {{ option.label }}
          </option>
        }
      </select>
    </ov-form-field>
    <ov-form-field
      class="filter status"
      help="Counts only the products whose assessment has this status. The figures, the charts and the table follow."
    >
      <ov-label>Assessment status</ov-label>
      <select ovInput (change)="set('status', $any($event.target).value)">
        <option value="" [selected]="!status()">All statuses</option>
        @for (option of statuses; track option.key) {
          <option [value]="option.key" [selected]="option.key === status()">
            {{ option.label }}
          </option>
        }
      </select>
    </ov-form-field>
    <ng-content />
  `,
  styles: `
    :host {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-end;
      gap: 8px 16px;
      margin-bottom: 10px;
    }

    .filter select {
      width: 250px;
      max-width: 100%;
    }
  `,
})
export class AgileFilters {
  readonly periods = input.required<readonly AgilePeriod[]>();
  readonly period = input.required<string>();
  readonly status = input<AssessmentStatus | null>(null);
  readonly pillars = input<readonly string[] | null>(null);
  readonly pillar = input<string | null>(null);
  readonly departments = input<readonly DepartmentChoice[] | null>(null);

  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly context = inject(OneViewContext);

  protected readonly statuses = ASSESSMENT_STATUSES.map((key) => ({
    key,
    label: statusLabel(key),
  }));

  protected readonly choices = computed(() =>
    (this.departments() ?? []).filter((row) => row.departmentId !== null),
  );

  protected set(name: 'pillar' | 'period' | 'status', value: string): void {
    const kept = name === 'period' && value === DEFAULT_PERIOD ? null : value || null;
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { [name]: kept },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }

  protected openDepartment(value: string): void {
    if (value) {
      this.context.choose(Number(value));
    }
  }
}
