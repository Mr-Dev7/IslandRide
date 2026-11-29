import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ShopService } from '../../core/services/shop.service';
import { CatalogService } from '../../core/services/catalog.service';
import { PublicShopSummaryDto } from '../../core/models/shop.models';
import { IslandDto } from '../../core/models/vehicle.models';

@Component({
  selector: 'app-shop-directory',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="shop-directory-container">
      <!-- Header Banner -->
      <header class="directory-header">
        <div class="header-content">
          <span class="badge-tag">Shop-First Marketplace</span>
          <h1>Verified Island Rental Shops</h1>
          <p class="header-sub">
            Browse verified local operators across the Andaman Islands. Discover trusted fleets, compare verified shops, and book direct with transparent local rates.
          </p>

          <!-- Island Filter Pills -->
          <div class="island-filter-bar">
            <button
              type="button"
              class="island-pill"
              [class.active]="selectedIslandId() === null"
              (click)="onSelectIsland(null)"
            >
              All Andaman Islands
            </button>
            @for (isl of islands(); track isl.id) {
              <button
                type="button"
                class="island-pill"
                [class.active]="selectedIslandId() === isl.id"
                (click)="onSelectIsland(isl.id)"
              >
                {{ isl.displayAlias || isl.name }}
              </button>
            }
          </div>
        </div>
      </header>

      <!-- Search & Controls Bar -->
      <section class="controls-bar">
        <div class="search-box">
          <svg class="search-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <circle cx="11" cy="11" r="8"></circle>
            <line x1="21" y1="21" x2="16.65" y2="16.65"></line>
          </svg>
          <input
            type="text"
            [(ngModel)]="searchQuery"
            (ngModelChange)="onSearchChange()"
            placeholder="Search shops by trade name or keywords..."
            class="search-input"
          />
          @if (searchQuery) {
            <button class="clear-btn" (click)="searchQuery = ''; onSearchChange()">✕</button>
          }
        </div>

        <div class="results-meta">
          <span>Showing <strong>{{ shops().length }}</strong> verified shops</span>
          <span class="stability-note">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
              <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>
            </svg>
            Directory Stability Active: All approved island operators shown
          </span>
        </div>
      </section>

      <!-- Shops Grid -->
      @if (loading()) {
        <div class="loading-state">
          <div class="spinner"></div>
          <p>Loading verified island shops...</p>
        </div>
      } @else if (shops().length === 0) {
        <div class="empty-state">
          <div class="empty-icon">🏪</div>
          <h3>No Partner Shops Found</h3>
          <p>No verified rental shops currently match your selected island or search query.</p>
          <button class="btn-reset" (click)="onSelectIsland(null); searchQuery = ''; loadShops()">
            View All Andaman Shops
          </button>
        </div>
      } @else {
        <div class="shops-grid">
          @for (shop of shops(); track shop.publicId) {
            <article class="shop-card">
              <div class="shop-card-header">
                <div class="shop-avatar">
                  @if (shop.logoUrl) {
                    <img [src]="shop.logoUrl" [alt]="shop.tradeName" />
                  } @else {
                    <span class="avatar-letter">{{ shop.tradeName.charAt(0) }}</span>
                  }
                </div>
                <div class="shop-title-area">
                  <div class="title-row">
                    <h3 class="shop-name">{{ shop.tradeName }}</h3>
                    <span class="verified-badge" title="Verified IslandRide Partner">
                      <svg viewBox="0 0 24 24" fill="currentColor">
                        <path d="M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z"/>
                      </svg>
                      Verified
                    </span>
                  </div>
                  <span class="island-badge">{{ shop.islandName || 'Andaman & Nicobar' }}</span>
                </div>
              </div>

              <div class="shop-card-body">
                <p class="shop-desc">
                  {{ shop.description || 'Verified local operator providing quality self-drive vehicles, helmets, and roadside support.' }}
                </p>

                @if (shop.address) {
                  <p class="shop-address">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                      <path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"></path>
                      <circle cx="12" cy="10" r="3"></circle>
                    </svg>
                    <span>{{ shop.address }}</span>
                  </p>
                }

                <!-- Categories -->
                @if (shop.vehicleCategories && shop.vehicleCategories.length > 0) {
                  <div class="category-tags">
                    @for (cat of shop.vehicleCategories; track cat) {
                      <span class="cat-tag">{{ cat }}</span>
                    }
                  </div>
                }
              </div>

              <div class="shop-card-footer">
                <div class="pricing-summary">
                  <span class="rate-label">Starting From</span>
                  <span class="rate-value">
                    ₹{{ shop.minDailyRate > 0 ? (shop.minDailyRate | number:'1.0-0') : '500' }}
                    <small>/day</small>
                  </span>
                  <span class="fleet-count">{{ shop.vehicleCount }} active {{ shop.vehicleCount === 1 ? 'vehicle' : 'vehicles' }}</span>
                </div>

                <a [routerLink]="['/shops', shop.publicId]" class="btn-explore">
                  <span>Explore Shop & Fleet</span>
                  <span class="arrow">&rarr;</span>
                </a>
              </div>
            </article>
          }
        </div>
      }
    </div>
  `,
  styles: [`
    .shop-directory-container {
      max-width: 1240px;
      margin: 0 auto;
      padding: 1.5rem 1rem 4rem 1rem;
    }

    .directory-header {
      background: linear-gradient(135deg, var(--ir-navy) 0%, #0d4b58 100%);
      color: #ffffff;
      padding: 3rem 2rem;
      border-radius: var(--ir-radius-xl, 16px);
      margin-bottom: 2rem;
      box-shadow: 0 10px 25px rgba(15, 23, 42, 0.15);
      text-align: center;
    }

    .badge-tag {
      display: inline-block;
      background: rgba(22, 184, 166, 0.2);
      color: #5eead4;
      border: 1px solid rgba(22, 184, 166, 0.4);
      padding: 0.25rem 0.85rem;
      border-radius: 9999px;
      font-size: 0.75rem;
      font-weight: 700;
      letter-spacing: 0.05em;
      text-transform: uppercase;
      margin-bottom: 0.85rem;
    }

    .directory-header h1 {
      font-size: 2.25rem;
      font-weight: 800;
      letter-spacing: -0.025em;
      margin: 0 0 0.75rem 0;
      color: #ffffff;
    }

    .header-sub {
      color: #e2e8f0;
      max-width: 680px;
      margin: 0 auto 2rem auto;
      font-size: 1.05rem;
      line-height: 1.6;
    }

    .island-filter-bar {
      display: flex;
      justify-content: center;
      gap: 0.5rem;
      flex-wrap: wrap;
    }

    .island-pill {
      background: rgba(255, 255, 255, 0.12);
      color: #ffffff;
      border: 1px solid rgba(255, 255, 255, 0.2);
      border-radius: 9999px;
      padding: 0.5rem 1.25rem;
      font-size: 0.875rem;
      font-weight: 600;
      cursor: pointer;
      transition: all 0.2s ease;
    }

    .island-pill:hover {
      background: rgba(255, 255, 255, 0.22);
    }

    .island-pill.active {
      background: var(--ir-teal, #14b8a6);
      border-color: var(--ir-teal, #14b8a6);
      color: #ffffff;
      box-shadow: 0 4px 12px rgba(20, 184, 166, 0.35);
    }

    .controls-bar {
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 1.5rem;
      margin-bottom: 2rem;
      flex-wrap: wrap;
    }

    .search-box {
      position: relative;
      flex: 1;
      min-width: 280px;
      max-width: 480px;
    }

    .search-icon {
      position: absolute;
      left: 1rem;
      top: 50%;
      transform: translateY(-50%);
      width: 18px;
      height: 18px;
      color: #94a3b8;
    }

    .search-input {
      width: 100%;
      padding: 0.75rem 2.5rem 0.75rem 2.75rem;
      border: 1px solid #cbd5e1;
      border-radius: 9999px;
      font-size: 0.95rem;
      background: #ffffff;
      outline: none;
      transition: border-color 0.2s ease;
    }

    .search-input:focus {
      border-color: var(--ir-teal, #14b8a6);
      box-shadow: 0 0 0 3px rgba(20, 184, 166, 0.15);
    }

    .clear-btn {
      position: absolute;
      right: 1rem;
      top: 50%;
      transform: translateY(-50%);
      background: transparent;
      border: none;
      color: #94a3b8;
      cursor: pointer;
      font-size: 0.9rem;
    }

    .results-meta {
      display: flex;
      align-items: center;
      gap: 1.25rem;
      font-size: 0.875rem;
      color: #475569;
    }

    .stability-note {
      display: inline-flex;
      align-items: center;
      gap: 0.35rem;
      background: #f0fdf4;
      color: #166534;
      padding: 0.25rem 0.65rem;
      border-radius: 6px;
      font-size: 0.775rem;
      font-weight: 600;
    }

    .stability-note svg {
      width: 14px;
      height: 14px;
      color: #16a34a;
    }

    .shops-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(360px, 1fr));
      gap: 1.5rem;
    }

    .shop-card {
      background: #ffffff;
      border: 1px solid #e2e8f0;
      border-radius: 12px;
      padding: 1.5rem;
      display: flex;
      flex-direction: column;
      justify-content: space-between;
      box-shadow: 0 2px 8px rgba(0, 0, 0, 0.04);
      transition: transform 0.2s ease, box-shadow 0.2s ease;
    }

    .shop-card:hover {
      transform: translateY(-3px);
      box-shadow: 0 10px 20px rgba(0, 0, 0, 0.08);
      border-color: #cbd5e1;
    }

    .shop-card-header {
      display: flex;
      align-items: center;
      gap: 1rem;
      margin-bottom: 1rem;
    }

    .shop-avatar {
      width: 54px;
      height: 54px;
      border-radius: 10px;
      background: #f1f5f9;
      display: flex;
      align-items: center;
      justify-content: center;
      overflow: hidden;
      flex-shrink: 0;
      border: 1px solid #e2e8f0;
    }

    .shop-avatar img {
      width: 100%;
      height: 100%;
      object-fit: cover;
    }

    .avatar-letter {
      font-size: 1.5rem;
      font-weight: 700;
      color: var(--ir-teal, #14b8a6);
    }

    .shop-title-area {
      flex: 1;
    }

    .title-row {
      display: flex;
      align-items: center;
      gap: 0.5rem;
      margin-bottom: 0.25rem;
      flex-wrap: wrap;
    }

    .shop-name {
      font-size: 1.15rem;
      font-weight: 700;
      color: #0f172a;
      margin: 0;
    }

    .verified-badge {
      display: inline-flex;
      align-items: center;
      gap: 0.2rem;
      background: #ecfdf5;
      color: #059669;
      padding: 2px 6px;
      border-radius: 4px;
      font-size: 0.7rem;
      font-weight: 700;
    }

    .verified-badge svg {
      width: 12px;
      height: 12px;
    }

    .island-badge {
      display: inline-block;
      font-size: 0.75rem;
      color: #64748b;
      font-weight: 500;
    }

    .shop-card-body {
      margin-bottom: 1.25rem;
      flex: 1;
    }

    .shop-desc {
      font-size: 0.875rem;
      color: #475569;
      line-height: 1.5;
      margin-bottom: 0.75rem;
      display: -webkit-box;
      -webkit-line-clamp: 2;
      -webkit-box-orient: vertical;
      overflow: hidden;
    }

    .shop-address {
      display: flex;
      align-items: center;
      gap: 0.4rem;
      font-size: 0.8rem;
      color: #64748b;
      margin-bottom: 0.75rem;
    }

    .shop-address svg {
      width: 14px;
      height: 14px;
      flex-shrink: 0;
      color: #94a3b8;
    }

    .category-tags {
      display: flex;
      gap: 0.4rem;
      flex-wrap: wrap;
    }

    .cat-tag {
      background: #f8fafc;
      border: 1px solid #e2e8f0;
      color: #334155;
      font-size: 0.7rem;
      font-weight: 600;
      padding: 2px 8px;
      border-radius: 4px;
    }

    .shop-card-footer {
      display: flex;
      align-items: center;
      justify-content: space-between;
      padding-top: 1rem;
      border-top: 1px solid #f1f5f9;
      gap: 1rem;
    }

    .pricing-summary {
      display: flex;
      flex-direction: column;
    }

    .rate-label {
      font-size: 0.7rem;
      color: #64748b;
      text-transform: uppercase;
      letter-spacing: 0.04em;
    }

    .rate-value {
      font-size: 1.25rem;
      font-weight: 800;
      color: #0f172a;
    }

    .rate-value small {
      font-size: 0.75rem;
      font-weight: 500;
      color: #64748b;
    }

    .fleet-count {
      font-size: 0.75rem;
      color: #64748b;
    }

    .btn-explore {
      display: inline-flex;
      align-items: center;
      gap: 0.4rem;
      background: var(--ir-teal, #14b8a6);
      color: #ffffff;
      padding: 0.6rem 1rem;
      border-radius: 8px;
      font-size: 0.875rem;
      font-weight: 600;
      text-decoration: none;
      transition: background 0.2s ease;
    }

    .btn-explore:hover {
      background: #0d9488;
    }

    .arrow {
      transition: transform 0.2s ease;
    }

    .btn-explore:hover .arrow {
      transform: translateX(3px);
    }

    .loading-state, .empty-state {
      text-align: center;
      padding: 4rem 1rem;
    }

    .spinner {
      width: 40px;
      height: 40px;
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
      font-size: 3rem;
      margin-bottom: 1rem;
    }

    .empty-state h3 {
      font-size: 1.25rem;
      font-weight: 700;
      color: #0f172a;
      margin-bottom: 0.5rem;
    }

    .empty-state p {
      color: #64748b;
      margin-bottom: 1.5rem;
    }

    .btn-reset {
      background: var(--ir-navy, #0f172a);
      color: #ffffff;
      border: none;
      padding: 0.6rem 1.25rem;
      border-radius: 8px;
      font-size: 0.875rem;
      font-weight: 600;
      cursor: pointer;
    }

    @media (max-width: 768px) {
      .directory-header {
        padding: 2rem 1rem;
      }
      .directory-header h1 {
        font-size: 1.75rem;
      }
      .controls-bar {
        flex-direction: column;
        align-items: stretch;
      }
      .search-box {
        max-width: 100%;
      }
      .shops-grid {
        grid-template-columns: 1fr;
      }
    }
  `]
})
export class ShopDirectoryComponent implements OnInit {
  private readonly shopService = inject(ShopService);
  private readonly catalogService = inject(CatalogService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  readonly islands = signal<IslandDto[]>([]);
  readonly shops = signal<PublicShopSummaryDto[]>([]);
  readonly selectedIslandId = signal<number | null>(null);
  readonly loading = signal<boolean>(true);

  searchQuery = '';

  ngOnInit(): void {
    this.loadIslands();

    this.route.queryParams.subscribe((params) => {
      const islId = params['islandId'] ? Number(params['islandId']) : null;
      this.selectedIslandId.set(islId);
      this.searchQuery = params['search'] || '';
      this.loadShops();
    });
  }

  loadIslands(): void {
    this.catalogService.getIslands().subscribe({
      next: (data) => this.islands.set(data),
      error: () => this.islands.set([]),
    });
  }

  loadShops(): void {
    this.loading.set(true);
    const islandId = this.selectedIslandId() ?? undefined;
    this.shopService.listShops(islandId, this.searchQuery).subscribe({
      next: (page) => {
        this.shops.set(page.content);
        this.loading.set(false);
      },
      error: () => {
        this.shops.set([]);
        this.loading.set(false);
      },
    });
  }

  onSelectIsland(islandId: number | null): void {
    this.selectedIslandId.set(islandId);
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { islandId: islandId || null, search: this.searchQuery || null },
      queryParamsHandling: 'merge',
    });
  }

  onSearchChange(): void {
    this.loadShops();
  }
}

