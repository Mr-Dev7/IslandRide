import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { BookingService } from '../../../core/services/booking.service';
import { TouristNotificationDto } from '../../../core/models/booking.models';

@Component({
  selector: 'app-tourist-notifications',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="notifications-page">
      <div class="page-head">
        <div>
          <h1>Trip Notifications & Alerts</h1>
          <p class="muted">Instant updates on bookings, approval statuses, rental handovers, and extensions</p>
        </div>
        <div class="head-actions">
          <button
            type="button"
            class="btn btn-outline"
            (click)="markAllAsRead()"
            [disabled]="markingAll() || unreadCount() === 0"
          >
            {{ markingAll() ? 'Marking read...' : '✓ Mark All as Read' }}
          </button>
        </div>
      </div>

      <div class="tabs-bar">
        <button
          type="button"
          class="tab-btn"
          [class.active]="!unreadOnly()"
          (click)="setFilter(false)"
        >
          All Notifications ({{ notifications().length }})
        </button>
        <button
          type="button"
          class="tab-btn"
          [class.active]="unreadOnly()"
          (click)="setFilter(true)"
        >
          Unread Only
          @if (unreadCount() > 0) {
            <span class="count-pill">{{ unreadCount() }}</span>
          }
        </button>
      </div>

      @if (loading()) {
        <div class="card pad">Loading notifications...</div>
      } @else if (error()) {
        <div class="alert alert-error">{{ error() }}</div>
      } @else if (filteredNotifications().length === 0) {
        <div class="card pad empty-state">
          <h3>No Notifications</h3>
          <p class="muted">
            {{ unreadOnly() ? 'You have caught up with all your rental alerts.' : 'No alerts have been dispatched to your account yet.' }}
          </p>
          <a routerLink="/tourist/bookings" class="btn btn-outline mt-sm">Go to My Bookings</a>
        </div>
      } @else {
        <div class="notifications-list">
          @for (n of filteredNotifications(); track n.publicId) {
            <div
              class="card pad notif-item"
              [class.unread]="!n.isRead"
              (click)="onNotificationClick(n)"
            >
              <div class="notif-main">
                <div class="notif-head">
                  <div class="badge-group">
                    <span class="category-badge" [ngClass]="categoryBadgeClass(n.category)">
                      {{ n.category }}
                    </span>
                    @if (!n.isRead) {
                      <span class="new-dot" title="Unread notification">● New</span>
                    }
                  </div>
                  <span class="time muted small">{{ n.createdAt | date: 'medium' }}</span>
                </div>
                <h3 class="title">{{ n.title }}</h3>
                <p class="body">{{ n.body }}</p>
                @if (n.referenceId) {
                  <span class="ref-link">View Booking: {{ n.referenceId }} →</span>
                }
              </div>

              @if (!n.isRead) {
                <div class="notif-action" (click)="$event.stopPropagation()">
                  <button
                    type="button"
                    class="btn-icon"
                    (click)="markAsRead(n)"
                    title="Mark as read"
                  >
                    ✓
                  </button>
                </div>
              }
            </div>
          }
        </div>
      }
    </div>
  `,
  styles: [`
    .notifications-page { max-width: 900px; margin: 0 auto; }
    .page-head { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 1.25rem; gap: 1rem; flex-wrap: wrap; }
    .page-head h1 { font-size: 1.625rem; font-weight: 700; color: var(--ir-navy); margin: 0 0 0.25rem 0; }
    .muted { color: var(--ir-muted); }
    .small { font-size: 0.8125rem; }
    .card { background: var(--ir-surface); border: 1px solid var(--ir-border); border-radius: var(--ir-radius-md); box-shadow: var(--ir-shadow-sm); }
    .pad { padding: 1.25rem 1.5rem; }
    .btn { padding: 0.5rem 1rem; border-radius: var(--ir-radius-sm); font-weight: 600; cursor: pointer; border: none; font-size: 0.875rem; min-height: 38px; display: inline-flex; align-items: center; justify-content: center; transition: all var(--ir-transition); }
    .btn-outline { background: transparent; border: 1px solid var(--ir-border); color: var(--ir-teal); }
    .btn-outline:hover:not(:disabled) { background: var(--ir-sea-mist); border-color: var(--ir-teal); }
    .btn-outline:disabled { opacity: 0.5; cursor: not-allowed; }
    .btn-icon { background: #e0f2fe; color: #0369a1; border: 1px solid #bae6fd; border-radius: var(--ir-radius-full); width: 32px; height: 32px; display: flex; align-items: center; justify-content: center; cursor: pointer; font-weight: 700; transition: all var(--ir-transition); }
    .btn-icon:hover { background: #0284c7; color: #fff; }
    .tabs-bar { display: flex; gap: 0.5rem; margin-bottom: 1.25rem; border-bottom: 1px solid var(--ir-border); padding-bottom: 0.5rem; }
    .tab-btn { background: transparent; border: none; padding: 0.5rem 0.875rem; font-size: 0.875rem; font-weight: 600; color: var(--ir-charcoal); border-radius: var(--ir-radius-sm); cursor: pointer; display: inline-flex; align-items: center; gap: 0.4rem; transition: all var(--ir-transition); }
    .tab-btn:hover { background: var(--ir-sea-mist); color: var(--ir-navy); }
    .tab-btn.active { background: var(--ir-teal); color: #fff; }
    .count-pill { background: #fee2e2; color: #b91c1c; font-size: 0.75rem; padding: 1px 6px; border-radius: var(--ir-radius-full); font-weight: 700; }
    .tab-btn.active .count-pill { background: #fff; color: var(--ir-teal); }
    .empty-state { text-align: center; padding: 3rem 1.5rem; }
    .empty-state h3 { font-size: 1.25rem; font-weight: 700; color: var(--ir-navy); margin-bottom: 0.5rem; }
    .notifications-list { display: flex; flex-direction: column; gap: 0.75rem; }
    .notif-item { display: flex; justify-content: space-between; align-items: center; cursor: pointer; transition: all var(--ir-transition); border-left: 4px solid transparent; }
    .notif-item:hover { border-color: var(--ir-border); background: #fafbfc; }
    .notif-item.unread { border-left-color: var(--ir-teal); background: #f0fdfa; }
    .notif-main { display: flex; flex-direction: column; gap: 0.35rem; flex: 1; }
    .notif-head { display: flex; justify-content: space-between; align-items: center; }
    .badge-group { display: flex; align-items: center; gap: 0.5rem; }
    .category-badge { font-size: 0.7rem; font-weight: 700; padding: 2px 8px; border-radius: var(--ir-radius-sm); text-transform: uppercase; letter-spacing: 0.04em; }
    .badge-booking { background: #e0f2fe; color: #0369a1; }
    .badge-extension { background: #fef3c7; color: #b45309; }
    .badge-cancel { background: #fee2e2; color: #b91c1c; }
    .badge-status { background: #dcfce7; color: #15803d; }
    .badge-general { background: #f1f5f9; color: var(--ir-charcoal); }
    .new-dot { font-size: 0.75rem; color: var(--ir-teal); font-weight: 700; }
    .title { font-size: 1rem; font-weight: 700; color: var(--ir-navy); margin: 0; }
    .body { font-size: 0.875rem; color: var(--ir-charcoal); margin: 0; line-height: 1.45; }
    .ref-link { font-size: 0.8125rem; color: var(--ir-teal); font-weight: 600; margin-top: 0.2rem; }
    .notif-action { margin-left: 1rem; }
    .alert-error { background: #fee2e2; color: #991b1b; padding: 0.75rem 1rem; border-radius: var(--ir-radius-sm); }
    .mt-sm { margin-top: 0.5rem; }
  `]
})
export class TouristNotificationsComponent implements OnInit {
  private readonly bookingService = inject(BookingService);
  private readonly router = inject(Router);

  notifications = signal<TouristNotificationDto[]>([]);
  unreadOnly = signal<boolean>(false);
  loading = signal<boolean>(true);
  error = signal<string | null>(null);
  markingAll = signal<boolean>(false);

  ngOnInit(): void {
    this.fetchNotifications();
  }

  fetchNotifications(): void {
    this.loading.set(true);
    this.error.set(null);
    this.bookingService.getMyNotifications().subscribe({
      next: (list) => {
        this.notifications.set(list || []);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(err?.error?.detail || err?.message || 'Failed to load notifications.');
        this.loading.set(false);
      },
    });
  }

  setFilter(unread: boolean): void {
    this.unreadOnly.set(unread);
  }

  filteredNotifications(): TouristNotificationDto[] {
    const list = this.notifications();
    if (this.unreadOnly()) {
      return list.filter((n) => !n.isRead);
    }
    return list;
  }

  unreadCount(): number {
    return this.notifications().filter((n) => !n.isRead).length;
  }

  markAsRead(item: TouristNotificationDto): void {
    if (item.isRead) return;
    this.bookingService.markNotificationAsRead(item.publicId).subscribe({
      next: () => {
        this.notifications.update((list) =>
          list.map((n) => (n.publicId === item.publicId ? { ...n, isRead: true } : n))
        );
      },
      error: () => {},
    });
  }

  markAllAsRead(): void {
    if (this.unreadCount() === 0) return;
    this.markingAll.set(true);
    this.bookingService.markAllNotificationsAsRead().subscribe({
      next: () => {
        this.markingAll.set(false);
        this.notifications.update((list) => list.map((n) => ({ ...n, isRead: true })));
      },
      error: () => {
        this.markingAll.set(false);
      },
    });
  }

  onNotificationClick(item: TouristNotificationDto): void {
    if (!item.isRead) {
      this.markAsRead(item);
    }
    if (item.referenceId) {
      this.router.navigate(['/tourist/bookings', item.referenceId]);
    }
  }

  categoryBadgeClass(category: string): string {
    switch (category?.toUpperCase()) {
      case 'BOOKING':
      case 'BOOKING_CONFIRMATION':
        return 'badge-booking';
      case 'BOOKING_EXTENSION':
      case 'EXTENSION_REQUEST':
      case 'EXTENSION_APPROVED':
      case 'EXTENSION_REJECTED':
        return 'badge-extension';
      case 'BOOKING_CANCELLATION':
      case 'CANCELLATION':
        return 'badge-cancel';
      case 'RENTAL_STATUS':
      case 'RENTAL_START':
      case 'RENTAL_COMPLETE':
        return 'badge-status';
      default:
        return 'badge-general';
    }
  }
}
