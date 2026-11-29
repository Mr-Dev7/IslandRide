import { Component, HostListener, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterOutlet, RouterLink, RouterLinkActive, Router } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { PartnerPortalService } from '../../core/services/partner-portal.service';

@Component({
  selector: 'app-partner-layout',
  standalone: true,
  imports: [CommonModule, RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <div class="partner-layout-container" (click)="onContainerClick()">
      <aside class="partner-sidebar" [class.open]="sidebarOpen()">
        <div class="partner-brand">
          <a routerLink="/" class="brand-link" title="Return to IslandRide Marketplace">
            <span class="brand-island">Island</span><span class="brand-ride">Ride</span>
          </a>
          <span class="brand-tag">Partner</span>
        </div>
        <nav class="partner-nav">
          <a routerLink="/partner" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: true }" (click)="closeSidebar()">
            <span class="nav-item-icon">📊</span> Dashboard
          </a>
          <a routerLink="/partner/fleet" routerLinkActive="active" (click)="closeSidebar()">
            <span class="nav-item-icon">🛵</span> Fleet Inventory
          </a>
          <a routerLink="/partner/cabs" routerLinkActive="active" (click)="closeSidebar()">
            <span class="nav-item-icon">🚖</span> Cabs & Drivers
          </a>
          <a routerLink="/partner/bookings" routerLinkActive="active" (click)="closeSidebar()">
            <span class="nav-item-icon">📅</span> Bookings & Handovers
          </a>
          <a routerLink="/partner/calendar" routerLinkActive="active" (click)="closeSidebar()">
            <span class="nav-item-icon">📍</span> Hubs & Availability
          </a>
          <a routerLink="/partner/extensions" routerLinkActive="active" (click)="closeSidebar()">
            <span class="nav-item-icon">⏳</span> Extension Requests
          </a>
          <a routerLink="/partner/financials" routerLinkActive="active" (click)="closeSidebar()">
            <span class="nav-item-icon">💰</span> Ledger & Payouts
          </a>
          <a routerLink="/partner/profile" routerLinkActive="active" (click)="closeSidebar()">
            <span class="nav-item-icon">🏢</span> Business & KYC
          </a>
          <a routerLink="/partner/notifications" routerLinkActive="active" (click)="closeSidebar()" class="nav-notif-link">
            <span class="notif-label-group">
              <span class="nav-item-icon">🔔</span> Notifications
            </span>
            @if (unreadCount() > 0) {
              <span class="nav-badge">{{ unreadCount() }}</span>
            }
          </a>
        </nav>
      </aside>

      @if (sidebarOpen()) {
        <div class="sidebar-backdrop" (click)="closeSidebar()"></div>
      }

      <div class="partner-main">
        <header class="partner-topbar">
          <div class="topbar-left">
            <button type="button" class="btn-sidebar-toggle" (click)="toggleSidebar($event)" aria-label="Toggle navigation menu">
              ☰
            </button>
            <span class="hub-label">Andaman Fleet Operations</span>
          </div>
          <div class="topbar-right">
            <a routerLink="/partner/notifications" class="topbar-bell" title="Notifications">
              🔔
              @if (unreadCount() > 0) {
                <span class="bell-badge">{{ unreadCount() }}</span>
              }
            </a>

            <!-- User Profile Dropdown -->
            <div class="user-menu-wrapper" (click)="$event.stopPropagation()">
              <button
                type="button"
                class="user-profile-btn"
                [class.active]="userDropdownOpen()"
                (click)="toggleUserDropdown($event)"
                aria-haspopup="true"
                [attr.aria-expanded]="userDropdownOpen()"
              >
                <span class="user-avatar-badge">{{ userInitials() }}</span>
                <span class="user-name-text">{{ authService.currentUser()?.firstName || 'Partner' }}</span>
                <svg class="dropdown-chevron" [class.rotate]="userDropdownOpen()" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                  <polyline points="6 9 12 15 18 9"></polyline>
                </svg>
              </button>

              @if (userDropdownOpen()) {
                <div class="user-dropdown-menu">
                  <div class="dropdown-user-header">
                    <span class="dropdown-user-name">{{ authService.currentUser()?.firstName }} {{ authService.currentUser()?.lastName }}</span>
                    <span class="dropdown-user-email">{{ authService.currentUser()?.email || authService.currentUser()?.phone }}</span>
                    <span class="dropdown-user-role">Verified Partner</span>
                  </div>
                  <div class="dropdown-divider"></div>
                  <a routerLink="/partner/profile" class="dropdown-item" (click)="closeUserDropdown()">
                    <span class="item-icon">🏢</span> Business Profile & KYC
                  </a>
                  <a routerLink="/partner/financials" class="dropdown-item" (click)="closeUserDropdown()">
                    <span class="item-icon">💰</span> Financials & Payouts
                  </a>
                  <a routerLink="/" class="dropdown-item" (click)="closeUserDropdown()">
                    <span class="item-icon">🏝️</span> Public Marketplace
                  </a>
                  <div class="dropdown-divider"></div>
                  <button type="button" class="dropdown-item signout-item" (click)="logout()">
                    <span class="item-icon">🚪</span> Sign Out
                  </button>
                </div>
              }
            </div>
          </div>
        </header>
        <main class="partner-content">
          <router-outlet></router-outlet>
        </main>
      </div>
    </div>
  `,
  styles: [`
    .partner-layout-container {
      display: flex;
      min-height: 100vh;
      background: var(--ir-bg-canvas, #f8fafc);
      width: 100%;
      max-width: 100vw;
      overflow-x: hidden;
    }
    .partner-sidebar {
      width: 250px;
      background: var(--ir-navy, #0f172a);
      color: #f8fafc;
      padding: 1.5rem 1rem;
      display: flex;
      flex-direction: column;
      flex-shrink: 0;
      transition: transform 0.25s ease;
      z-index: 100;
      box-sizing: border-box;
    }
    .partner-brand {
      display: flex;
      align-items: center;
      gap: 0.4rem;
      font-size: 1.35rem;
      font-weight: 700;
      margin-bottom: 2rem;
      padding-bottom: 0.75rem;
      border-bottom: 1px solid rgba(255, 255, 255, 0.1);
    }
    .brand-link {
      text-decoration: none;
      display: inline-flex;
      align-items: center;
    }
    .brand-island { color: #ffffff; }
    .brand-ride { color: var(--ir-teal, #16b8a6); }
    .brand-tag {
      font-size: 0.6875rem;
      text-transform: uppercase;
      letter-spacing: 0.05em;
      background: rgba(22, 184, 166, 0.2);
      color: var(--ir-teal, #16b8a6);
      padding: 2px 7px;
      border-radius: 4px;
      font-weight: 700;
    }
    .partner-nav { display: flex; flex-direction: column; gap: 0.35rem; }
    .partner-nav a {
      color: #cbd5e1;
      padding: 0.625rem 0.85rem;
      border-radius: 6px;
      font-size: 0.875rem;
      font-weight: 500;
      display: flex;
      align-items: center;
      gap: 0.5rem;
      text-decoration: none;
      transition: all 0.15s ease;
      min-height: 40px;
      box-sizing: border-box;
    }
    .partner-nav a:hover {
      background: rgba(255, 255, 255, 0.08);
      color: #ffffff;
    }
    .partner-nav a.active {
      background: var(--ir-teal, #16b8a6);
      color: #ffffff;
      font-weight: 600;
    }
    .nav-item-icon { font-size: 1rem; }
    .notif-label-group {
      display: flex;
      align-items: center;
      gap: 0.5rem;
      flex: 1;
    }
    .nav-badge {
      background: #ef4444;
      color: #ffffff;
      font-size: 0.6875rem;
      font-weight: 700;
      padding: 1px 6px;
      border-radius: 9999px;
      margin-left: auto;
    }
    .partner-main {
      flex: 1;
      display: flex;
      flex-direction: column;
      min-width: 0;
    }
    .partner-topbar {
      height: 60px;
      background: #ffffff;
      border-bottom: 1px solid var(--ir-border, #e2e8f0);
      padding: 0 1.5rem;
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 1rem;
      position: sticky;
      top: 0;
      z-index: 50;
      box-sizing: border-box;
    }
    .topbar-left { display: flex; align-items: center; gap: 1rem; }
    .btn-sidebar-toggle {
      display: none;
      background: none;
      border: none;
      font-size: 1.35rem;
      cursor: pointer;
      color: var(--ir-navy, #0f172a);
      width: 44px;
      height: 44px;
      align-items: center;
      justify-content: center;
    }
    .hub-label {
      font-size: 0.8125rem;
      color: var(--ir-navy, #0f172a);
      font-weight: 600;
      padding: 3px 10px;
      border-radius: 999px;
      border: 1px solid #c2e0d8;
      background: #f0fdfa;
      white-space: nowrap;
    }
    .topbar-right { display: flex; align-items: center; gap: 1rem; }
    .topbar-bell {
      position: relative;
      font-size: 1.15rem;
      cursor: pointer;
      text-decoration: none;
      padding: 8px;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      min-width: 44px;
      min-height: 44px;
      box-sizing: border-box;
    }
    .bell-badge {
      position: absolute;
      top: 4px;
      right: 4px;
      background: #ef4444;
      color: #ffffff;
      font-size: 0.65rem;
      font-weight: 800;
      padding: 1px 5px;
      border-radius: 9999px;
    }

    /* User Profile Dropdown */
    .user-menu-wrapper { position: relative; }
    .user-profile-btn {
      display: inline-flex;
      align-items: center;
      gap: 0.5rem;
      height: 38px;
      padding: 0 0.625rem 0 0.375rem;
      background: #f8fafc;
      border: 1px solid #cbd5e1;
      border-radius: 9999px;
      cursor: pointer;
      transition: all 0.15s ease;
      box-sizing: border-box;
    }
    .user-profile-btn:hover,
    .user-profile-btn.active {
      background: #ffffff;
      border-color: var(--ir-teal, #16b8a6);
      box-shadow: 0 0 0 2px rgba(22, 184, 166, 0.12);
    }
    .user-avatar-badge {
      width: 28px;
      height: 28px;
      border-radius: 50%;
      background: var(--ir-navy, #0f172a);
      color: #ffffff;
      font-size: 0.75rem;
      font-weight: 700;
      display: flex;
      align-items: center;
      justify-content: center;
    }
    .user-name-text {
      font-size: 0.8125rem;
      font-weight: 600;
      color: #1e293b;
      max-width: 110px;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }
    .dropdown-chevron {
      width: 13px;
      height: 13px;
      color: #64748b;
      transition: transform 0.2s ease;
    }
    .dropdown-chevron.rotate { transform: rotate(180deg); }

    .user-dropdown-menu {
      position: absolute;
      top: calc(100% + 8px);
      right: 0;
      width: 240px;
      background: #ffffff;
      border: 1px solid #e2e8f0;
      border-radius: 12px;
      box-shadow: 0 10px 25px -5px rgba(0, 0, 0, 0.1), 0 8px 10px -6px rgba(0, 0, 0, 0.08);
      padding: 0.5rem 0;
      z-index: 1000;
      animation: fadeInDown 0.15s ease-out;
    }
    @keyframes fadeInDown {
      from { opacity: 0; transform: translateY(-6px); }
      to { opacity: 1; transform: translateY(0); }
    }
    .dropdown-user-header {
      padding: 0.625rem 1rem;
      display: flex;
      flex-direction: column;
      gap: 0.2rem;
    }
    .dropdown-user-name {
      font-size: 0.875rem;
      font-weight: 700;
      color: #0f172a;
    }
    .dropdown-user-email {
      font-size: 0.75rem;
      color: #64748b;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }
    .dropdown-user-role {
      font-size: 0.6875rem;
      font-weight: 600;
      color: #0f766e;
      background: #f0fdfa;
      padding: 2px 6px;
      border-radius: 4px;
      width: fit-content;
      margin-top: 2px;
      border: 1px solid #ccfbf1;
    }
    .dropdown-divider {
      height: 1px;
      background: #f1f5f9;
      margin: 0.35rem 0;
    }
    .dropdown-item {
      display: flex;
      align-items: center;
      gap: 0.625rem;
      padding: 0.5rem 1rem;
      color: #334155;
      font-size: 0.8125rem;
      font-weight: 500;
      text-decoration: none;
      cursor: pointer;
      background: none;
      border: none;
      width: 100%;
      text-align: left;
      box-sizing: border-box;
      transition: background-color 0.15s ease;
    }
    .dropdown-item:hover {
      background: #f8fafc;
      color: var(--ir-teal, #16b8a6);
    }
    .signout-item { color: #dc2626; font-weight: 600; }
    .signout-item:hover { background: #fef2f2; color: #b91c1c; }

    .partner-content {
      padding: 1.75rem;
      flex: 1;
      max-width: 1440px;
      width: 100%;
      margin: 0 auto;
      box-sizing: border-box;
    }

    @media (max-width: 860px) {
      .btn-sidebar-toggle { display: flex; }
      .partner-sidebar {
        position: fixed;
        top: 0;
        bottom: 0;
        left: 0;
        transform: translateX(-100%);
        box-shadow: 4px 0 20px rgba(0, 0, 0, 0.25);
      }
      .partner-sidebar.open {
        transform: translateX(0);
      }
      .sidebar-backdrop {
        position: fixed;
        inset: 0;
        background: rgba(15, 23, 42, 0.6);
        z-index: 90;
      }
      .partner-content { padding: 1rem; }
      .partner-topbar { padding: 0 1rem; }
    }
  `]
})
export class PartnerLayoutComponent implements OnInit {
  readonly authService = inject(AuthService);
  private readonly portalService = inject(PartnerPortalService);
  private readonly router = inject(Router);

  sidebarOpen = signal(false);
  unreadCount = signal(0);
  userDropdownOpen = signal(false);

  readonly userInitials = computed(() => {
    const u = this.authService.currentUser();
    if (!u) return 'P';
    const f = u.firstName?.trim()?.charAt(0) || '';
    const l = u.lastName?.trim()?.charAt(0) || '';
    if (f || l) return (f + l).toUpperCase();
    return u.email?.substring(0, 2).toUpperCase() || 'P';
  });

  ngOnInit(): void {
    this.portalService.getUnreadNotificationsCount().subscribe({
      next: (res) => this.unreadCount.set(res.unreadCount),
      error: () => {},
    });
  }

  onContainerClick(): void {
    if (this.userDropdownOpen()) {
      this.userDropdownOpen.set(false);
    }
  }

  toggleSidebar(event?: Event): void {
    if (event) event.stopPropagation();
    this.sidebarOpen.update((v) => !v);
  }

  closeSidebar(): void {
    this.sidebarOpen.set(false);
  }

  toggleUserDropdown(event?: Event): void {
    if (event) event.stopPropagation();
    this.userDropdownOpen.update((v) => !v);
  }

  closeUserDropdown(): void {
    this.userDropdownOpen.set(false);
  }

  logout(): void {
    this.closeUserDropdown();
    this.authService.logout().subscribe({
      next: () => this.router.navigate(['/']),
      error: () => this.router.navigate(['/'])
    });
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    this.userDropdownOpen.set(false);
    this.sidebarOpen.set(false);
  }
}
