import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { EMPTY, Observable, catchError, finalize, ignoreElements, tap, throwError } from 'rxjs';
import { errorMessage } from '@common/core/errors';
import { Notifier } from '@common/core/notifier';
import { formRevision } from '@common/shared/fields';
import {
  failureText,
  filled,
  max,
  optional,
  revalidateAll,
  saveFailure,
  text,
} from '@common/shared/form-controls';
import { errorText } from '@common/shared/form-errors';
import { FORM_FIELD, uniqueId } from '@common/ui/form-field';
import { TOGGLES } from '@common/ui/toggle-group';
import { AgileApi } from './agile-api';
import { dayText } from './agile-figures';
import { BetterWhen, MetricStatus, MetricUse } from './agile-models';
import { Reason } from './agile-product-rules';
import { MetricChart } from './metrics-chart';
import { MetricEvidenceLink, MetricPreview } from './metrics-evidence';
import {
  BETTER_WHEN,
  CatalogueMetric,
  EVIDENCE_URL,
  EVIDENCE_URL_ERROR,
  EVIDENCE_URL_MAX,
  LABEL_MAX,
  METRIC_STATUS_KEYS,
  MetricEvidence,
  MetricValues,
  NOTES_MAX,
  OWNER_MAX,
  UNIT_MAX,
  VALUES_BY_HAND,
  betterText,
  changeOf,
  changeText,
  embedUrl,
  evidenceText,
  latestOf,
  measurementsOf,
  olderText,
  readOnlyText,
  recentMeasurements,
  requestOf,
  statusLabel,
  today,
  valueText,
  valuesOf,
} from './metrics-rules';

export const MEASURED_AT_ONCE =
  'Measurements are saved at once. A measurement on a day that already has one replaces it.';
const NUMBER_NEEDED = 'Enter a number';

