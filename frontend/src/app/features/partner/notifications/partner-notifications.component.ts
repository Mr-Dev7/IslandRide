import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { PartnerPortalService } from '../../../core/services/partner-portal.service';
import { NotificationDto } from '../../../core/models/partner.models';

@Component({
  selector: 'app-partner-notifications',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="notifications-page">
      <div class="page-header">
        <div>
          <h2>Operational Notifications & Inbox</h2>
          <p class="muted">
            Stay updated with real-time rental booking requests, extension applications, moderation status, and daily payout settlements.
          </p>
        </div>
        <div class="actions-header">
          <button
            type="button"
            class="ir-btn ir-btn-outline"
            [disabled]="loading() || notifications().length === 0"
            (click)="markAllRead()"
          >
            Mark All as Read
          </button>
        </div>
      </div>

      <!-- Loading State -->
      @if (loading()) {
        <div class="state-card">
          <div class="spinner"></div>
          <p>Loading notification inbox...</p>
        </div>
      }

      <!-- Error State -->
      @if (error()) {
        <div class="alert-banner alert-critical">
          <span>{{ error() }}</span>
          <button class="ir-btn ir-btn-sm ir-btn-outline" (click)="loadNotifications()">Retry</button>
        </div>
      }

      @if (!loading() && notifications().length === 0) {
        <div class="state-card empty-card">
          <p class="muted">No notifications in your partner inbox yet.</p>
        </div>
      }

      <!-- Notifications List -->
      @if (!loading() && notifications().length > 0) {
        <div class="notif-list">
          @for (n of notifications(); track n.publicId) {
            <div class="notif-item" [class.notif-unread]="!n.isRead">
              <div class="notif-left">
                <span class="cat-badge" [ngClass]="'cat-' + (n.category || 'general').toLowerCase()">
                  {{ formatCategory(n.category) }}
                </span>
                <div class="notif-content">
                  <div class="notif-title-row">
                    <h4>{{ n.title }}</h4>
                    <span class="notif-time">{{ n.createdAt | date:'medium' }}</span>
                  </div>
                  <p class="notif-body">{{ n.body }}</p>
                </div>
              </div>
              <div class="notif-right">
                @if (!n.isRead) {
                  <button
                    type="button"
                    class="btn-mark-read"
                    (click)="markRead(n.publicId)"
                    title="Mark as read"
                  >
                    ✓ Mark Read
                  </button>
                } @else {
                  <span class="read-indicator">Read</span>
                }
              </div>
            </div>
          }
        </div>
      }
    </div>
  `,
  styles: [`
    .notifications-page {
      max-width: 900px;
      margin: 0 auto;
      display: flex;
      flex-direction: column;
      gap: 1.5rem;
    }
    .page-header {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      gap: 1rem;
      flex-wrap: wrap;
    }
    .page-header h2 {
      font-size: 1.625rem;
      font-weight: 700;
      color: var(--ir-navy);
      margin: 0 0 0.25rem 0;
    }
    .notif-list {
      display: flex;
      flex-direction: column;
      gap: 0.75rem;
    }
    .notif-item {
      background: var(--ir-surface);
      border: 1px solid var(--ir-border);
      border-radius: var(--ir-radius-md);
      padding: 1rem 1.25rem;
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      gap: 1rem;
      box-shadow: var(--ir-shadow-sm);
      transition: background 0.15s ease;
    }
    .notif-unread {
      background: #f0fdfa;
      border-left: 4px solid var(--ir-teal);
    }
    .notif-left {
      display: flex;
      gap: 1rem;
      align-items: flex-start;
      flex: 1;
    }
    .cat-badge {
      font-size: 0.7rem;
      font-weight: 700;
      text-transform: uppercase;
      padding: 0.25rem 0.5rem;
      border-radius: 4px;
      white-space: nowrap;
      letter-spacing: 0.04em;
    }
    .cat-booking { background: #e0f2fe; color: #0369a1; }
    .cat-booking_extension { background: #fef3c7; color: #92400e; }
    .cat-business_kyc { background: #fce7f3; color: #9d174d; }
    .cat-finance { background: #dcfce7; color: #15803d; }
    .cat-general { background: #f1f5f9; color: #475569; }
    .notif-content {
      display: flex;
      flex-direction: column;
      gap: 0.25rem;
      flex: 1;
    }
    .notif-title-row {
      display: flex;
      justify-content: space-between;
      align-items: baseline;
      gap: 0.5rem;
      flex-wrap: wrap;
    }
    .notif-title-row h4 {
      margin: 0;
      font-size: 1rem;
      font-weight: 700;
      color: var(--ir-navy);
    }
    .notif-time {
      font-size: 0.75rem;
      color: var(--ir-muted);
    }
    .notif-body {
      margin: 0;
      font-size: 0.875rem;
      color: #334155;
      line-height: 1.4;
    }
    .notif-right {
      display: flex;
      align-items: center;
    }
    .btn-mark-read {
      background: #e2e8f0;
      border: none;
      padding: 0.35rem 0.65rem;
      border-radius: 4px;
      font-size: 0.75rem;
      font-weight: 600;
      color: #334155;
      cursor: pointer;
    }
    .btn-mark-read:hover { background: #cbd5e1; }
    .read-indicator {
      font-size: 0.75rem;
      color: var(--ir-muted);
    }
    .alert-banner {
      padding: 0.75rem 1rem;
      border-radius: 6px;
      display: flex;
      justify-content: space-between;
      align-items: center;
      font-size: 0.875rem;
    }
    .alert-critical { background: #fee2e2; color: #991b1b; }
    .state-card {
      background: #ffffff;
      padding: 3rem;
      text-align: center;
      border-radius: 8px;
      border: 1px solid var(--ir-border);
    }
    .spinner {
      width: 32px;
      height: 32px;
      border: 3px solid #cbd5e1;
      border-top-color: var(--ir-teal);
      border-radius: 50%;
      animation: spin 0.8s linear infinite;
      margin: 0 auto 1rem;
    }
    @keyframes spin { to { transform: rotate(360deg); } }
  `],
})
export class PartnerNotificationsComponent implements OnInit {
  private readonly portalService = inject(PartnerPortalService);

  notifications = signal<NotificationDto[]>([]);
  loading = signal<boolean>(true);
  error = signal<string | null>(null);

  ngOnInit(): void {
    this.loadNotifications();
  }

  loadNotifications(): void {
    this.loading.set(true);
    this.error.set(null);
    this.portalService.getNotifications().subscribe({
      next: (data) => {
        this.notifications.set(data);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(err.error?.detail || 'Failed to load notifications.');
        this.loading.set(false);
      },
    });
  }

  markRead(publicId: string): void {
    this.portalService.markNotificationRead(publicId).subscribe({
      next: () => {
        this.notifications.update((list) =>
          list.map((n) => (n.publicId === publicId ? { ...n, isRead: true } : n))
        );
      },
    });
  }

  markAllRead(): void {
    this.portalService.markAllNotificationsRead().subscribe({
      next: () => {
        this.notifications.update((list) => list.map((n) => ({ ...n, isRead: true })));
      },
    });
  }

  formatCategory(category?: string): string {
    if (!category) return 'General';
    switch (category) {
      case 'BOOKING': return 'Booking';
      case 'BOOKING_EXTENSION': return 'Extension';
      case 'BUSINESS_KYC': return 'KYC / Moderation';
      case 'FINANCE': return 'Payout';
      default: return category;
    }
  }
}
