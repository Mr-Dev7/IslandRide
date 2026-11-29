import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ShopService } from '../../core/services/shop.service';
import { PublicShopCategoryDto, PublicShopDetailDto } from '../../core/models/shop.models';
import { PublicVehicleSummaryDto } from '../../core/models/vehicle.models';

@Component({
  selector: 'app-shop-profile',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="shop-profile-container">
      <!-- Back to Directory Nav -->
      <nav class="back-nav">
        <a routerLink="/shops" class="back-link">
          &larr; Back to Island Shops Directory
        </a>
      </nav>

      @if (loadingShop()) {
        <div class="loading-state">
          <div class="spinner"></div>
          <p>Loading shop storefront...</p>
        </div>
      } @else if (!shop()) {
        <div class="empty-state">
          <h3>Shop Not Found</h3>
          <p>This shop could not be found or is not currently active on IslandRide.</p>
          <a routerLink="/shops" class="btn-primary">Browse All Shops</a>
        </div>
      } @else {
        <!-- Storefront Hero Card -->
        <header class="storefront-hero">
          <div class="hero-main">
            <div class="shop-logo">
              @if (shop()?.logoUrl) {
                <img [src]="shop()?.logoUrl" [alt]="shop()?.tradeName" />
              } @else {
                <span class="logo-text">{{ shop()?.tradeName?.charAt(0) }}</span>
              }
            </div>

            <div class="shop-heading">
              <div class="name-badge-row">
                <h1>{{ shop()?.tradeName }}</h1>
                <span class="verified-pill">
                  <svg viewBox="0 0 24 24" fill="currentColor">
                    <path d="M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z"/>
                  </svg>
                  Verified Island Partner
                </span>
              </div>
              <p class="legal-name">Operated by {{ shop()?.legalName }}</p>

              <div class="meta-row">
                <span class="meta-item">
                  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <circle cx="12" cy="12" r="10"></circle>
                    <path d="M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20"></path>
                    <path d="M2 12h20"></path>
                  </svg>
                  {{ shop()?.islandName || 'Andaman & Nicobar' }}
                </span>
                @if (shop()?.contactPhone) {
                  <span class="meta-item">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                      <path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72 12.84 12.84 0 0 0 .7 2.81 2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45 12.84 12.84 0 0 0 2.81.7A2 2 0 0 1 22 16.92z"></path>
                    </svg>
                    {{ shop()?.contactPhone }}
                  </span>
                }
                @if (shop()?.contactEmail) {
                  <span class="meta-item">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                      <path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"></path>
                      <polyline points="22,6 12,13 2,6"></polyline>
                    </svg>
                    {{ shop()?.contactEmail }}
                  </span>
                }
              </div>

              @if (shop()?.description) {
                <p class="storefront-bio">{{ shop()?.description }}</p>
              }
            </div>
          </div>

          <!-- Operating Hubs Pill Bar -->
          @if (shop()?.operatingHubs && (shop()?.operatingHubs)!.length > 0) {
            <div class="hubs-bar">
              <span class="hubs-label">Operating Hubs:</span>
              <div class="hub-tags">
                @for (hub of shop()?.operatingHubs; track hub.location.publicId) {
                  <span class="hub-pill" [class.primary]="hub.primary">
                    {{ hub.location.name }}
                    @if (hub.primary) { <span class="primary-mark">(Primary Hub)</span> }
                  </span>
                }
              </div>
            </div>
          }
        </header>

        <!-- Fleet Discovery & Filtering Section -->
        <section class="fleet-section">
          <div class="section-topbar">
            <div>
              <h2>Shop Fleet & Live Availability</h2>
              <p class="section-sub">Select dates to filter real-time availability in this shop's fleet</p>
            </div>

            <!-- Date Range Inputs -->
            <div class="date-filter-row">
              <div class="date-field">
                <label for="prof-start">Pickup Date</label>
                <input
                  id="prof-start"
                  type="datetime-local"
                  [(ngModel)]="startTime"
                  (change)="onFilterChange()"
                  class="date-input"
                />
              </div>
              <div class="date-field">
                <label for="prof-end">Return Date</label>
                <input
                  id="prof-end"
                  type="datetime-local"
                  [(ngModel)]="endTime"
                  (change)="onFilterChange()"
                  class="date-input"
                />
              </div>
              @if (startTime || endTime) {
                <button class="btn-clear-dates" (click)="startTime = ''; endTime = ''; onFilterChange()">
                  Clear Dates
                </button>
              }
            </div>
          </div>

          <!-- Category Filter Tabs -->
          <div class="category-tabs">
            <button
              type="button"
              class="cat-tab"
              [class.active]="selectedCategoryId() === null"
              (click)="onSelectCategory(null)"
            >
              All Fleet ({{ shop()?.vehicleCount }})
            </button>
            @for (cat of categories(); track cat.id) {
              <button
                type="button"
                class="cat-tab"
                [class.active]="selectedCategoryId() === cat.id"
                (click)="onSelectCategory(cat.id)"
              >
                {{ cat.name }} ({{ cat.vehicleCount }})
              </button>
            }
          </div>

          <!-- Vehicles Grid -->
          @if (loadingVehicles()) {
            <div class="loading-state">
              <div class="spinner"></div>
              <p>Checking live fleet availability...</p>
            </div>
          } @else if (vehicles().length === 0) {
            <div class="empty-state">
              <div class="empty-icon">🛵</div>
              <h3>No Vehicles Available</h3>
              <p>There are currently no vehicles matching your category or selected rental dates.</p>
              <button class="btn-reset" (click)="selectedCategoryId.set(null); startTime = ''; endTime = ''; loadVehicles()">
                Reset Filters
              </button>
            </div>
          } @else {
            <div class="vehicles-grid">
              @for (v of vehicles(); track v.publicId) {
                <article class="vehicle-card">
                  <div class="vehicle-img-wrap">
                    @if (v.primaryImageUrl) {
                      <img [src]="v.primaryImageUrl" [alt]="v.title" class="vehicle-img" />
                    } @else {
                      <div class="img-placeholder">
                        <span>{{ v.make }} {{ v.model }}</span>
                      </div>
                    }
                    <span class="cat-badge">{{ v.categoryName }}</span>
                  </div>

                  <div class="vehicle-card-body">
                    <h3 class="vehicle-title">{{ v.title || (v.make + ' ' + v.model) }}</h3>
                    <p class="vehicle-specs">
                      <span>{{ v.transmissionType }}</span> &bull;
                      <span>{{ v.fuelType }}</span> &bull;
                      <span>{{ v.seatingCapacity }} Seats</span>
                    </p>

                    <div class="card-footer">
                      <div class="price-block">
                        <span class="price-val">₹{{ v.dailyRate | number:'1.0-0' }}</span>
                        <span class="price-period">/day</span>
                      </div>
                      <a [routerLink]="['/vehicles', v.publicId]" class="btn-book">
                        Book Vehicle
                      </a>
                    </div>
                  </div>
                </article>
              }
            </div>
          }
        </section>
      }
    </div>
  `,
  styles: [`
    .shop-profile-container {
      max-width: 1200px;
      margin: 0 auto;
      padding: 1.5rem 1rem 4rem 1rem;
    }

    .back-nav {
      margin-bottom: 1.5rem;
    }

    .back-link {
      display: inline-flex;
      align-items: center;
      gap: 0.5rem;
      color: var(--ir-teal, #14b8a6);
      text-decoration: none;
      font-weight: 600;
      font-size: 0.9rem;
    }

    .back-link:hover {
      text-decoration: underline;
    }

    .storefront-hero {
      background: #ffffff;
      border: 1px solid #e2e8f0;
      border-radius: 16px;
      padding: 2rem;
      box-shadow: 0 4px 16px rgba(0, 0, 0, 0.05);
      margin-bottom: 2.5rem;
    }

    .hero-main {
      display: flex;
      gap: 1.75rem;
      align-items: flex-start;
      margin-bottom: 1.5rem;
    }

    .shop-logo {
      width: 80px;
      height: 80px;
      border-radius: 16px;
      background: #f1f5f9;
      display: flex;
      align-items: center;
      justify-content: center;
      overflow: hidden;
      border: 1px solid #cbd5e1;
      flex-shrink: 0;
    }

    .shop-logo img {
      width: 100%;
      height: 100%;
      object-fit: cover;
    }

    .logo-text {
      font-size: 2.25rem;
      font-weight: 800;
      color: var(--ir-teal, #14b8a6);
    }

    .shop-heading {
      flex: 1;
    }

    .name-badge-row {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      flex-wrap: wrap;
      margin-bottom: 0.25rem;
    }

    .name-badge-row h1 {
      font-size: 1.75rem;
      font-weight: 800;
      color: #0f172a;
      margin: 0;
    }

    .verified-pill {
      display: inline-flex;
      align-items: center;
      gap: 0.25rem;
      background: #ecfdf5;
      color: #059669;
      padding: 3px 8px;
      border-radius: 6px;
      font-size: 0.75rem;
      font-weight: 700;
    }

    .verified-pill svg {
      width: 14px;
      height: 14px;
    }

    .legal-name {
      font-size: 0.85rem;
      color: #64748b;
      margin-bottom: 0.75rem;
    }

    .meta-row {
      display: flex;
      gap: 1.25rem;
      flex-wrap: wrap;
      margin-bottom: 0.75rem;
      font-size: 0.875rem;
      color: #334155;
    }

    .meta-item {
      display: inline-flex;
      align-items: center;
      gap: 0.4rem;
    }

    .meta-item svg {
      width: 15px;
      height: 15px;
      color: #64748b;
    }

    .storefront-bio {
      font-size: 0.95rem;
      color: #475569;
      line-height: 1.6;
      margin: 0;
    }

    .hubs-bar {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      padding-top: 1.25rem;
      border-top: 1px solid #f1f5f9;
      flex-wrap: wrap;
    }

    .hubs-label {
      font-size: 0.8rem;
      font-weight: 700;
      color: #475569;
      text-transform: uppercase;
      letter-spacing: 0.04em;
    }

    .hub-tags {
      display: flex;
      gap: 0.5rem;
      flex-wrap: wrap;
    }

    .hub-pill {
      background: #f8fafc;
      border: 1px solid #e2e8f0;
      color: #334155;
      font-size: 0.8rem;
      padding: 3px 10px;
      border-radius: 9999px;
      display: inline-flex;
      align-items: center;
      gap: 0.3rem;
    }

    .hub-pill.primary {
      background: #f0fdf4;
      border-color: #bbf7d0;
      color: #166534;
      font-weight: 600;
    }

    .primary-mark {
      font-size: 0.7rem;
      color: #15803d;
    }

    .section-topbar {
      display: flex;
      justify-content: space-between;
      align-items: flex-end;
      gap: 1.5rem;
      margin-bottom: 1.5rem;
      flex-wrap: wrap;
    }

    .section-topbar h2 {
      font-size: 1.4rem;
      font-weight: 800;
      color: #0f172a;
      margin: 0 0 0.25rem 0;
    }

    .section-sub {
      color: #64748b;
      font-size: 0.9rem;
      margin: 0;
    }

    .date-filter-row {
      display: flex;
      align-items: flex-end;
      gap: 0.75rem;
      flex-wrap: wrap;
    }

    .date-field {
      display: flex;
      flex-direction: column;
      gap: 0.25rem;
    }

    .date-field label {
      font-size: 0.75rem;
      font-weight: 600;
      color: #475569;
    }

    .date-input {
      padding: 0.45rem 0.65rem;
      border: 1px solid #cbd5e1;
      border-radius: 6px;
      font-size: 0.85rem;
    }

    .btn-clear-dates {
      background: transparent;
      border: 1px solid #cbd5e1;
      color: #64748b;
      padding: 0.45rem 0.75rem;
      border-radius: 6px;
      font-size: 0.8rem;
      cursor: pointer;
    }

    .category-tabs {
      display: flex;
      gap: 0.5rem;
      margin-bottom: 1.75rem;
      overflow-x: auto;
      padding-bottom: 0.5rem;
    }

    .cat-tab {
      background: #ffffff;
      border: 1px solid #e2e8f0;
      color: #475569;
      padding: 0.45rem 1rem;
      border-radius: 9999px;
      font-size: 0.85rem;
      font-weight: 600;
      cursor: pointer;
      white-space: nowrap;
      transition: all 0.2s ease;
    }

    .cat-tab:hover {
      border-color: #cbd5e1;
    }

    .cat-tab.active {
      background: var(--ir-navy, #0f172a);
      border-color: var(--ir-navy, #0f172a);
      color: #ffffff;
    }

    .vehicles-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
      gap: 1.5rem;
    }

    .vehicle-card {
      background: #ffffff;
      border: 1px solid #e2e8f0;
      border-radius: 12px;
      overflow: hidden;
      display: flex;
      flex-direction: column;
      box-shadow: 0 2px 8px rgba(0, 0, 0, 0.04);
      transition: transform 0.2s ease, box-shadow 0.2s ease;
    }

    .vehicle-card:hover {
      transform: translateY(-2px);
      box-shadow: 0 8px 16px rgba(0, 0, 0, 0.08);
    }

    .vehicle-img-wrap {
      position: relative;
      height: 180px;
      background: #f1f5f9;
    }

    .vehicle-img {
      width: 100%;
      height: 100%;
      object-fit: cover;
    }

    .img-placeholder {
      display: flex;
      align-items: center;
      justify-content: center;
      height: 100%;
      color: #94a3b8;
      font-weight: 600;
      font-size: 0.95rem;
    }

    .cat-badge {
      position: absolute;
      top: 0.75rem;
      right: 0.75rem;
      background: rgba(15, 23, 42, 0.75);
      color: #ffffff;
      font-size: 0.7rem;
      font-weight: 600;
      padding: 2px 8px;
      border-radius: 4px;
      backdrop-filter: blur(4px);
    }

    .vehicle-card-body {
      padding: 1.25rem;
      display: flex;
      flex-direction: column;
      flex: 1;
    }

    .vehicle-title {
      font-size: 1.05rem;
      font-weight: 700;
      color: #0f172a;
      margin: 0 0 0.4rem 0;
    }

    .vehicle-specs {
      font-size: 0.8rem;
      color: #64748b;
      margin: 0 0 1rem 0;
    }

    .card-footer {
      display: flex;
      align-items: center;
      justify-content: space-between;
      margin-top: auto;
      padding-top: 0.75rem;
      border-top: 1px solid #f1f5f9;
    }

    .price-block {
      display: flex;
      align-items: baseline;
    }

    .price-val {
      font-size: 1.25rem;
      font-weight: 800;
      color: #0f172a;
    }

    .price-period {
      font-size: 0.75rem;
      color: #64748b;
      margin-left: 2px;
    }

    .btn-book {
      background: var(--ir-teal, #14b8a6);
      color: #ffffff;
      padding: 0.5rem 0.9rem;
      border-radius: 6px;
      font-size: 0.825rem;
      font-weight: 600;
      text-decoration: none;
      transition: background 0.2s ease;
    }

    .btn-book:hover {
      background: #0d9488;
    }

    .loading-state, .empty-state {
      text-align: center;
      padding: 3rem 1rem;
    }

    .spinner {
      width: 36px;
      height: 36px;
      border: 3px solid #e2e8f0;
      border-top-color: var(--ir-teal, #14b8a6);
      border-radius: 50%;
      animation: spin 0.8s linear infinite;
      margin: 0 auto 1rem auto;
    }

    @keyframes spin {
      to { transform: rotate(360deg); }
    }

    .empty-icon {
      font-size: 2.5rem;
      margin-bottom: 0.5rem;
    }

    .empty-state h3 {
      font-size: 1.15rem;
      font-weight: 700;
      color: #0f172a;
      margin-bottom: 0.5rem;
    }

    .empty-state p {
      color: #64748b;
      margin-bottom: 1.25rem;
      font-size: 0.875rem;
    }

    .btn-reset {
      background: var(--ir-navy, #0f172a);
      color: #ffffff;
      border: none;
      padding: 0.5rem 1rem;
      border-radius: 6px;
      font-size: 0.825rem;
      font-weight: 600;
      cursor: pointer;
    }

    .btn-primary {
      display: inline-block;
      background: var(--ir-teal, #14b8a6);
      color: #ffffff;
      padding: 0.6rem 1.2rem;
      border-radius: 8px;
      font-weight: 600;
      text-decoration: none;
    }

    @media (max-width: 768px) {
      .hero-main {
        flex-direction: column;
        align-items: center;
        text-align: center;
      }
      .name-badge-row {
        justify-content: center;
      }
      .meta-row {
        justify-content: center;
      }
      .section-topbar {
        flex-direction: column;
        align-items: stretch;
      }
      .date-filter-row {
        width: 100%;
      }
      .date-field {
        flex: 1;
      }
    }
  `]
})
export class ShopProfileComponent implements OnInit {
  private readonly shopService = inject(ShopService);
  private readonly route = inject(ActivatedRoute);

  readonly shop = signal<PublicShopDetailDto | null>(null);
  readonly categories = signal<PublicShopCategoryDto[]>([]);
  readonly vehicles = signal<PublicVehicleSummaryDto[]>([]);
  readonly selectedCategoryId = signal<number | null>(null);
  readonly loadingShop = signal<boolean>(true);
  readonly loadingVehicles = signal<boolean>(true);

  shopPublicId = '';
  startTime = '';
  endTime = '';

  ngOnInit(): void {
    this.route.paramMap.subscribe((params) => {
      this.shopPublicId = params.get('shopPublicId') || '';
      if (this.shopPublicId) {
        this.loadShopProfile();
        this.loadVehicles();
      }
    });
  }

  loadShopProfile(): void {
    this.loadingShop.set(true);
    this.shopService.getShopDetail(this.shopPublicId).subscribe({
      next: (detail) => {
        this.shop.set(detail);
        this.categories.set(detail.availableCategories || []);
        this.loadingShop.set(false);
      },
      error: () => {
        this.shop.set(null);
        this.loadingShop.set(false);
      },
    });
  }

  loadVehicles(): void {
    this.loadingVehicles.set(true);
    const startIso = this.startTime ? new Date(this.startTime).toISOString() : undefined;
    const endIso = this.endTime ? new Date(this.endTime).toISOString() : undefined;
    const categoryId = this.selectedCategoryId() ?? undefined;

    this.shopService.getShopVehicles(this.shopPublicId, categoryId, startIso, endIso).subscribe({
      next: (page) => {
        this.vehicles.set(page.content);
        this.loadingVehicles.set(false);
      },
      error: () => {
        this.vehicles.set([]);
        this.loadingVehicles.set(false);
      },
    });
  }

  onSelectCategory(categoryId: number | null): void {
    this.selectedCategoryId.set(categoryId);
    this.loadVehicles();
  }

  onFilterChange(): void {
    if ((this.startTime && this.endTime) || (!this.startTime && !this.endTime)) {
      this.loadVehicles();
    }
  }
}

