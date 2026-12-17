import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { OneViewContext } from '@common/context/oneview-context';
import { ADMIN_QA, QA_METRICS } from '../core/sections';
import { LevelBreadcrumb } from '../shared/level-breadcrumb';
import { QaAll } from './qa-all';
import { QaApplication } from './qa-application';
import { QaBusinessService } from './qa-business-service';
import { rangeOf } from './qa-figures';

@Component({
  selector: 'ov-qa-overview',
  imports: [RouterLink, LevelBreadcrumb, QaAll, QaBusinessService, QaApplication],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './qa-overview.html',
  styleUrl: './qa-overview.scss',
})
export class QaOverviewPage {
  readonly range = input<string>();

  protected readonly context = inject(OneViewContext);

  protected readonly section = QA_METRICS;
  protected readonly adminPath = ADMIN_QA.path;
  protected readonly period = computed(() => rangeOf(this.range()));
  protected readonly lineOfBusiness = signal<string | null>(null);
}
