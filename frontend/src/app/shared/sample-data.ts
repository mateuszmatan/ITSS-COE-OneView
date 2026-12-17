import { ChangeDetectionStrategy, Component } from '@angular/core';

@Component({
  selector: 'ov-sample-data',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'banner sample-data', role: 'note' },
  template: `
    <span class="banner-text">
      <strong>Sample data.</strong> These figures are examples that show how the page works; they
      are not production metrics.
      <span class="more"><ng-content /></span>
    </span>
  `,
  styles: `
    .more {
      display: block;

      &:empty {
        display: none;
      }
    }
  `,
})
export class SampleData {}
