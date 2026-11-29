import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { CatalogService } from '../../core/services/catalog.service';
import { ShopService } from '../../core/services/shop.service';
import { IslandDto, VehicleCategoryDto } from '../../core/models/vehicle.models';
import { PublicShopSummaryDto } from '../../core/models/shop.models';

@Component({
  selector: 'app-home',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="home-container">
      <!-- Tourism Marketplace Hero -->
      <section class="hero-card">
        <div class="hero-tag">Andaman & Nicobar Tourism Services Marketplace</div>
        <h1>Discover & Experience the Andaman Islands</h1>
        <p class="hero-sub">
          The verified marketplace for shop-first vehicle rentals, pre-booked cabs & group transport, certified local guides, and island events.
        </p>

        <!-- Quick Island Selection Pills -->
        <div class="island-pills">
          @for (isl of islands(); track isl.id) {
            <button
              type="button"
              class="island-pill"
              [class.active]="islandId === isl.id"
              (click)="selectIsland(isl.id)"
            >
              <span class="pill-dot"></span>
              {{ isl.displayAlias || isl.name }}
            </button>
          }
        </div>

        <!-- Quick Search Form -->
        <form class="quick-search" (ngSubmit)="search()">
          <div class="qs-field">
            <label for="home-island">Island</label>
            <select id="home-island" [(ngModel)]="islandId" name="islandId" class="qs-input">
              <option [ngValue]="null">All Andaman Islands</option>
              @for (isl of islands(); track isl.id) {
                <option [ngValue]="isl.id">{{ isl.displayAlias || isl.name }}</option>
              }
            </select>
          </div>

          <div class="qs-field">
            <label for="home-cat">Vehicle Category</label>
            <select id="home-cat" [(ngModel)]="categoryId" name="categoryId" class="qs-input">
              <option [ngValue]="null">All Categories</option>
              @for (cat of categories(); track cat.id) {
                <option [ngValue]="cat.id">{{ cat.name }}</option>
              }
            </select>
          </div>

          <div class="qs-field">
            <label for="home-start">Pickup Date & Time</label>
            <input id="home-start" type="datetime-local" [(ngModel)]="startLocal" name="startLocal" class="qs-input" />
          </div>

          <div class="qs-field">
            <label for="home-end">Return Date & Time</label>
            <input id="home-end" type="datetime-local" [(ngModel)]="endLocal" name="endLocal" class="qs-input" />
          </div>

          <div class="qs-actions">
            <button type="submit" class="ir-btn ir-btn-primary qs-btn">Search Fleet</button>
            <a [routerLink]="['/shops']" [queryParams]="{ islandId: islandId || null }" class="btn-browse-shops">
              Browse Shops &rarr;
            </a>
          </div>
        </form>
      </section>

      <!-- 5-Service Tourism Marketplace Grid -->
      <section class="services-overview">
        <div class="section-title-wrap">
          <span class="section-badge">All-In-One Tourism</span>
          <h2>Explore Island Services</h2>
          <p class="section-sub">Choose your preferred way to discover the Andaman & Nicobar archipelago</p>
        </div>

        <div class="services-grid">
          <!-- 1. Vehicle Rentals -->
          <a routerLink="/shops" class="service-card">
            <div class="service-icon-wrap icon-rental">🛵</div>
            <div class="service-content">
              <div class="service-title-row">
                <h3>Vehicle Rentals</h3>
                <span class="service-status active">Shop-First</span>
              </div>
              <p>Self-drive scooters, motorcycles, sedans & 4x4 jeeps from verified island shops.</p>
              <span class="service-link">Browse Island Shops &rarr;</span>
            </div>
          </a>

          <!-- 2. Pre-booked Cabs & Group Transport -->
          <a routerLink="/cabs" class="service-card">
            <div class="service-icon-wrap icon-cab">🚖</div>
            <div class="service-content">
              <div class="service-title-row">
                <h3>Cabs & Group Transport</h3>
                <span class="service-status">Cars & Minibuses</span>
              </div>
              <p>Airport & jetty pickups, sightseeing sedans, SUVs, tempo travellers and charter minibuses.</p>
              <span class="service-link">View Cab & Charter Options &rarr;</span>
            </div>
          </a>

          <!-- 3. Local Guides -->
          <a routerLink="/guides" class="service-card">
            <div class="service-icon-wrap icon-guide">🧭</div>
            <div class="service-content">
              <div class="service-title-row">
                <h3>Local Guides</h3>
                <span class="service-status">Verified Experts</span>
              </div>
              <p>Certified multilingual guides for Cellular Jail, heritage tours & coral reef trails.</p>
              <span class="service-link">Find Local Guides &rarr;</span>
            </div>
          </a>

          <!-- 4. Island Events -->
          <a routerLink="/events" class="service-card">
            <div class="service-icon-wrap icon-event">🎉</div>
            <div class="service-content">
              <div class="service-title-row">
                <h3>Island Events</h3>
                <span class="service-status">15-Day Prior Window</span>
              </div>
              <p>Beachside cultural evenings, seafood festivals & music galas across Havelock.</p>
              <span class="service-link">Discover Events &rarr;</span>
            </div>
          </a>
        </div>
      </section>

      <!-- Verified Partner Shops Showcase -->
      @if (featuredShops().length > 0) {
        <section class="shops-showcase">
          <div class="section-title-wrap">
            <span class="section-badge">Verified Local Operators</span>
            <h2>Top Island Rental Shops</h2>
            <p class="section-sub">Direct storefronts of verified local Andaman operators</p>
          </div>

          <div class="shops-grid">
            @for (shop of featuredShops(); track shop.publicId) {
              <article class="featured-shop-card">
                <div class="f-shop-header">
                  <div class="f-shop-logo">
                    @if (shop.logoUrl) {
                      <img [src]="shop.logoUrl" [alt]="shop.tradeName" />
                    } @else {
                      <span>{{ shop.tradeName.charAt(0) }}</span>
                    }
                  </div>
                  <div>
                    <h3 class="f-shop-title">{{ shop.tradeName }}</h3>
                    <span class="f-shop-island">{{ shop.islandName || 'Andaman Islands' }}</span>
                  </div>
                </div>

                <p class="f-shop-desc">
                  {{ shop.description || 'Verified local operator offering well-maintained rental vehicles and roadside support.' }}
                </p>

                <div class="f-shop-footer">
                  <div class="f-shop-pricing">
                    <span class="from-text">From</span>
                    <span class="price-val">₹{{ shop.minDailyRate > 0 ? (shop.minDailyRate | number:'1.0-0') : '500' }}</span>
                    <span class="period">/day</span>
                  </div>
                  <a [routerLink]="['/shops', shop.publicId]" class="btn-shop-view">
                    View Fleet &rarr;
                  </a>
                </div>
              </article>
            }
          </div>

          <div class="view-all-center">
            <a routerLink="/shops" class="btn-view-all">View All Verified Island Shops &rarr;</a>
          </div>
        </section>
      }

      <!-- Trust Highlights Bar -->
      <section class="trust-bar">
        <div class="trust-item">
          <div class="trust-icon">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
          </div>
          <div>
            <strong>Ring-Fenced Security Deposits</strong>
            <p>Protected in dedicated trust escrow, released promptly post-trip.</p>
          </div>
        </div>
        <div class="trust-item">
          <div class="trust-icon">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M12 6v6l4 2"/></svg>
          </div>
          <div>
            <strong>Ferry & Weather Protection</strong>
            <p>Full refunds or priority reschedule if cyclone or DSS ferry delays strike.</p>
          </div>
        </div>
        <div class="trust-item">
          <div class="trust-icon">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
          </div>
          <div>
            <strong>Zero Hidden Counter Fees</strong>
            <p>Transparent quotes with GST & helmet included. No jetty surcharges.</p>
          </div>
        </div>
      </section>

      <!-- Island Hubs Guide -->
      <section class="highlights">
        <div class="section-title-wrap">
          <span class="section-badge">Destinations</span>
          <h2>Rentals Across Andaman Hubs</h2>
          <p class="section-sub">Pick up your ride right at airport terminals, ferry jetties, or hotel deliver hubs</p>
        </div>

        <div class="island-grid">
          @for (isl of islands(); track isl.id) {
            <a [routerLink]="['/shops']" [queryParams]="{ islandId: isl.id }" class="island-card">
              <div class="island-card-top">
                <h3>{{ isl.displayAlias || isl.name }}</h3>
                <span class="view-pill">Explore Shops &rarr;</span>
              </div>
              <p class="island-desc">{{ isl.description || 'Verified local partner hubs and direct jetty pickup available.' }}</p>
            </a>
          }
        </div>
      </section>

      <!-- Become Partner CTA Banner -->
      <section class="become-partner-cta">
        <div class="bp-banner-card">
          <div class="bp-banner-text">
            <h2>Are You a Local Andaman Tourism Operator?</h2>
            <p>
              Join IslandRide's multi-service marketplace. List your vehicle rental fleet, offer airport cab transfers, group charter transport, or guide visitors across the islands with competitive partner payouts and transparent commission.
            </p>
          </div>
          <a routerLink="/become-a-partner" class="btn-bp-apply">
            Become a Partner &rarr;
          </a>
        </div>
      </section>
    </div>
  `,
  styles: [`
    .home-container {
      margin-bottom: 3rem;
    }

    .hero-card {
      background: linear-gradient(145deg, var(--ir-navy) 0%, #1a4f62 60%, var(--ir-teal) 140%);
      color: #ffffff;
      padding: 3.5rem 2.5rem;
      border-radius: var(--ir-radius-xl, 16px);
      text-align: center;
      box-shadow: 0 10px 30px rgba(15, 23, 42, 0.2);
      position: relative;
      overflow: hidden;
      margin-bottom: 2.5rem;
    }

    .hero-tag {
      display: inline-block;
      background: rgba(22, 184, 166, 0.2);
      color: #5eead4;
      border: 1px solid rgba(22, 184, 166, 0.4);
      padding: 0.25rem 0.875rem;
      border-radius: 9999px;
      font-size: 0.75rem;
      font-weight: 700;
      letter-spacing: 0.05em;
      text-transform: uppercase;
      margin-bottom: 1rem;
    }

    .hero-card h1 {
      font-size: 2.5rem;
      font-weight: 800;
      line-height: 1.2;
      margin: 0 0 0.75rem 0;
      color: #ffffff;
      letter-spacing: -0.025em;
    }

    .hero-sub {
      font-size: 1.1rem;
      color: #e2e8f0;
      max-width: 720px;
      margin: 0 auto 2rem auto;
      line-height: 1.6;
    }

    .island-pills {
      display: flex;
      justify-content: center;
      gap: 0.625rem;
      margin-bottom: 2rem;
      flex-wrap: wrap;
    }

    .island-pill {
      background: rgba(255, 255, 255, 0.12);
      color: #ffffff;
      border: 1px solid rgba(255, 255, 255, 0.2);
      border-radius: 9999px;
      padding: 0.4rem 1rem;
      font-size: 0.8125rem;
      font-weight: 600;
      cursor: pointer;
      display: inline-flex;
      align-items: center;
      gap: 0.4rem;
      transition: all 0.2s ease;
      min-height: 36px;
    }

    .island-pill:hover {
      background: rgba(255, 255, 255, 0.22);
      border-color: rgba(255, 255, 255, 0.4);
    }

    .island-pill.active {
      background: var(--ir-teal, #14b8a6);
      border-color: var(--ir-teal, #14b8a6);
      color: #ffffff;
      box-shadow: 0 2px 8px rgba(22, 184, 166, 0.4);
    }

    .pill-dot {
      width: 6px;
      height: 6px;
      border-radius: 50%;
      background: #5eead4;
    }

    .quick-search {
      display: flex;
      gap: 0.75rem;
      background: #ffffff;
      padding: 1rem;
      border-radius: 12px;
      box-shadow: 0 4px 20px rgba(0, 0, 0, 0.15);
      flex-wrap: wrap;
      align-items: flex-end;
      text-align: left;
    }

    .qs-field {
      flex: 1;
      min-width: 170px;
      display: flex;
      flex-direction: column;
      gap: 0.25rem;
    }

    .qs-field label {
      font-size: 0.75rem;
      font-weight: 700;
      color: #475569;
      text-transform: uppercase;
      letter-spacing: 0.04em;
    }

    .qs-input {
      padding: 0.6rem 0.75rem;
      border: 1px solid #cbd5e1;
      border-radius: 6px;
      font-size: 0.875rem;
      color: #0f172a;
      background: #ffffff;
      outline: none;
      width: 100%;
    }

    .qs-actions {
      display: flex;
      gap: 0.5rem;
      align-items: center;
    }

    .qs-btn {
      padding: 0.65rem 1.25rem;
      font-weight: 700;
      white-space: nowrap;
      background: var(--ir-teal, #14b8a6);
      color: #ffffff;
      border: none;
      border-radius: 6px;
      cursor: pointer;
    }

    .btn-browse-shops {
      padding: 0.65rem 1rem;
      font-weight: 600;
      white-space: nowrap;
      background: #f1f5f9;
      color: var(--ir-navy, #0f172a);
      border-radius: 6px;
      text-decoration: none;
      font-size: 0.875rem;
    }

    .services-overview {
      margin-bottom: 3.5rem;
    }

    .section-title-wrap {
      text-align: center;
      margin-bottom: 2rem;
    }

    .section-badge {
      display: inline-block;
      background: #ecfdf5;
      color: #059669;
      padding: 2px 10px;
      border-radius: 9999px;
      font-size: 0.75rem;
      font-weight: 700;
      text-transform: uppercase;
      letter-spacing: 0.05em;
      margin-bottom: 0.5rem;
    }

    .section-title-wrap h2 {
      font-size: 1.85rem;
      font-weight: 800;
      color: var(--ir-navy, #0f172a);
      margin: 0 0 0.5rem 0;
    }

    .section-sub {
      color: #64748b;
      font-size: 1rem;
      margin: 0;
    }

    .services-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
      gap: 1.25rem;
    }

    .service-card {
      background: #ffffff;
      border: 1px solid #e2e8f0;
      border-radius: 12px;
      padding: 1.5rem;
      display: flex;
      flex-direction: column;
      text-decoration: none;
      box-shadow: 0 2px 6px rgba(0, 0, 0, 0.03);
      transition: all 0.2s ease;
    }

    .service-card:hover {
      transform: translateY(-3px);
      box-shadow: 0 8px 18px rgba(0, 0, 0, 0.08);
      border-color: var(--ir-teal, #14b8a6);
    }

    .service-icon-wrap {
      width: 48px;
      height: 48px;
      border-radius: 10px;
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 1.5rem;
      margin-bottom: 1rem;
      background: #f8fafc;
      border: 1px solid #e2e8f0;
    }

    .service-title-row {
      display: flex;
      align-items: center;
      justify-content: space-between;
      margin-bottom: 0.4rem;
    }

    .service-card h3 {
      font-size: 1.1rem;
      font-weight: 700;
      color: #0f172a;
      margin: 0;
    }

    .service-status {
      font-size: 0.65rem;
      font-weight: 700;
      background: #f1f5f9;
      color: #475569;
      padding: 2px 6px;
      border-radius: 4px;
      text-transform: uppercase;
    }

    .service-status.active {
      background: #ecfdf5;
      color: #059669;
    }

    .service-card p {
      font-size: 0.85rem;
      color: #64748b;
      line-height: 1.5;
      margin: 0 0 1rem 0;
      flex: 1;
    }

    .service-link {
      font-size: 0.825rem;
      font-weight: 700;
      color: var(--ir-teal, #14b8a6);
    }

    .shops-showcase {
      margin-bottom: 3.5rem;
    }

    .shops-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
      gap: 1.5rem;
      margin-bottom: 2rem;
    }

    .featured-shop-card {
      background: #ffffff;
      border: 1px solid #e2e8f0;
      border-radius: 12px;
      padding: 1.5rem;
      display: flex;
      flex-direction: column;
      box-shadow: 0 2px 8px rgba(0, 0, 0, 0.04);
      transition: all 0.2s ease;
    }

    .featured-shop-card:hover {
      transform: translateY(-2px);
      box-shadow: 0 8px 16px rgba(0, 0, 0, 0.07);
    }

    .f-shop-header {
      display: flex;
      align-items: center;
      gap: 1rem;
      margin-bottom: 0.75rem;
    }

    .f-shop-logo {
      width: 48px;
      height: 48px;
      border-radius: 8px;
      background: #f1f5f9;
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 1.25rem;
      font-weight: 700;
      color: var(--ir-teal, #14b8a6);
      border: 1px solid #e2e8f0;
    }

    .f-shop-logo img {
      width: 100%;
      height: 100%;
      object-fit: cover;
      border-radius: 8px;
    }

    .f-shop-title {
      font-size: 1.1rem;
      font-weight: 700;
      color: #0f172a;
      margin: 0;
    }

    .f-shop-island {
      font-size: 0.8rem;
      color: #64748b;
    }

    .f-shop-desc {
      font-size: 0.85rem;
      color: #475569;
      line-height: 1.5;
      margin: 0 0 1.25rem 0;
      flex: 1;
    }

    .f-shop-footer {
      display: flex;
      align-items: center;
      justify-content: space-between;
      padding-top: 0.75rem;
      border-top: 1px solid #f1f5f9;
    }

    .f-shop-pricing {
      display: flex;
      align-items: baseline;
      gap: 0.25rem;
    }

    .from-text {
      font-size: 0.75rem;
      color: #64748b;
    }

    .f-shop-pricing .price-val {
      font-size: 1.15rem;
      font-weight: 800;
      color: #0f172a;
    }

    .f-shop-pricing .period {
      font-size: 0.75rem;
      color: #64748b;
    }

    .btn-shop-view {
      font-size: 0.85rem;
      font-weight: 700;
      color: var(--ir-teal, #14b8a6);
      text-decoration: none;
    }

    .view-all-center {
      text-align: center;
    }

    .btn-view-all {
      display: inline-block;
      background: var(--ir-navy, #0f172a);
      color: #ffffff;
      padding: 0.75rem 1.75rem;
      border-radius: 8px;
      font-size: 0.95rem;
      font-weight: 600;
      text-decoration: none;
    }

    .trust-bar {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(260px, 1fr));
      gap: 1.5rem;
      background: #f8fafc;
      border: 1px solid #e2e8f0;
      border-radius: 12px;
      padding: 1.75rem;
      margin-bottom: 3.5rem;
    }

    .trust-item {
      display: flex;
      gap: 1rem;
      align-items: flex-start;
    }

    .trust-icon {
      width: 40px;
      height: 40px;
      border-radius: 8px;
      background: #ffffff;
      display: flex;
      align-items: center;
      justify-content: center;
      flex-shrink: 0;
      border: 1px solid #cbd5e1;
      color: var(--ir-teal, #14b8a6);
    }

    .trust-icon svg {
      width: 20px;
      height: 20px;
    }

    .trust-item strong {
      font-size: 0.95rem;
      color: #0f172a;
      display: block;
      margin-bottom: 0.25rem;
    }

    .trust-item p {
      font-size: 0.825rem;
      color: #64748b;
      margin: 0;
      line-height: 1.4;
    }

    .highlights {
      margin-bottom: 3.5rem;
    }

    .island-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(260px, 1fr));
      gap: 1.25rem;
    }

    .island-card {
      background: #ffffff;
      border: 1px solid #e2e8f0;
      border-radius: 12px;
      padding: 1.5rem;
      text-decoration: none;
      transition: all 0.2s ease;
    }

    .island-card:hover {
      transform: translateY(-2px);
      border-color: var(--ir-teal, #14b8a6);
      box-shadow: 0 6px 12px rgba(0, 0, 0, 0.05);
    }

    .island-card-top {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 0.5rem;
    }

    .island-card h3 {
      font-size: 1.1rem;
      font-weight: 700;
      color: #0f172a;
      margin: 0;
    }

    .view-pill {
      font-size: 0.75rem;
      font-weight: 600;
      color: var(--ir-teal, #14b8a6);
    }

    .island-desc {
      font-size: 0.825rem;
      color: #64748b;
      margin: 0;
      line-height: 1.4;
    }

    .become-partner-cta {
      margin-top: 1rem;
    }

    .bp-banner-card {
      background: linear-gradient(135deg, #064e3b 0%, #065f46 100%);
      color: #ffffff;
      border-radius: 16px;
      padding: 2.5rem;
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 2rem;
      flex-wrap: wrap;
    }

    .bp-banner-text h2 {
      font-size: 1.6rem;
      font-weight: 800;
      margin: 0 0 0.5rem 0;
    }

    .bp-banner-text p {
      font-size: 0.95rem;
      color: #a7f3d0;
      max-width: 650px;
      margin: 0;
      line-height: 1.5;
    }

    .btn-bp-apply {
      background: #ffffff;
      color: #064e3b;
      padding: 0.85rem 1.75rem;
      border-radius: 8px;
      font-size: 1rem;
      font-weight: 800;
      text-decoration: none;
      white-space: nowrap;
      transition: background 0.2s ease;
    }

    .btn-bp-apply:hover {
      background: #ecfdf5;
    }

    @media (max-width: 768px) {
      .hero-card {
        padding: 2rem 1rem;
      }
      .hero-card h1 {
        font-size: 1.85rem;
      }
      .quick-search {
        flex-direction: column;
      }
      .qs-field {
        width: 100%;
      }
      .qs-actions {
        width: 100%;
        flex-direction: column;
      }
      .qs-btn, .btn-browse-shops {
        width: 100%;
        text-align: center;
      }
      .bp-banner-card {
        flex-direction: column;
        text-align: center;
      }
    }
  `]
})
export class HomeComponent implements OnInit {
  private readonly catalogService = inject(CatalogService);
  private readonly shopService = inject(ShopService);
  private readonly router = inject(Router);

  islands = signal<IslandDto[]>([]);
  categories = signal<VehicleCategoryDto[]>([]);
  featuredShops = signal<PublicShopSummaryDto[]>([]);

  islandId: number | null = null;
  categoryId: number | null = null;
  startLocal = '';
  endLocal = '';

  ngOnInit(): void {
    this.catalogService.getIslands().subscribe({
      next: (d) => this.islands.set(d),
      error: () => this.islands.set([]),
    });

    this.catalogService.getCategories().subscribe({
      next: (d) => this.categories.set(d),
      error: () => this.categories.set([]),
    });

    this.shopService.listShops(undefined, undefined, 0, 6).subscribe({
      next: (page) => this.featuredShops.set(page.content),
      error: () => this.featuredShops.set([]),
    });
  }

  selectIsland(id: number): void {
    this.islandId = this.islandId === id ? null : id;
  }

  search(): void {
    this.router.navigate(['/search'], {
      queryParams: {
        islandId: this.islandId || null,
        categoryId: this.categoryId || null,
        startLocal: this.startLocal || null,
        endLocal: this.endLocal || null,
      },
    });
  }
}
