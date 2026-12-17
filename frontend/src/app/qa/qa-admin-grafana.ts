import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  Injector,
  afterNextRender,
  computed,
  effect,
  inject,
  signal,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { FormArray, FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { finalize } from 'rxjs';
import { Notifier } from '@common/core/notifier';
import { HasUnsavedChanges } from '@common/core/unsaved-changes';
import { formRevision } from '@common/shared/fields';
import {
  HTTP_URL_ERROR,
  INT_MAX,
  failureText,
  integer,
  max,
  optional,
  requiredWhen,
  revalidateAll,
  revalidateOnChange,
  saveFailure,
  text,
  url,
} from '@common/shared/form-controls';
import { errorText } from '@common/shared/form-errors';
import { FORM_FIELD } from '@common/ui/form-field';
import { LoadError } from '@common/ui/load-error';
import { OvLoading, OvSpinner } from '@common/ui/loading';
import { matching } from '../shared/database-rules';
import {
  DASHBOARD_EXAMPLE,
  DASHBOARD_VARIABLE,
  DASHBOARD_VARIABLE_ERROR,
  DASHBOARD_VARIABLE_MAX,
  DEFAULT_DASHBOARD_VARIABLE,
  PanelFate,
  cutsPanel,
  panelFate,
  panelsSavedText,
} from './qa-admin-texts';
import { QualityApi } from './qa-api';
import { QUALITY_CATEGORIES } from './qa-figures';
import {
  QualityChart,
  QualityChartCategory,
  QualityGrafanaRequest,
  QualityGrafanaSettings,
} from './qa-models';

type PanelForm = FormGroup<{
  panelId: FormControl<number | null>;
  dashboardUrl: FormControl<string>;
}>;

interface PanelRow {
  chart: QualityChart;
  title: string;
  titleId: string;
  form: PanelForm;
  fate: PanelFate;
}

interface PanelCategory {
  key: QualityChartCategory;
  title: string;
  summary: string;
  charts: PanelRow[];
}

const PANEL_ID_NEEDED = 'Give the panel id, or clear the dashboard of this chart';
const INVALID = 'Nothing was saved: correct the marked values first.';

function panelProblem(form: PanelForm): string | null {
  const { panelId, dashboardUrl } = form.controls;
  if (form.hasError('server')) {
    return `The portal did not accept this chart: ${form.getError('server')}.`;
  }
  if (panelId.hasError('rule')) {
    return `${PANEL_ID_NEEDED}.`;
  }
  if (panelId.invalid) {
    return 'Correct the panel id first.';
  }
  return dashboardUrl.invalid ? 'Correct the address of the dashboard of this chart first.' : null;
}

function panelForm(): PanelForm {
  const dashboardUrl = url('', 1000);
  const panelId = integer(
    null,
    1,
    INT_MAX,
    requiredWhen((row) => !!optional(String(row['dashboardUrl'] ?? '')), PANEL_ID_NEEDED),
  );
  revalidateOnChange(dashboardUrl, panelId);
  return new FormGroup({ panelId, dashboardUrl });
}

@Component({
  selector: 'ov-qa-admin-grafana',
  imports: [ReactiveFormsModule, FORM_FIELD, OvLoading, OvSpinner, LoadError],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './qa-admin-grafana.html',
  styleUrl: './qa-admin.scss',
})
export class QaAdminGrafana implements HasUnsavedChanges {
  private readonly api = inject(QualityApi);
  private readonly notifier = inject(Notifier);
  private readonly injector = inject(Injector);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;

  protected readonly grafana = rxResource({ stream: () => this.api.grafana() });
  protected readonly shown = signal<QualityGrafanaSettings | null>(null);

  protected readonly form = new FormGroup({
    dashboardUrl: url('', 1000),
    variable: text(
      '',
      matching(DASHBOARD_VARIABLE, DASHBOARD_VARIABLE_ERROR),
      max(DASHBOARD_VARIABLE_MAX),
    ),
    panels: new FormArray<PanelForm>([]),
  });
  protected readonly saving = signal(false);
  protected readonly saveError = signal<string | null>(null);
  protected readonly conflict = signal(false);
  protected readonly errorText = errorText;
  protected readonly urlError = HTTP_URL_ERROR;
  protected readonly defaultVariable = DEFAULT_DASHBOARD_VARIABLE;
  protected readonly dashboardExample = DASHBOARD_EXAMPLE;

  private readonly revision = formRevision(() => this.form);

  protected readonly categories = computed<PanelCategory[]>(() => {
    this.revision();
    const settings = this.shown();
    if (!settings) {
      return [];
    }
    const standard = {
      url: optional(this.form.controls.dashboardUrl.value),
      valid: this.form.controls.dashboardUrl.valid,
    };
    const categories: PanelCategory[] = [];
    settings.panels.forEach((panel, index) => {
      const form = this.form.controls.panels.at(index);
      const row: PanelRow = {
        chart: panel.chart,
        title: panel.title,
        titleId: `qa-chart-${panel.chart.toLowerCase().replaceAll('_', '-')}`,
        form,
        fate: panelFate(
          {
            panelId: form.controls.panelId.value,
            dashboardUrl: optional(form.controls.dashboardUrl.value),
            problem: panelProblem(form),
          },
          standard,
        ),
      };
      const category = categories.find((entry) => entry.key === panel.category);
      if (category) {
        category.charts.push(row);
      } else {
        categories.push({
          key: panel.category,
          title:
            QUALITY_CATEGORIES.find((entry) => entry.key === panel.category)?.title ??
            panel.category,
          summary: '',
          charts: [row],
        });
      }
    });
    return categories.map((category) => ({
      ...category,
      summary: `${withPanel(category.charts)} of ${category.charts.length} charts with a panel`,
    }));
  });
  protected readonly summary = computed(() => {
    const charts = this.categories().flatMap((category) => category.charts);
    return `${withPanel(charts)} of ${charts.length} charts have a panel`;
  });
  protected readonly dashboardHint = computed(() => {
    this.revision();
    const address = optional(this.form.controls.dashboardUrl.value);
    return address && !cutsPanel(address)
      ? `This address has no /d/ part: Grafana shows single panels only of a dashboard address such as ${DASHBOARD_EXAMPLE}`
      : 'The address of the dashboard as the browser shows it, with /d/ in it';
  });
  protected readonly variableHint = computed(() => {
    this.revision();
    const control = this.form.controls.variable;
    const name = (control.valid && optional(control.value)) || DEFAULT_DASHBOARD_VARIABLE;
    return `Grafana receives var-${name}=<Apollo ID of the application>`;
  });

  constructor() {
    effect(() => {
      if (this.grafana.hasValue()) {
        this.show(this.grafana.value());
      }
    });
  }

  hasUnsavedChanges(): boolean {
    return this.form.dirty;
  }

  protected save(): void {
    const settings = this.shown();
    this.saveError.set(null);
    this.conflict.set(false);
    revalidateAll(this.form);
    this.form.markAllAsTouched();
    if (this.saving() || !settings) {
      return;
    }
    if (this.form.invalid) {
      this.saveError.set(INVALID);
      this.reveal('.ov-form-field.has-error');
      return;
    }
    const value = this.form.getRawValue();
    const request: QualityGrafanaRequest = {
      dashboardUrl: optional(value.dashboardUrl),
      variable: optional(value.variable),
      panels: settings.panels.map((panel, index) => ({
        chart: panel.chart,
        panelId: value.panels[index].panelId,
        dashboardUrl: optional(value.panels[index].dashboardUrl),
      })),
      version: settings.version,
    };
    this.saving.set(true);
    this.api
      .changeGrafana(request)
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (saved) => {
          this.grafana.set(saved);
          this.show(saved);
          this.notifier.success(
            panelsSavedText(
              saved.panels.filter((panel) => panel.panelId !== null).length,
              saved.panels.length,
            ),
          );
        },
        error: (error) => {
          const failure = saveFailure(
            this.form,
            error,
            'Not saved: someone else saved the Grafana panels or the BBH quality targets after you opened this page.',
          );
          this.conflict.set(failure.conflict);
          this.saveError.set(failureText(failure));
          this.reveal(failure.conflict ? '.banner.conflict' : '.ov-form-field.has-error');
        },
      });
  }

  protected discard(): void {
    const settings = this.shown();
    if (settings) {
      this.show(settings);
    }
  }

  protected reload(): void {
    this.conflict.set(false);
    this.saveError.set(null);
    this.grafana.reload();
  }

  private show(settings: QualityGrafanaSettings): void {
    const panels = this.form.controls.panels;
    while (panels.length > settings.panels.length) {
      panels.removeAt(panels.length - 1, { emitEvent: false });
    }
    while (panels.length < settings.panels.length) {
      panels.push(panelForm(), { emitEvent: false });
    }
    this.form.reset({
      dashboardUrl: settings.dashboardUrl ?? '',
      variable: settings.variable ?? '',
      panels: settings.panels.map((panel) => ({
        panelId: panel.panelId,
        dashboardUrl: panel.dashboardUrl ?? '',
      })),
    });
    this.saveError.set(null);
    this.shown.set(settings);
  }

  private reveal(selector: string): void {
    afterNextRender(
      () =>
        this.host
          .querySelector(selector)
          ?.scrollIntoView?.({ behavior: 'smooth', block: 'center' }),
      { injector: this.injector },
    );
  }
}

function withPanel(charts: readonly PanelRow[]): number {
  return charts.filter((row) => row.form.controls.panelId.value !== null).length;
}
