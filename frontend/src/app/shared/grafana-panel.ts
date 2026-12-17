import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { DomSanitizer } from '@angular/platform-browser';
import { OvLoading } from '@common/ui/loading';

export const GRAFANA_LOAD_SECONDS = 15;

type PanelState = 'loading' | 'shown' | 'error';

function webAddress(url: string | null | undefined): string | null {
  return url && /^https?:\/\//i.test(url) ? url : null;
}

@Component({
  selector: 'ov-grafana-panel',
  imports: [OvLoading],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'ov-grafana-panel' },
  template: `
    <header class="panel-header">
      <h3 class="panel-title">{{ title() }}</h3>
      @if (dashboard(); as url) {
        <a class="text-link open" [href]="url" target="_blank" rel="noopener">Open in Grafana</a>
      }
    </header>
    @if (frame(); as address) {
      @if (state() === 'error') {
        <div class="body problem" role="alert">
          <p>
            <strong>The Grafana panel did not load.</strong> Grafana did not answer within
            {{ seconds }} seconds.
          </p>
          <div class="problem-actions">
            <button type="button" class="btn btn-outline-primary" (click)="retry()">Retry</button>
            @if (dashboard(); as url) {
              <a class="btn btn-link" [href]="url" target="_blank" rel="noopener"
                >Open in Grafana</a
              >
            }
          </div>
        </div>
      } @else {
        <div class="body frame" [class.loading]="state() === 'loading'">
          @if (state() === 'loading') {
            <div class="waiting" role="status">
              <ov-loading />
              <span>Loading the panel from Grafana…</span>
            </div>
          }
          @if (visible()) {
            @for (turn of [attempt()]; track turn) {
              <iframe
                [src]="address"
                [title]="title() + ' in Grafana'"
                (load)="loaded($event)"
              ></iframe>
            }
          }
        </div>
      }
    } @else {
      <div class="body empty">
        <ng-content>
          <p class="not-configured">No Grafana panel is configured for this chart.</p>
        </ng-content>
      </div>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      min-width: 0;
      border: 1px solid var(--ov-border);
      background: var(--ov-card);
    }

    .panel-header {
      display: flex;
      align-items: baseline;
      justify-content: space-between;
      gap: 8px;
      min-height: 30px;
      padding: 6px 10px 4px;
      border-bottom: 1px solid var(--ov-border);
    }

    .panel-title {
      min-width: 0;
      margin: 0;
      overflow: hidden;
      font-size: 13.5px;
      text-overflow: ellipsis;
      white-space: nowrap;
    }

    .open {
      flex-shrink: 0;
    }

    .body {
      position: relative;
      height: var(--ov-grafana-panel-height, 280px);
      overflow: hidden;
    }

    .empty {
      padding: 8px 10px;
    }

    .not-configured {
      margin: 0;
      color: var(--ov-muted);
    }

    iframe {
      display: block;
      width: 100%;
      height: 100%;
      border: 0;
      background: var(--ov-surface);
    }

    .loading iframe {
      visibility: hidden;
    }

    .waiting {
      position: absolute;
      inset: 0;
      display: flex;
      flex-direction: column;
      gap: 8px;
      color: var(--ov-muted);
      font-size: 12px;

      span {
        padding: 0 10px;
      }
    }

    .problem {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      justify-content: center;
      gap: 8px;
      padding: 10px 12px;
      border-left: 3px solid var(--ov-danger);
      background: var(--ov-danger-bg);
      color: var(--ov-danger);

      p {
        margin: 0;
      }
    }

    .problem-actions {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 6px;
    }
  `,
})
export class GrafanaPanel {
  readonly title = input.required<string>();
  readonly embedUrl = input<string | null>();
  readonly dashboardUrl = input<string | null>();

  private readonly sanitizer = inject(DomSanitizer);

  protected readonly seconds = GRAFANA_LOAD_SECONDS;
  protected readonly state = signal<PanelState>('loading');
  protected readonly attempt = signal(0);
  protected readonly visible = signal(typeof IntersectionObserver === 'undefined');

  protected readonly dashboard = computed(() => webAddress(this.dashboardUrl()));
  protected readonly frame = computed(() => {
    const address = webAddress(this.embedUrl());
    return address ? this.sanitizer.bypassSecurityTrustResourceUrl(address) : null;
  });

  constructor() {
    const element = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
    const seen =
      typeof IntersectionObserver === 'undefined'
        ? undefined
        : new IntersectionObserver((entries) => {
            if (entries.some((entry) => entry.isIntersecting)) {
              this.visible.set(true);
              seen?.disconnect();
            }
          });
    seen?.observe(element);
    inject(DestroyRef).onDestroy(() => seen?.disconnect());

    effect((onCleanup) => {
      this.attempt();
      if (!this.frame() || !this.visible()) {
        return;
      }
      untracked(() => this.state.set('loading'));
      const timer = setTimeout(
        () => this.state.update((state) => (state === 'loading' ? 'error' : state)),
        GRAFANA_LOAD_SECONDS * 1000,
      );
      onCleanup(() => clearTimeout(timer));
    });
  }

  protected loaded(event: Event): void {
    const framed = (event.target as HTMLIFrameElement).getAttribute('src');
    if (framed && this.state() === 'loading') {
      this.state.set('shown');
    }
  }

  protected retry(): void {
    this.attempt.update((turn) => turn + 1);
  }
}
