import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { uniqueId } from '@common/ui/form-field';
import { LoadError } from '@common/ui/load-error';
import { OvLoading } from '@common/ui/loading';
import { AgileApi } from './agile-api';
import { AgileDocuments } from './agile-downloads';
import { held } from './agile-held';
import { AgileModel, AgileProductDashboard, NotificationView } from './agile-models';
import {
  DELIVERIES,
  DELIVERY_NOTE,
  NOTIFICATION_KINDS,
  documentsReason,
  momentText,
  notificationsReason,
} from './agile-product-rules';

export function newestNotificationsFirst(list: readonly NotificationView[]): NotificationView[] {
  return [...list].sort(
    (a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime() || b.id - a.id,
  );
}

export function kindLabel(notification: NotificationView): string {
  return NOTIFICATION_KINDS[notification.kind] ?? notification.kind;
}

export function deliveryOf(notification: NotificationView): { label: string; tone: string } {
  return DELIVERIES[notification.delivery] ?? { label: notification.delivery, tone: 'neutral' };
}

@Component({
  selector: 'ov-agile-product-notifications',
  imports: [OvLoading, LoadError, AgileDocuments],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: './agile-product-tabs.scss',
  template: `
    @let d = dashboard();
    <section class="card notifications">
      <header class="card-header">
        <h2>Notifications</h2>
        @if (list(); as entries) {
          <span class="muted">{{ entries.length }}</span>
        }
      </header>
      @if (blocked(); as reason) {
        <p class="locked notifications-blocked">{{ reason }}</p>
      } @else {
        <div class="banner warning delivery-note" role="note">
          <span class="banner-text">{{ deliveryNote }}</span>
        </div>
        @if (resource.error(); as failure) {
          <ov-load-error what="The notifications" [error]="failure" (retry)="resource.reload()" />
        } @else if (list(); as entries) {
          @if (resource.isLoading()) {
            <ov-loading />
          }
          @if (entries.length === 0) {
            <p class="empty">No notification was prepared for {{ d.product.name }} yet.</p>
          } @else {
            <ul class="notification-list">
              @for (entry of entries; track entry.id) {
                <li class="notification" [class.open]="isOpen(entry.id)">
                  <div class="notification-head">
                    <span class="chip neutral kind">{{ kind(entry) }}</span>
                    <strong class="subject">{{ entry.subject }}</strong>
                    <span class="chip delivery" [class]="delivery(entry).tone">
                      {{ delivery(entry).label }}
                    </span>
                    <span class="muted time">{{ moment(entry.createdAt) }}</span>
                  </div>
                  <p class="addresses">
                    <span class="to">To {{ entry.recipient }}</span>
                    @if (entry.copyTo) {
                      <span class="cc">Cc {{ entry.copyTo }}</span>
                    }
                    @if (entry.createdBy) {
                      <span class="by muted">prepared by {{ entry.createdBy }}</span>
                    }
                  </p>
                  @if (entry.delivery !== 'SENT' && entry.deliveryDetail) {
                    <p class="reason blocked delivery-detail">{{ entry.deliveryDetail }}</p>
                  }
                  <button
                    type="button"
                    class="btn btn-link toggle"
                    [attr.aria-expanded]="isOpen(entry.id)"
                    [attr.aria-controls]="ids + '-' + entry.id"
                    (click)="toggle(entry.id)"
                  >
                    {{ isOpen(entry.id) ? 'Hide the text' : 'Show the text' }}
                  </button>
                  @if (isOpen(entry.id)) {
                    <div class="body" [id]="ids + '-' + entry.id">
                      <pre class="text">{{ entry.body }}</pre>
                      @if (entry.attachments.length) {
                        @if (entry.assessmentId !== null) {
                          <ov-agile-documents
                            label="Attachments"
                            [assessmentId]="entry.assessmentId"
                            [kinds]="entry.attachments"
                            [blocked]="attachmentsBlocked(entry)"
                          />
                        }
                      }
                    </div>
                  }
                </li>
              }
            </ul>
          }
        } @else {
          <ov-loading />
        }
      }
    </section>
  `,
  styles: `
    .delivery-note {
      margin: 0 0 10px;
    }

    .notification-list {
      display: grid;
      gap: 8px;
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .notification {
      padding: 8px 10px;
      border: 1px solid var(--ov-border);
    }

    .notification-head {
      display: flex;
      flex-wrap: wrap;
      gap: 4px 8px;
      align-items: baseline;

      .time {
        margin-left: auto;
        font-size: 12px;
      }
    }

    .addresses {
      display: flex;
      flex-wrap: wrap;
      gap: 2px 12px;
      margin: 4px 0 0;
      font-size: 12px;
      overflow-wrap: anywhere;
    }

    .toggle {
      padding: 0;
      font-size: 12px;
    }

    .text {
      margin: 6px 0 8px;
      padding: 8px;
      background: var(--ov-surface);
      font-family: inherit;
      font-size: 12.5px;
      white-space: pre-wrap;
      overflow-wrap: anywhere;
    }
  `,
})
export class AgileProductNotifications {
  readonly dashboard = input.required<AgileProductDashboard>();
  readonly model = input<AgileModel | null>(null);

  private readonly api = inject(AgileApi);

  protected readonly ids = uniqueId('ov-agile-notification');
  protected readonly deliveryNote = DELIVERY_NOTE;
  protected readonly kind = kindLabel;
  protected readonly delivery = deliveryOf;
  protected readonly moment = momentText;
  private readonly opened = signal<ReadonlySet<number>>(new Set());

  protected readonly blocked = computed(() => notificationsReason(this.dashboard(), this.model()));

  protected readonly resource = rxResource({
    params: () =>
      this.blocked() === null
        ? { id: this.dashboard().product.productId, dashboard: this.dashboard() }
        : undefined,
    stream: ({ params }) => this.api.notifications(params.id),
  });
  private readonly loaded = held<NotificationView[]>(
    () => String(this.dashboard().product.productId),
    () => (this.resource.hasValue() ? this.resource.value() : undefined),
  );
  protected readonly list = computed(() => {
    const loaded = this.loaded();
    return loaded ? newestNotificationsFirst(loaded) : undefined;
  });

  protected isOpen(id: number): boolean {
    return this.opened().has(id);
  }

  protected toggle(id: number): void {
    this.opened.update((opened) => {
      const next = new Set(opened);
      if (next.has(id)) {
        next.delete(id);
      } else {
        next.add(id);
      }
      return next;
    });
  }

  protected attachmentsBlocked(entry: NotificationView): string | null {
    const dashboard = this.dashboard();
    const assessment =
      [dashboard.current, ...dashboard.history].find((row) => row?.id === entry.assessmentId) ??
      null;
    return documentsReason(dashboard, assessment, this.model());
  }
}