@Component({
  selector: 'ov-agile-metric-implementation',
  imports: [
    ReactiveFormsModule,
    FORM_FIELD,
    TOGGLES,
    MetricEvidenceLink,
    MetricPreview,
    MetricChart,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './metrics-implementation.html',
  styleUrl: './metrics-implementation.scss',
})
export class MetricImplementation implements OnInit {
  readonly productId = input.required<number>();
  readonly productName = input.required<string>();
  readonly metric = input.required<CatalogueMetric>();
  readonly use = input<MetricUse | null>(null);
  readonly blocked = input<Reason>(null);
  readonly changed = output<MetricUse>();

  private readonly api = inject(AgileApi);
  private readonly notifier = inject(Notifier);

  protected readonly ids = uniqueId('ov-agile-metric');
  protected readonly statuses = METRIC_STATUS_KEYS;
  protected readonly betterChoices = Object.entries(BETTER_WHEN).map(([value, label]) => ({
    value: value as BetterWhen,
    label,
  }));
  protected readonly byHand = VALUES_BY_HAND;
  protected readonly atOnce = MEASURED_AT_ONCE;
  protected readonly limits = { owner: OWNER_MAX, notes: NOTES_MAX, unit: UNIT_MAX };
  protected readonly urlError = EVIDENCE_URL_ERROR;
  protected readonly statusLabel = statusLabel;
  protected readonly evidenceText = evidenceText;
  protected readonly day = dayText;
  protected readonly errorText = errorText;

  protected readonly current = signal<MetricUse | null>(null);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly measuring = signal(false);
  protected readonly measureError = signal<string | null>(null);
  protected readonly measureNote = signal<string | null>(null);
  protected readonly previewed = signal<number | null>(null);

  protected readonly form = new FormGroup({
    status: new FormControl<MetricStatus>('NONE', { nonNullable: true }),
    owner: text('', max(OWNER_MAX)),
    implementedSince: text(''),
    notes: text('', max(NOTES_MAX)),
    evidence: new FormControl<MetricEvidence[]>([], { nonNullable: true }),
    unit: text('', max(UNIT_MAX)),
    target: new FormControl<number | null>(null),
    betterWhen: new FormControl<BetterWhen | null>(null),
  });
  protected readonly link = new FormGroup({
    label: text('', max(LABEL_MAX)),
    url: text('', filled, Validators.pattern(EVIDENCE_URL), max(EVIDENCE_URL_MAX)),
  });
  protected readonly point = new FormGroup({
    date: text(today(), filled),
    value: new FormControl<number | null>(null, Validators.required),
  });

  private readonly revision = formRevision(() => this.form);
  private loading = false;

  protected readonly evidence = computed(() => {
    this.revision();
    return this.form.controls.evidence.value;
  });
  protected readonly dirty = computed(() => {
    this.revision();
    return this.form.dirty;
  });
  protected readonly measurements = computed(() => measurementsOf(this.current()));
  protected readonly recent = computed(() => recentMeasurements(this.current()));
  protected readonly older = computed(() => olderText(this.current()));
  protected readonly latest = computed(() => latestOf(this.current()));
  protected readonly change = computed(() => changeOf(this.current()));
  protected readonly unit = computed(() => this.current()?.unit ?? null);
  protected readonly target = computed(() => this.current()?.target ?? null);
  protected readonly better = computed(() => betterText(this.current()?.betterWhen));
  protected readonly readOnly = computed(() => {
    const reason = this.blocked();
    return reason ? readOnlyText(reason) : null;
  });
  private readonly stale = computed(
    () =>
      `Not saved: someone else changed ${this.metric().title} of ${this.productName()} after you opened it.`,
  );

  constructor() {
    this.form.controls.status.valueChanges.subscribe((status) => {
      const since = this.form.controls.implementedSince;
      if (!this.loading && status === 'IMPLEMENTED' && !since.value) {
        since.setValue(today());
        since.markAsDirty();
      }
    });
  }

  ngOnInit(): void {
    this.load(this.use());
    if (this.blocked()) {
      this.form.disable({ emitEvent: false });
    }
  }

  protected valueText(value: number | null | undefined): string {
    return valueText(value, this.unit());
  }

  protected changeText(delta: number): string {
    return changeText(delta);
  }

  protected canPreview(evidence: MetricEvidence): boolean {
    return embedUrl(evidence.url) !== null;
  }

  protected togglePreview(index: number): void {
    this.previewed.update((shown) => (shown === index ? null : index));
  }

  protected addEvidence(event?: Event): void {
    event?.preventDefault();
    revalidateAll(this.link);
    this.link.markAllAsTouched();
    if (this.link.invalid || this.blocked()) {
      return;
    }
    const { label, url } = this.link.getRawValue();
    const evidence = this.form.controls.evidence;
    evidence.setValue([...evidence.value, { label: optional(label), url: url.trim() }]);
    evidence.markAsDirty();
    const status = this.form.controls.status;
    if (status.value === 'NONE') {
      status.setValue('PLANNED');
      status.markAsDirty();
    }
    this.link.reset({ label: '', url: '' });
  }

  protected removeEvidence(index: number): void {
    if (this.blocked()) {
      return;
    }
    const evidence = this.form.controls.evidence;
    evidence.setValue(evidence.value.filter((_, at) => at !== index));
    evidence.markAsDirty();
    this.previewed.update((shown) =>
      shown === null || shown === index ? null : shown > index ? shown - 1 : shown,
    );
  }

  protected save(): void {
    if (this.blocked() || this.saving()) {
      return;
    }
    revalidateAll(this.form);
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      this.error.set('Some values are not valid. They are marked in the form.');
      return;
    }
    this.saving.set(true);
    this.error.set(null);
    const values = this.form.getRawValue() as MetricValues;
    this.api
      .changeMetric(
        this.productId(),
        this.metric().code,
        requestOf(values, this.current()?.version ?? null),
      )
      .pipe(
        catchError((error) =>
          error instanceof HttpErrorResponse && error.status === 409
            ? this.reload()
            : throwError(() => error),
        ),
        catchError((error) => {
          this.error.set(failureText(saveFailure(this.form, error, this.stale())));
          return EMPTY;
        }),
        finalize(() => this.saving.set(false)),
      )
      .subscribe((saved) => {
        this.load(saved);
        this.changed.emit(saved);
        this.notifier.success(`${this.metric().title} of ${this.productName()} saved.`);
      });
  }

  protected addMeasurement(): void {
    revalidateAll(this.point);
    this.point.markAllAsTouched();
    if (this.point.invalid || this.blocked() || this.measuring()) {
      return;
    }
    const { date, value } = this.point.getRawValue();
    this.measure(
      this.api.recordMeasurement(this.productId(), this.metric().code, date, value!),
      () => {
        this.point.reset({ date, value: null });
        return `Measurement of ${dayText(date)} saved.`;
      },
    );
  }

  protected deleteMeasurement(date: string): void {
    if (this.blocked() || this.measuring()) {
      return;
    }
    this.measure(
      this.api.deleteMeasurement(this.productId(), this.metric().code, date),
      () => `Measurement of ${dayText(date)} deleted.`,
    );
  }

  protected pointError(name: 'date' | 'value'): string {
    const control = this.point.controls[name];
    return name === 'value' && control.hasError('required') ? NUMBER_NEEDED : errorText(control);
  }

  private measure(request: Observable<MetricUse>, done: () => string): void {
    this.measuring.set(true);
    this.measureError.set(null);
    this.measureNote.set(null);
    request.pipe(finalize(() => this.measuring.set(false))).subscribe({
      next: (use) => {
        this.current.set(use);
        if (!this.form.dirty) {
          this.load(use);
        }
        this.changed.emit(use);
        this.measureNote.set(done());
      },
      error: (error) => this.measureError.set(errorMessage(error)),
    });
  }

  private reload(): Observable<never> {
    return this.api.metrics(this.productId()).pipe(
      tap((uses) => {
        const found = uses.find((use) => use.metricCode === this.metric().code) ?? null;
        this.load(found);
        if (found) {
          this.changed.emit(found);
        }
        this.error.set(
          `${this.stale()} The panel now shows their changes: make your change again, then save.`,
        );
      }),
      catchError((error) => {
        this.error.set(`${this.stale()} Their changes could not be loaded: ${errorMessage(error)}`);
        return EMPTY;
      }),
      ignoreElements(),
    );
  }

  private load(use: MetricUse | null): void {
    this.loading = true;
    this.current.set(use);
    this.form.reset(valuesOf(use));
    this.loading = false;
    this.previewed.set(null);
  }
}
