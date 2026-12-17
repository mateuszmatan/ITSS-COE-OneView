import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { rxResource, toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { map } from 'rxjs';
import { OneViewContext } from '@common/context/oneview-context';
import { counted } from '@common/shared/formatting';
import { LoadError } from '@common/ui/load-error';
import { OvLoading } from '@common/ui/loading';
import { OvTab, OvTabs } from '@common/ui/tabs';
import { ADMIN_AGILE } from '../core/sections';
import { KpiCards, KpiItem } from '../shared/kpi-cards';
import { SampleData } from '../shared/sample-data';
import { AgileApi } from './agile-api';
import { dayText, daysUntil, figure, forbidden, notFound, percentText } from './agile-figures';
import { held } from './agile-held';
import { AgileLifecycle } from './agile-lifecycle';
import { AgileAccess, AgileModel, AgileProductDashboard, AssessmentView } from './agile-models';
import { AgileNoAccess } from './agile-no-access';
import { AgileProductNotifications } from './agile-product-notifications';
import { AgileProductOverview } from './agile-product-overview';
import { AgileProductParticipants } from './agile-product-participants';
import { AgileProductQuestionnaire } from './agile-product-questionnaire';
import { AgileProductReports } from './agile-product-reports';
import { AgileProductResults } from './agile-product-results';
import {
  PENDING_CONFIRMATION,
  minimumSentence,
  reportable,
  scoreText,
} from './agile-product-rules';
import { NOT_MAPPED, NO_PILLAR } from './agile-totals';
import { AgileProductMetrics } from './metrics-tab';
import { AgileViewer } from './agile-viewer';
import {
  AssessmentStatusChip,
  frameworkLabel,
  maturityText,
  statusLook,
} from './assessment-status';

export const PRODUCT_TABS: readonly OvTab[] = [
  { key: 'overview', label: 'Overview' },
  { key: 'questionnaire', label: 'Questionnaire' },
  { key: 'participants', label: 'Participants & responses' },
  { key: 'results', label: 'Maturity results' },
  { key: 'reports', label: 'Reports' },
  { key: 'metrics', label: 'Metrics' },
  { key: 'notifications', label: 'Notifications' },
];
export const NOT_SET = 'Not set';

export function statusCard(
  dashboard: AgileProductDashboard,
  model: AgileModel | null = null,
  now: Date = new Date(),
): KpiItem {
  const look = statusLook(dashboard.status, model);
  const current = dashboard.current;
  const waiting = current?.stage === 'REQUESTED' || current?.stage === 'IN_PROGRESS';
  const card: KpiItem = { label: 'Assessment status', value: look.label, tone: look.tone };
  if (!current || !waiting || !current.dueOn) {
    return card;
  }
  const days = daysUntil(current.dueOn, now);
  if (days < 0) {
    return { ...card, hint: `the deadline ${dayText(current.dueOn)} has passed` };
  }
  return {
    ...card,
    hint:
      days === 0
        ? `the deadline is today, ${dayText(current.dueOn)}`
        : `${counted(days, 'day')} to the deadline, ${dayText(current.dueOn)}`,
  };
}

export function lastAssessmentCard(dashboard: AgileProductDashboard): KpiItem {
  const last =
    [dashboard.current, ...dashboard.history].find(
      (assessment) => assessment?.stage === 'COMPLETED',
    ) ?? null;
  return {
    label: 'Last assessment date',
    value: dayText(last?.completedAt),
    hint: last
      ? `maturity ${scoreText(dashboard, last, maturityText)}`
      : 'no assessment completed yet',
  };
}

export function nextDueCard(dashboard: AgileProductDashboard, now: Date = new Date()): KpiItem {
  const next = dashboard.nextAssessmentDueOn;
  const overdue = next !== null && daysUntil(next, now) < 0;
  return {
    label: 'Next assessment due',
    value: dayText(next),
    hint: next
      ? dashboard.settings.validityConfirmed
        ? `${dashboard.settings.validityMonths} months after the last one`
        : `frequency ${PENDING_CONFIRMATION}`
      : 'after the first completed assessment',
    tone: overdue ? 'danger' : 'info',
  };
}

export function summaryCards(
  dashboard: AgileProductDashboard,
  model: AgileModel | null = null,
  now: Date = new Date(),
): KpiItem[] {
  const current = dashboard.current;
  const threshold = current?.thresholdPercent ?? dashboard.settings.participationThreshold;
  return [
    statusCard(dashboard, model, now),
    { label: 'Invited participants', value: figure(current?.invited ?? 0) },
    { label: 'Completed responses', value: figure(current?.responded ?? 0) },
    {
      label: 'Participation rate',
      value: percentText(current?.participationRate),
      hint: `${threshold}% required`,
      tone: current?.thresholdReached ? 'success' : 'info',
    },
    lastAssessmentCard(dashboard),
    nextDueCard(dashboard, now),
  ];
}

export function viewedAssessment(
  dashboard: AgileProductDashboard,
  id: number | null,
): AssessmentView | null {
  if (id === null || id === dashboard.current?.id) {
    return null;
  }
  return dashboard.history.find((assessment) => assessment.id === id) ?? null;
}

export function viewedText(assessment: AssessmentView): string {
  const closed =
    assessment.stage === 'CANCELLED'
      ? `, cancelled on ${dayText(assessment.cancelledAt)}`
      : assessment.completedAt
        ? `, completed on ${dayText(assessment.completedAt)}`
        : '';
  return `You are looking at the assessment requested on ${dayText(assessment.requestedAt)}${closed}. It is shown read-only; nothing can be changed in it.`;
}

export function lifecycleNote(dashboard: AgileProductDashboard): string {
  const current = dashboard.current;
  if (!current) {
    return 'No assessment yet: the steps start when an assessment is requested.';
  }
  if (dashboard.status === 'OVERDUE') {
    return current.stage === 'COMPLETED'
      ? `The assessment is overdue: it was valid until ${dayText(current.validUntil)}. Request a new one.`
      : `The assessment is overdue: its deadline was ${dayText(current.dueOn)}.`;
  }
  switch (current.stage) {
    case 'REQUESTED':
      return 'A system owner of the product starts the assessment and invites the team.';
    case 'IN_PROGRESS':
      if (reportable(current)) {
        return 'Enough people responded: the report can be requested from the agile coaches. Results are shown once it is requested.';
      }
      return current.thresholdReached
        ? `The questionnaire is open. ${minimumSentence(current.minimumResponses)}`
        : `The questionnaire is open. The report can be requested once ${current.thresholdPercent}% of the invited people responded.`;
    case 'REPORT_REQUESTED':
      return 'The report is requested. An agile coach takes the assessment into review.';
    case 'UNDER_REVIEW':
      return 'An agile coach reviews the assessment and uploads the final report.';
    default:
      return 'The final report is uploaded and the assessment is completed.';
  }
}

@Component({
  selector: 'ov-agile-product',
  imports: [
    RouterLink,
    OvLoading,
    LoadError,
    OvTabs,
    KpiCards,
    AgileLifecycle,
    AgileNoAccess,
    AgileProductOverview,
    AgileProductQuestionnaire,
    AgileProductParticipants,
    AgileProductResults,
    AgileProductReports,
    AgileProductMetrics,
    AgileProductNotifications,
    AssessmentStatusChip,
    SampleData,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './agile-product.html',
  styleUrl: './agile-dashboard.scss',
  styles: `
    .read-only-view {
      display: flex;
      flex-wrap: wrap;
      gap: 6px 12px;
      align-items: center;
      justify-content: space-between;
      margin: 0 0 12px;
    }
  `,
})
export class AgileProduct {
  readonly productId = input.required<number>();
  readonly tab = input<string | null>(null);
  readonly access = input<AgileAccess | null>(null);
  readonly model = input<AgileModel | null>(null);

  private readonly api = inject(AgileApi);
  private readonly context = inject(OneViewContext);
  private readonly viewer = inject(AgileViewer);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected readonly adminPath = ADMIN_AGILE.path;
  protected readonly name = computed(() => this.context.application()?.name ?? 'This product');
  protected readonly tabs = PRODUCT_TABS;
  protected readonly notMapped = NOT_MAPPED;
  protected readonly noPillar = NO_PILLAR;
  protected readonly notSet = NOT_SET;

  protected readonly resource = rxResource({
    params: () => ({ productId: this.productId(), viewAs: this.viewer.viewAs() }),
    stream: ({ params }) => this.api.product(params.productId),
  });
  protected readonly data = held<AgileProductDashboard>(
    () => `${this.productId()}/${this.viewer.viewAs() ?? ''}`,
    () => (this.resource.hasValue() ? this.resource.value() : undefined),
  );
  protected readonly denied = computed(() => forbidden(this.resource.error()));
  protected readonly missing = computed(() => notFound(this.resource.error()));

  private readonly viewedId = toSignal(
    this.route.queryParamMap.pipe(
      map((params) => {
        const id = Number(params.get('assessment'));
        return Number.isInteger(id) && id > 0 ? id : null;
      }),
    ),
    { initialValue: null },
  );

  protected readonly selected = computed(() => {
    const tab = this.tab();
    return this.tabs.some((entry) => entry.key === tab) ? tab! : this.tabs[0].key;
  });

  protected readonly viewed = computed(() => {
    const data = this.data();
    return data ? viewedAssessment(data, this.viewedId()) : null;
  });
  protected readonly shown = computed(() => this.viewed() ?? this.data()?.current ?? null);
  protected readonly readOnly = computed(() => this.viewed() !== null);
  protected readonly viewedNote = computed(() => {
    const viewed = this.viewed();
    return viewed ? viewedText(viewed) : '';
  });
  protected readonly ownerEmail = computed(() => this.access()?.user.email ?? null);

  protected readonly cards = computed<KpiItem[]>(() => {
    const data = this.data();
    return data ? summaryCards(data, this.model()) : [];
  });
  protected readonly note = computed(() => {
    const data = this.data();
    return data ? lifecycleNote(data) : '';
  });
  protected readonly framework = computed(() =>
    frameworkLabel(this.data()?.product.framework ?? null, this.model()),
  );

  protected select(key: string): void {
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { tab: key === this.tabs[0].key ? null : key },
      queryParamsHandling: 'merge',
    });
  }

  protected open(id: number | null): void {
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { assessment: id },
      queryParamsHandling: 'merge',
    });
  }

  protected reload(): void {
    this.resource.reload();
  }
}
