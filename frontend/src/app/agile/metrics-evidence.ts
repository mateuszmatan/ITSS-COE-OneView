import { ChangeDetectionStrategy, Component, computed, inject, input, output } from '@angular/core';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { MetricEvidence, embedUrl, evidenceText, linkType } from './metrics-rules';

export const PREVIEW_NOTE =
  'If the preview stays empty, the system does not allow embedding or asks you to sign in first.';

@Component({
  selector: 'ov-agile-metric-evidence',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <a
      class="evidence"
      [href]="evidence().url"
      target="_blank"
      rel="noopener noreferrer"
      [title]="evidence().url"
      ><span class="type">{{ type() }}</span
      >&ngsp;<span class="label">{{ label() }}</span></a
    >
  `,
  styles: `
    :host {
      display: inline-block;
      max-width: 100%;
      min-width: 0;
    }

    .evidence {
      display: inline-flex;
      max-width: 100%;
      border: 1px solid var(--ov-border);
      color: var(--ov-primary);
      font-size: 12px;
      line-height: 20px;
      text-decoration: none;

      &:hover .label,
      &:focus-visible .label {
        text-decoration: underline;
      }
    }

    .type {
      flex: none;
      padding: 0 6px;
      background: var(--ov-info-bg);
      color: var(--ov-info);
      font-size: 11px;
      font-weight: 600;
    }

    .label {
      min-width: 0;
      padding: 0 6px;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }
  `,
})
export class MetricEvidenceLink {
  readonly evidence = input.required<MetricEvidence>();

  protected readonly type = computed(() => linkType(this.evidence().url));
  protected readonly label = computed(() => evidenceText(this.evidence()));
}

@Component({
  selector: 'ov-agile-metric-preview',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (address(); as embedded) {
      <div class="frame">
        <iframe
          [src]="embedded"
          [title]="'Preview of ' + label()"
          loading="lazy"
          referrerpolicy="no-referrer"
          sandbox="allow-scripts allow-same-origin allow-forms allow-popups"
          allowfullscreen
        ></iframe>
      </div>
      <p class="note">
        {{ note }}
        <a [href]="evidence().url" target="_blank" rel="noopener noreferrer">Open in a new tab</a>
        <button type="button" class="text-link hide" (click)="closed.emit()">Hide preview</button>
      </p>
    }
  `,
  styles: `
    :host {
      display: block;
      margin-top: 8px;
    }

    .frame {
      border: 1px solid var(--ov-border);
      background: var(--ov-surface);
    }

    iframe {
      display: block;
      width: 100%;
      height: 340px;
      border: 0;
    }

    .note {
      display: flex;
      flex-wrap: wrap;
      gap: 4px 12px;
      align-items: baseline;
      margin: 4px 0 0;
      color: var(--ov-muted);
      font-size: 12px;
    }
  `,
})
export class MetricPreview {
  readonly evidence = input.required<MetricEvidence>();
  readonly closed = output<void>();

  private readonly sanitizer = inject(DomSanitizer);

  protected readonly note = PREVIEW_NOTE;
  protected readonly label = computed(() => evidenceText(this.evidence()));
  protected readonly address = computed<SafeResourceUrl | null>(() => {
    const url = embedUrl(this.evidence().url);
    return url ? this.sanitizer.bypassSecurityTrustResourceUrl(url) : null;
  });
}
