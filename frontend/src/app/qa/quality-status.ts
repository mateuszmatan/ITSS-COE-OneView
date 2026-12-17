import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { statusLook } from './qa-figures';
import { QualityStatus } from './qa-models';

@Component({
  selector: 'ov-quality-status',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<span class="chip status" [class]="look().tone">{{ look().label }}</span>`,
})
export class QualityStatusChip {
  readonly status = input.required<QualityStatus>();
  protected readonly look = computed(() => statusLook(this.status()));
}
