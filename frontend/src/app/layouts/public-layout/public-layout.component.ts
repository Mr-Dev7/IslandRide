import { Component, HostListener, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterOutlet, RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { IslandContextService } from '../../core/services/island-context.service';

@Component({
  selector: 'app-public-layout',
  standalone: true,
  imports: [CommonModule, RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <div class="public-layout-container" (click)="onContainerClick()">
      <header class="public-header">
        <div class="header-inner">
          <!-- 1. IslandRide Logo & 2. Island Location Selector -->
          <div class="header-brand-group">
            <a routerLink="/" class="logo" (click)="closeMobileMenu()">
              <span class="logo-island">Island</span><span class="logo-ride">Ride</span>
              <span class="badge-geo">Andaman & Nicobar</span>
            </a>

            <!-- 2. Island / Location Selector -->
            <div class="header-location-selector" title="Select operating island hub" (click)="$event.stopPropagation()">
              <svg class="loc-pin" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"></path>
                <circle cx="12" cy="10" r="3"></circle>
              </svg>
              <select
                [value]="selectedIslandId() ?? ''"
                (change)="onIslandSelect($event)"
                class="island-select"
                aria-label="Operating Island"
              >
                <option value="">All Andaman</option>
                @for (isl of islands(); track isl.id) {
                  <option [value]="isl.id">{{ isl.displayAlias || isl.name }}</option>
                }
              </select>
              <svg class="chevron-down" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <polyline points="6 9 12 15 18 9"></polyline>
              </svg>
            </div>
          </div>

          <!-- Desktop Navigation: Items 3 through 10 -->
          <nav class="desktop-nav" aria-label="Main Navigation">
            <!-- 3. Shops -->
            <a routerLink="/shops" class="nav-link" routerLinkActive="active">Shops</a>

            <!-- 4. Vehicle Rentals -->
            <a routerLink="/rentals" class="nav-link" routerLinkActive="active">
              <span class="label-full">Vehicle Rentals</span>
              <span class="label-short">Rentals</span>
            </a>

            <!-- 5. Cabs & Group Transport -->
            <a routerLink="/cabs" class="nav-link" routerLinkActive="active">
              <span class="label-full">Cabs & Group Transport</span>
              <span class="label-short">Cabs</span>
            </a>

            <!-- 6. Guides -->
            <a routerLink="/guides" class="nav-link" routerLinkActive="active">Guides</a>

            <!-- 7. Events -->
            <a routerLink="/events" class="nav-link" routerLinkActive="active">Events</a>

            <!-- 8. Tourist Bookings (if authenticated tourist) -->
            @if (authService.isAuthenticated() && authService.isTourist()) {
              <a routerLink="/tourist/bookings" class="nav-link nav-bookings" routerLinkActive="active">
                <span class="bookings-icon">🧳</span>
                <span class="label-full">Tourist Bookings</span>
                <span class="label-short">My Trips</span>
              </a>
            }

            <!-- 9. Become a Partner (for non-partners) -->
            @if (!authService.isPartner()) {
              <a routerLink="/become-a-partner" class="btn-become-partner">
                Become a Partner
              </a>
            }

            <!-- 10. User Profile Menu or Sign In -->
            @if (authService.isAuthenticated()) {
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
                  <span class="user-name-text">{{ authService.currentUser()?.firstName || 'Account' }}</span>
                  <svg class="dropdown-chevron" [class.rotate]="userDropdownOpen()" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <polyline points="6 9 12 15 18 9"></polyline>
                  </svg>
                </button>

                <!-- Floating User Profile Dropdown Menu -->
                @if (userDropdownOpen()) {
                  <div class="user-dropdown-menu">
                    <div class="dropdown-user-header">
                      <span class="dropdown-user-name">{{ authService.currentUser()?.firstName }} {{ authService.currentUser()?.lastName }}</span>
                      <span class="dropdown-user-email">{{ authService.currentUser()?.email || authService.currentUser()?.phone }}</span>
                      <span class="dropdown-user-role">{{ roleDisplayName() }}</span>
                    </div>
                    <div class="dropdown-divider"></div>
                    @if (authService.isTourist()) {
                      <a routerLink="/tourist/bookings" class="dropdown-item" (click)="closeUserDropdown()">
                        <span class="item-icon">🧳</span> My Bookings & Trips
                      </a>
                      <a routerLink="/tourist/notifications" class="dropdown-item" (click)="closeUserDropdown()">
                        <span class="item-icon">🔔</span> Alerts & Notifications
                      </a>
                    }
                    @if (authService.isPartner()) {
                      <a routerLink="/partner" class="dropdown-item" (click)="closeUserDropdown()">
                        <span class="item-icon">🏢</span> Partner Console
                      </a>
                    }
                    @if (authService.isAdmin()) {
                      <a routerLink="/admin" class="dropdown-item" (click)="closeUserDropdown()">
                        <span class="item-icon">🛡️</span> Admin Console
                      </a>
                    }
                    <div class="dropdown-divider"></div>
                    <button type="button" class="dropdown-item signout-item" (click)="logout()">
                      <span class="item-icon">🚪</span> Sign Out
                    </button>
                  </div>
                }
              </div>
            } @else {
              <a routerLink="/auth/login" class="btn-signin">Sign In</a>
            }
          </nav>

          <!-- Tablet / Mobile Actions -->
          <div class="mobile-actions">
            @if (authService.isAuthenticated()) {
              <button
                type="button"
                class="mobile-user-btn"
                (click)="toggleUserDropdown($event); $event.stopPropagation()"
                aria-label="Account Profile"
              >
                <span class="user-avatar-badge">{{ userInitials() }}</span>
              </button>
            } @else {
              <a routerLink="/auth/login" class="mobile-signin-btn" aria-label="Sign In">Sign In</a>
            }

            <button class="mobile-hamburger" (click)="toggleMobileMenu()" aria-label="Toggle Navigation">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                @if (!mobileMenuOpen()) {
                  <line x1="3" y1="12" x2="21" y2="12"></line>
                  <line x1="3" y1="6" x2="21" y2="6"></line>
                  <line x1="3" y1="18" x2="21" y2="18"></line>
                } @else {
                  <line x1="18" y1="6" x2="6" y2="18"></line>
                  <line x1="6" y1="6" x2="18" y2="18"></line>
                }
              </svg>
            </button>
          </div>
        </div>

        <!-- Mobile Drawer -->
        @if (mobileMenuOpen()) {
          <div class="mobile-drawer">
            <!-- Mobile Island Selector -->
            <div class="mobile-location-box">
              <span class="mobile-loc-label">📍 Active Island:</span>
              <select
                [value]="selectedIslandId() ?? ''"
                (change)="onIslandSelect($event)"
                class="mobile-island-select"
              >
                <option value="">All Andaman Islands</option>
                @for (isl of islands(); track isl.id) {
                  <option [value]="isl.id">{{ isl.displayAlias || isl.name }}</option>
                }
              </select>
            </div>

            <a routerLink="/shops" class="mobile-nav-link" (click)="closeMobileMenu()">🏪 Shops Directory</a>
            <a routerLink="/rentals" class="mobile-nav-link" (click)="closeMobileMenu()">🛵 Vehicle Rentals</a>
            <a routerLink="/cabs" class="mobile-nav-link" (click)="closeMobileMenu()">🚖 Cabs & Group Transport</a>
            <a routerLink="/guides" class="mobile-nav-link" (click)="closeMobileMenu()">🧭 Local Guides</a>
            <a routerLink="/events" class="mobile-nav-link" (click)="closeMobileMenu()">🎟️ Island Events</a>

            @if (authService.isAuthenticated()) {
              <div class="mobile-drawer-divider"></div>
              @if (authService.isTourist()) {
                <a routerLink="/tourist/bookings" class="mobile-nav-link portal-link" (click)="closeMobileMenu()">
                  🧳 My Bookings
                </a>
                <a routerLink="/tourist/notifications" class="mobile-nav-link" (click)="closeMobileMenu()">
                  🔔 Alerts & Notifications
                </a>
              }
              @if (authService.isPartner()) {
                <a routerLink="/partner" class="mobile-nav-link portal-link" (click)="closeMobileMenu()">
                  🏢 Partner Console
                </a>
              }
              @if (authService.isAdmin()) {
                <a routerLink="/admin" class="mobile-nav-link portal-link" (click)="closeMobileMenu()">
                  🛡️ Admin Console
                </a>
              }
              @if (!authService.isPartner()) {
                <a routerLink="/become-a-partner" class="mobile-nav-link partner-highlight" (click)="closeMobileMenu()">
                  🤝 Become a Partner
                </a>
              }
              <div class="mobile-user-row">
                <div class="mobile-user-info">
                  <span class="user-greeting">Signed in as <strong>{{ authService.currentUser()?.firstName }}</strong></span>
                  <span class="user-email-sub">{{ authService.currentUser()?.email || authService.currentUser()?.phone }}</span>
                </div>
                <button (click)="logout(); closeMobileMenu()" class="btn-logout-mobile">Sign Out</button>
              </div>
            } @else {
              <div class="mobile-drawer-divider"></div>
              <a routerLink="/become-a-partner" class="btn-partner mobile-cta" (click)="closeMobileMenu()">
                Become a Partner
              </a>
              <a routerLink="/auth/login" class="mobile-nav-link login-highlight" (click)="closeMobileMenu()">
                🔑 Sign In
              </a>
            }
          </div>
        }
      </header>

      <main class="public-content">
        <router-outlet></router-outlet>
      </main>

      <footer class="public-footer">
        <div class="footer-inner">
          <p class="footer-brand">
            <strong>IslandRide</strong> &bull; Andaman & Nicobar Tourism Services Marketplace
          </p>
          <p class="footer-islands">
            Sri Vijaya Puram (Port Blair) &bull; Swaraj Dweep (Havelock) &bull; Shaheed Dweep (Neil) &bull; Baratang &bull; Diglipur
          </p>
          <p class="footer-copy">
            &copy; 2026 IslandRide. Built for Andaman travel ergonomics.
          </p>
        </div>
      </footer>

      <!-- Native Mobile Bottom Navigation Bar (Screens < 768px) -->
      <nav class="mobile-bottom-nav" aria-label="Mobile Navigation">
        <a routerLink="/" class="bottom-nav-item" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: true }">
          <span class="b-icon">🏝️</span>
          <span class="b-label">Home</span>
        </a>
        <a routerLink="/rentals" class="bottom-nav-item" routerLinkActive="active">
          <span class="b-icon">🛵</span>
          <span class="b-label">Rentals</span>
        </a>
        <a routerLink="/cabs" class="bottom-nav-item" routerLinkActive="active">
          <span class="b-icon">🚖</span>
          <span class="b-label">Cabs</span>
        </a>
        <a routerLink="/guides" class="bottom-nav-item" routerLinkActive="active">
          <span class="b-icon">🧭</span>
          <span class="b-label">Guides</span>
        </a>
        @if (authService.isAuthenticated()) {
          @if (authService.isPartner()) {
            <a routerLink="/partner" class="bottom-nav-item" routerLinkActive="active">
              <span class="b-icon">🏢</span>
              <span class="b-label">Partner</span>
            </a>
          } @else {
            <a routerLink="/tourist/bookings" class="bottom-nav-item" routerLinkActive="active">
              <span class="b-icon">🧳</span>
              <span class="b-label">My Trips</span>
            </a>
          }
        } @else {
          <a routerLink="/auth/login" class="bottom-nav-item" routerLinkActive="active">
            <span class="b-icon">🔑</span>
            <span class="b-label">Sign In</span>
          </a>
        }
      </nav>
    </div>
  `,
  styles: [`
    .public-layout-container {
      display: flex;
      flex-direction: column;
      min-height: 100vh;
      background: var(--ir-bg-canvas, #f8fafc);
      width: 100%;
      max-width: 100vw;
      overflow-x: hidden;
    }

    .public-header {
      background: #ffffff;
      border-bottom: 1px solid var(--ir-border, #e2e8f0);
      position: sticky;
      top: 0;
      z-index: 100;
      box-shadow: 0 1px 3px rgba(0, 0, 0, 0.05);
      width: 100%;
    }

    .header-inner {
      max-width: 1440px;
      margin: 0 auto;
      padding: 0.75rem 1.5rem;
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 1.25rem;
      width: 100%;
      box-sizing: border-box;
    }

    /* Brand Group: 1. Logo + 2. Location Selector */
    .header-brand-group {
      display: flex;
      align-items: center;
      gap: 1rem;
      flex-shrink: 0;
    }

    .logo {
      font-size: 1.35rem;
      font-weight: 800;
      text-decoration: none;
      display: inline-flex;
      align-items: center;
      letter-spacing: -0.02em;
      flex-shrink: 0;
    }
    .logo-island { color: var(--ir-navy, #0f172a); }
    .logo-ride { color: var(--ir-teal, #16b8a6); }

    .badge-geo {
      font-size: 0.6875rem;
      background: rgba(22, 184, 166, 0.1);
      color: #0f766e;
      padding: 2px 7px;
      border-radius: 9999px;
      margin-left: 0.5rem;
      font-weight: 600;
      border: 1px solid rgba(22, 184, 166, 0.25);
      white-space: nowrap;
    }

    /* 2. Island Location Selector */
    .header-location-selector {
      display: inline-flex;
      align-items: center;
      position: relative;
      background: #f8fafc;
      border: 1px solid #cbd5e1;
      border-radius: 9999px;
      height: 34px;
      padding: 0 0.5rem 0 0.625rem;
      gap: 0.35rem;
      max-width: 155px;
      min-width: 125px;
      transition: all 0.15s ease;
      cursor: pointer;
    }
    .header-location-selector:hover,
    .header-location-selector:focus-within {
      background: #ffffff;
      border-color: var(--ir-teal, #16b8a6);
      box-shadow: 0 0 0 2px rgba(22, 184, 166, 0.15);
    }
    .loc-pin {
      width: 15px;
      height: 15px;
      color: #0f766e;
      flex-shrink: 0;
    }
    .island-select {
      border: none;
      background: transparent;
      font-size: 0.8125rem;
      font-weight: 600;
      color: #1e293b;
      outline: none;
      cursor: pointer;
      width: 100%;
      appearance: none;
      -webkit-appearance: none;
      padding-right: 0.875rem;
      text-overflow: ellipsis;
      white-space: nowrap;
      overflow: hidden;
    }
    .chevron-down {
      width: 12px;
      height: 12px;
      color: #64748b;
      position: absolute;
      right: 8px;
      pointer-events: none;
    }

    /* Desktop Navigation: Items 3 through 10 */
    .desktop-nav {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      flex-shrink: 0;
    }

    .nav-link {
      color: #334155;
      text-decoration: none;
      font-weight: 500;
      font-size: 0.875rem;
      padding: 0.4rem 0.625rem;
      border-radius: 6px;
      white-space: nowrap;
      display: inline-flex;
      align-items: center;
      gap: 0.35rem;
      transition: all 0.15s ease;
      height: 38px;
      box-sizing: border-box;
    }
    .nav-link:hover {
      color: var(--ir-teal, #16b8a6);
      background: rgba(22, 184, 166, 0.05);
    }
    .nav-link.active {
      color: #0f766e;
      font-weight: 600;
      background: rgba(22, 184, 166, 0.1);
    }

    /* Responsive label toggle */
    .label-short { display: none; }
    .label-full { display: inline; }

    .nav-bookings {
      color: #0f766e;
      background: rgba(22, 184, 166, 0.08);
      font-weight: 600;
      border: 1px solid rgba(22, 184, 166, 0.2);
    }
    .nav-bookings:hover {
      background: rgba(22, 184, 166, 0.15);
    }
    .bookings-icon { font-size: 1rem; }

    /* 9. Become a Partner Button */
    .btn-become-partner {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      height: 38px;
      padding: 0 0.875rem;
      background: #ffffff;
      border: 1px solid #0f766e;
      color: #0f766e;
      border-radius: 8px;
      font-size: 0.8125rem;
      font-weight: 600;
      text-decoration: none;
      white-space: nowrap;
      transition: all 0.15s ease;
      box-sizing: border-box;
    }
    .btn-become-partner:hover {
      background: #f0fdfa;
      border-color: #0d9488;
      color: #0d9488;
    }

    /* 10. Sign In Button */
    .btn-signin {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      height: 38px;
      padding: 0 1.125rem;
      background: var(--ir-teal, #16b8a6);
      color: #ffffff;
      border-radius: 8px;
      font-size: 0.875rem;
      font-weight: 600;
      text-decoration: none;
      white-space: nowrap;
      box-shadow: 0 1px 2px rgba(0, 0, 0, 0.05);
      transition: background-color 0.15s ease;
      box-sizing: border-box;
    }
    .btn-signin:hover {
      background: #0f8275;
    }

    /* 10. User Profile Menu */
    .user-menu-wrapper {
      position: relative;
    }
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
      letter-spacing: 0.02em;
    }
    .user-name-text {
      font-size: 0.8125rem;
      font-weight: 600;
      color: #1e293b;
      max-width: 100px;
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
    .dropdown-chevron.rotate {
      transform: rotate(180deg);
    }

    /* Floating Account Dropdown Menu */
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
    .signout-item {
      color: #dc2626;
      font-weight: 600;
    }
    .signout-item:hover {
      background: #fef2f2;
      color: #b91c1c;
    }

    /* Tablet / Mobile Actions */
    .mobile-actions {
      display: none;
      align-items: center;
      gap: 0.5rem;
    }
    .mobile-user-btn {
      background: none;
      border: none;
      cursor: pointer;
      padding: 0;
      width: 44px;
      height: 44px;
      display: flex;
      align-items: center;
      justify-content: center;
    }
    .mobile-signin-btn {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      height: 36px;
      padding: 0 0.875rem;
      background: var(--ir-teal, #16b8a6);
      color: #ffffff;
      border-radius: 8px;
      font-size: 0.8125rem;
      font-weight: 600;
      text-decoration: none;
      white-space: nowrap;
    }
    .mobile-hamburger {
      background: none;
      border: none;
      cursor: pointer;
      padding: 0.5rem;
      color: var(--ir-navy, #0f172a);
      width: 44px;
      height: 44px;
      display: flex;
      align-items: center;
      justify-content: center;
    }
    .mobile-hamburger svg {
      width: 24px;
      height: 24px;
    }

    /* Mobile Drawer */
    .mobile-drawer {
      display: flex;
      flex-direction: column;
      padding: 1rem 1.5rem 1.5rem;
      background: #ffffff;
      border-top: 1px solid var(--ir-border, #e2e8f0);
      gap: 0.5rem;
      animation: fadeInDown 0.15s ease-out;
    }
    .mobile-location-box {
      display: flex;
      flex-direction: column;
      gap: 0.35rem;
      padding: 0.5rem;
      background: #f8fafc;
      border-radius: 8px;
      border: 1px solid #e2e8f0;
      margin-bottom: 0.5rem;
    }
    .mobile-loc-label {
      font-size: 0.75rem;
      font-weight: 600;
      color: #64748b;
    }
    .mobile-island-select {
      height: 38px;
      border: 1px solid #cbd5e1;
      border-radius: 6px;
      padding: 0 0.5rem;
      background: #ffffff;
      font-size: 0.875rem;
      font-weight: 600;
      color: #0f172a;
    }
    .mobile-nav-link {
      padding: 0.75rem 0.5rem;
      color: var(--ir-charcoal, #1e293b);
      text-decoration: none;
      font-weight: 600;
      font-size: 0.9375rem;
      border-bottom: 1px solid #f1f5f9;
      min-height: 44px;
      display: flex;
      align-items: center;
      box-sizing: border-box;
    }
    .portal-link { color: var(--ir-teal, #16b8a6); }
    .partner-highlight { color: #0f766e; }
    .login-highlight { color: var(--ir-teal, #16b8a6); }
    .mobile-drawer-divider {
      height: 1px;
      background: #e2e8f0;
      margin: 0.5rem 0;
    }
    .mobile-user-row {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding-top: 0.75rem;
      gap: 1rem;
    }
    .mobile-user-info {
      display: flex;
      flex-direction: column;
      gap: 0.15rem;
    }
    .user-greeting { font-size: 0.875rem; color: #1e293b; }
    .user-email-sub { font-size: 0.75rem; color: #64748b; }
    .btn-logout-mobile {
      background: #fef2f2;
      border: 1px solid #fecaca;
      color: #dc2626;
      padding: 0.4rem 0.875rem;
      border-radius: 6px;
      font-size: 0.8125rem;
      font-weight: 600;
      cursor: pointer;
      min-height: 36px;
      white-space: nowrap;
    }
    .mobile-cta {
      margin-top: 0.5rem;
      width: 100%;
      text-align: center;
      height: 44px;
      display: flex;
      align-items: center;
      justify-content: center;
      background: var(--ir-teal, #16b8a6);
      color: #ffffff;
      border-radius: 8px;
      font-weight: 600;
      text-decoration: none;
    }

    /* Content and Footer */
    .public-content {
      flex: 1;
      max-width: 1440px;
      width: 100%;
      margin: 1.5rem auto;
      padding: 0 1.5rem;
      box-sizing: border-box;
    }

    .public-footer {
      background: var(--ir-navy, #0f172a);
      color: #94a3b8;
      text-align: center;
      padding: 2.5rem 1.5rem;
      font-size: 0.875rem;
      margin-top: auto;
      width: 100%;
      box-sizing: border-box;
    }
    .footer-inner {
      max-width: 800px;
      margin: 0 auto;
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
    }
    .footer-brand { color: #ffffff; font-size: 0.9375rem; margin: 0; }
    .footer-islands { color: #99f6e4; font-size: 0.8125rem; margin: 0; }
    .footer-copy { color: #94a3b8; font-size: 0.75rem; margin-top: 0.5rem; }

    /* Native Mobile Bottom Navigation Bar (Screens < 768px) */
    .mobile-bottom-nav {
      display: none;
      position: fixed;
      bottom: 0;
      left: 0;
      right: 0;
      height: 60px;
      background: #ffffff;
      border-top: 1px solid var(--ir-border, #e2e8f0);
      box-shadow: 0 -2px 10px rgba(0, 0, 0, 0.08);
      z-index: 1000;
      padding: 0 0.5rem;
      align-items: center;
      justify-content: space-around;
      box-sizing: border-box;
    }
    .bottom-nav-item {
      flex: 1;
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      padding: 0.25rem 0;
      color: var(--ir-muted, #64748b);
      text-decoration: none;
      min-height: 48px;
      transition: color 0.15s ease;
    }
    .bottom-nav-item .b-icon { font-size: 1.25rem; line-height: 1; }
    .bottom-nav-item .b-label { font-size: 0.6875rem; font-weight: 600; margin-top: 0.15rem; }
    .bottom-nav-item.active { color: var(--ir-teal, #16b8a6); }

    /* Responsive Breakpoints */
    /* 1025px - 1240px: Compact desktop/laptop labels */
    @media (max-width: 1240px) {
      .desktop-nav { gap: 0.5rem; }
      .label-full { display: none; }
      .label-short { display: inline; }
      .nav-link { padding: 0.4rem 0.5rem; font-size: 0.8125rem; }
      .badge-geo { display: none; }
    }

    /* <= 1024px: Tablet & Mobile Mode */
    @media (max-width: 1024px) {
      .desktop-nav { display: none; }
      .mobile-actions { display: flex; }
      .header-inner { padding: 0.75rem 1rem; }
      .header-location-selector { max-width: 140px; }
    }

    /* <= 768px: Mobile Mode */
    @media (max-width: 768px) {
      .mobile-bottom-nav { display: flex; }
      .public-content { padding-bottom: 4.5rem; padding-left: 1rem; padding-right: 1rem; }
      .public-footer { padding-bottom: 5.5rem; }
      .header-location-selector { max-width: 125px; }
      .logo { font-size: 1.25rem; }
    }

    /* <= 430px: Small Mobile */
    @media (max-width: 430px) {
      .header-location-selector { display: none; } /* Available inside mobile drawer */
    }
  `]
})
export class PublicLayoutComponent {
  readonly authService = inject(AuthService);
  readonly islandContext = inject(IslandContextService);
  private readonly router = inject(Router);

  mobileMenuOpen = signal(false);
  userDropdownOpen = signal(false);

  readonly selectedIslandId = this.islandContext.selectedIslandId;
  readonly islands = this.islandContext.islands;

  readonly userInitials = computed(() => {
    const u = this.authService.currentUser();
    if (!u) return '';
    const f = u.firstName?.trim()?.charAt(0) || '';
    const l = u.lastName?.trim()?.charAt(0) || '';
    if (f || l) return (f + l).toUpperCase();
    return u.email?.substring(0, 2).toUpperCase() || 'U';
  });

  readonly roleDisplayName = computed(() => {
    if (this.authService.isAdmin()) return 'Platform Administrator';
    if (this.authService.isPartner()) return 'Verified Business Partner';
    return 'Island Tourist';
  });

  onContainerClick(): void {
    if (this.userDropdownOpen()) {
      this.userDropdownOpen.set(false);
    }
  }

  toggleUserDropdown(event?: Event): void {
    if (event) {
      event.stopPropagation();
    }
    this.userDropdownOpen.update(v => !v);
  }

  closeUserDropdown(): void {
    this.userDropdownOpen.set(false);
  }

  toggleMobileMenu(): void {
    this.mobileMenuOpen.update(v => !v);
    if (this.mobileMenuOpen()) {
      this.userDropdownOpen.set(false);
    }
  }

  closeMobileMenu(): void {
    this.mobileMenuOpen.set(false);
  }

  onIslandSelect(event: Event): void {
    const select = event.target as HTMLSelectElement;
    const value = select.value ? parseInt(select.value, 10) : null;
    this.islandContext.setSelectedIsland(value);
  }

  logout(): void {
    this.closeUserDropdown();
    this.closeMobileMenu();
    this.authService.logout().subscribe({
      next: () => {
        this.router.navigate(['/']);
      },
      error: () => {
        this.router.navigate(['/']);
      }
    });
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    this.userDropdownOpen.set(false);
    this.mobileMenuOpen.set(false);
  }
}
