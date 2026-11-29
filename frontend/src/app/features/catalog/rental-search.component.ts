import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
import { CatalogService } from '../../core/services/catalog.service';
import { ShopService } from '../../core/services/shop.service';
import { AuthService } from '../../core/services/auth.service';
import { BookingService } from '../../core/services/booking.service';
import { BookingStateService } from '../../core/services/booking-state.service';
import {
  IslandDto,
  VehicleCategoryDto,
  PublicVehicleSummaryDto,
  PageResponse
} from '../../core/models/vehicle.models';
import { PublicShopSummaryDto } from '../../core/models/shop.models';

export type RentalSeaterCategory = 'ALL' | 'TWO_WHEELER' | 'FOUR_SEATER' | 'SEVEN_SEATER' | 'GROUP_VEHICLE';

@Component({
  selector: 'app-rental-search',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="rental-search-page">
      <!-- Hero & Progress Stepper -->
      <header class="rs-header">
        <div class="rs-container">
          <div class="rs-badge">Self-Drive Vehicle Rentals</div>
          <h1>Find & Book Your Island Vehicle</h1>
          <p class="rs-sub">Direct rental from verified island shops across Andaman & Nicobar. No hidden charges.</p>

          <!-- Stepper Progress Bar -->
          <div class="stepper-wrap">
            <div
              class="step-item"
              [class.active]="currentStep() === 1"
              [class.completed]="currentStep() > 1"
              (click)="goToStep(1)"
            >
              <div class="step-num">1</div>
              <span class="step-label">Select Island</span>
            </div>
            <div class="step-line" [class.filled]="currentStep() > 1"></div>

            <div
              class="step-item"
              [class.active]="currentStep() === 2"
              [class.completed]="currentStep() > 2"
              (click)="goToStep(2)"
            >
              <div class="step-num">2</div>
              <span class="step-label">Dates & Duration</span>
            </div>
            <div class="step-line" [class.filled]="currentStep() > 2"></div>

            <div
              class="step-item"
              [class.active]="currentStep() === 3"
              [class.completed]="currentStep() > 3"
              (click)="goToStep(3)"
            >
              <div class="step-num">3</div>
              <span class="step-label">Category & Seats</span>
            </div>
            <div class="step-line" [class.filled]="currentStep() > 3"></div>

            <div
              class="step-item"
              [class.active]="currentStep() === 4"
            >
              <div class="step-num">4</div>
              <span class="step-label">Available Fleet</span>
            </div>
          </div>
        </div>
      </header>

      <main class="rs-container main-content">
        <!-- Error & Info Messages -->
        @if (validationError()) {
          <div class="ir-alert ir-alert-error mb-lg">
            <span>{{ validationError() }}</span>
            <button type="button" class="btn-dismiss" (click)="validationError.set(null)">×</button>
          </div>
        }

        <!-- ================================================================= -->
        <!-- STEP 1: Select Island                                             -->
        <!-- ================================================================= -->
        @if (currentStep() === 1) {
          <section class="step-card">
            <div class="step-card-header">
              <h2>Step 1: Where do you need the rental?</h2>
              <p class="muted">Select the destination island for self-drive vehicle pickup.</p>
            </div>

            @if (loadingIslands()) {
              <div class="loading-state">Loading available islands...</div>
            } @else {
              <div class="island-grid">
                @for (isl of islands(); track isl.id) {
                  <div
                    class="island-choice-card"
                    [class.selected]="selectedIslandId() === isl.id"
                    (click)="selectIsland(isl.id)"
                  >
                    <div class="island-icon">🏝️</div>
                    <div class="island-details">
                      <h3>{{ isl.displayAlias || isl.name }}</h3>
                      <p class="island-desc">{{ isl.description || 'Verified local partner shops available' }}</p>
                      <span class="hub-tag">Code: {{ isl.code }}</span>
                    </div>
                    <div class="radio-indicator">
                      <span class="dot" *ngIf="selectedIslandId() === isl.id"></span>
                    </div>
                  </div>
                }
              </div>
            }

            <div class="step-actions">
              <button
                type="button"
                class="ir-btn ir-btn-primary"
                [disabled]="!selectedIslandId()"
                (click)="nextFromIsland()"
              >
                Continue to Dates &rarr;
              </button>
            </div>
          </section>
        }

        <!-- ================================================================= -->
        <!-- STEP 2: Select Pickup and Return Dates & Duration Calculation    -->
        <!-- ================================================================= -->
        @if (currentStep() === 2) {
          <section class="step-card">
            <div class="step-card-header">
              <h2>Step 2: Choose Rental Period</h2>
              <p class="muted">Select pickup date/time and return date/time. Duration is automatically computed.</p>
            </div>

            <div class="dates-form-grid">
              <div class="date-input-group">
                <label for="pickup-dt">Pickup Date & Time</label>
                <input
                  id="pickup-dt"
                  type="datetime-local"
                  [(ngModel)]="pickupDateLocal"
                  (ngModelChange)="onDateChange()"
                  class="ir-input"
                />
                <span class="hint">Standard partner shop pickup from 08:00 AM</span>
              </div>

              <div class="date-input-group">
                <label for="return-dt">Return Date & Time</label>
                <input
                  id="return-dt"
                  type="datetime-local"
                  [(ngModel)]="returnDateLocal"
                  (ngModelChange)="onDateChange()"
                  class="ir-input"
                />
                <span class="hint">Return to the same island operating hub</span>
              </div>
            </div>

            <!-- Automatic Duration Calculation Widget -->
            @if (durationInfo()) {
              <div class="duration-callout">
                <div class="duration-badge">
                  <span class="duration-icon">⏱️</span>
                  <div>
                    <span class="duration-title">Calculated Rental Duration:</span>
                    <strong class="duration-val">{{ durationInfo()!.label }}</strong>
                  </div>
                </div>
                <div class="duration-meta">
                  <span>Total Hours: <strong>{{ durationInfo()!.hours }} hrs</strong></span>
                  <span>Billable Days: <strong>{{ durationInfo()!.billableDays }} Day(s)</strong></span>
                  <span>Turnaround Buffer: <strong>Included</strong></span>
                </div>
              </div>
            }

            <div class="step-actions split">
              <button type="button" class="ir-btn ir-btn-outline" (click)="goToStep(1)">
                &larr; Back to Island
              </button>
              <button
                type="button"
                class="ir-btn ir-btn-primary"
                [disabled]="!durationInfo() || durationInfo()!.hours < 2"
                (click)="nextFromDates()"
              >
                Continue to Categories &rarr;
              </button>
            </div>
          </section>
        }

        <!-- ================================================================= -->
        <!-- STEP 3: Select Vehicle Category & Seater                         -->
        <!-- ================================================================= -->
        @if (currentStep() === 3) {
          <section class="step-card">
            <div class="step-card-header">
              <h2>Step 3: Select Vehicle Category</h2>
              <p class="muted">Choose the vehicle seating size that fits your travel party.</p>
            </div>

            <div class="seater-grid">
              <!-- 2-Wheeler -->
              <div
                class="seater-card"
                [class.selected]="selectedSeater() === 'TWO_WHEELER'"
                (click)="selectSeater('TWO_WHEELER')"
              >
                <div class="seater-icon">🛵</div>
                <div class="seater-info">
                  <h3>Scooters & Bikes</h3>
                  <span class="seats-pill">2 Seater</span>
                  <p>Honda Activa, Vespa, Royal Enfield. Ideal for budget solo and couple island exploration.</p>
                </div>
                <div class="radio-indicator">
                  <span class="dot" *ngIf="selectedSeater() === 'TWO_WHEELER'"></span>
                </div>
              </div>

              <!-- 4 Seater -->
              <div
                class="seater-card"
                [class.selected]="selectedSeater() === 'FOUR_SEATER'"
                (click)="selectSeater('FOUR_SEATER')"
              >
                <div class="seater-icon">🚗</div>
                <div class="seater-info">
                  <h3>4 Seater Cars</h3>
                  <span class="seats-pill">4–5 Seater</span>
                  <p>Swift, Baleno, WagonR & Thar 4x4. Air-conditioned comfort for small families and couples.</p>
                </div>
                <div class="radio-indicator">
                  <span class="dot" *ngIf="selectedSeater() === 'FOUR_SEATER'"></span>
                </div>
              </div>

              <!-- 7 Seater -->
              <div
                class="seater-card"
                [class.selected]="selectedSeater() === 'SEVEN_SEATER'"
                (click)="selectSeater('SEVEN_SEATER')"
              >
                <div class="seater-icon">🚙</div>
                <div class="seater-info">
                  <h3>7 Seater SUVs & MUVs</h3>
                  <span class="seats-pill">6–7 Seater</span>
                  <p>Toyota Innova Crysta, Maruti Ertiga, Scorpio. Generous legroom and luggage capacity.</p>
                </div>
                <div class="radio-indicator">
                  <span class="dot" *ngIf="selectedSeater() === 'SEVEN_SEATER'"></span>
                </div>
              </div>

              <!-- Group Vehicle (Where applicable to rental model) -->
              <div
                class="seater-card"
                [class.selected]="selectedSeater() === 'GROUP_VEHICLE'"
                (click)="selectSeater('GROUP_VEHICLE')"
              >
                <div class="seater-icon">🚐</div>
                <div class="seater-info">
                  <h3>Group Vehicles</h3>
                  <span class="seats-pill">9–14 Seater</span>
                  <p>Force Urbania, Tempo Travellers. Large family groups with self-drive or hired driver option.</p>
                </div>
                <div class="radio-indicator">
                  <span class="dot" *ngIf="selectedSeater() === 'GROUP_VEHICLE'"></span>
                </div>
              </div>
            </div>

            <div class="step-actions split">
              <button type="button" class="ir-btn ir-btn-outline" (click)="goToStep(2)">
                &larr; Back to Dates
              </button>
              <button
                type="button"
                class="ir-btn ir-btn-primary"
                [disabled]="!selectedSeater()"
                (click)="executeRentalSearch()"
              >
                View Available Fleet &rarr;
              </button>
            </div>
          </section>
        }

        <!-- ================================================================= -->
        <!-- STEP 4 / 5: Display Matching Rental Shops & Available Fleet       -->
        <!-- ================================================================= -->
        @if (currentStep() === 4) {
          <section class="results-view">
            <!-- Active Search Summary Bar -->
            <div class="search-summary-bar">
              <div class="summary-tokens">
                <span class="token">
                  <strong>Island:</strong> {{ getSelectedIslandName() }}
                </span>
                <span class="token">
                  <strong>Duration:</strong> {{ durationInfo()?.label }}
                </span>
                <span class="token">
                  <strong>Category:</strong> {{ getCategoryLabel() }}
                </span>
              </div>
              <button type="button" class="ir-btn ir-btn-outline btn-sm" (click)="goToStep(1)">
                ✏️ Modify Search
              </button>
            </div>

            @if (searchingVehicles()) {
              <div class="loading-state">
                <div class="spinner"></div>
                <p>Checking live fleet availability across verified island rental shops...</p>
              </div>
            } @else {
              <!-- Available Matching Fleet -->
              <div class="results-header">
                <div>
                  <h2>Available Rental Fleet ({{ matchingVehicles().length }})</h2>
                  <p class="muted">Available for your selected dates. No double-bookings or blocked periods.</p>
                </div>
              </div>

              @if (matchingVehicles().length === 0) {
                <div class="empty-results-box">
                  <div class="empty-icon">🔍</div>
                  <h3>No vehicles available for these exact dates</h3>
                  <p class="muted">All {{ getCategoryLabel() }} vehicles are currently reserved on {{ getSelectedIslandName() }} for the requested duration.</p>
                  <div class="empty-actions">
                    <button type="button" class="ir-btn ir-btn-primary btn-sm" (click)="selectSeater('ALL'); executeRentalSearch()">
                      Show All Categories on this Island
                    </button>
                    <button type="button" class="ir-btn ir-btn-outline btn-sm" (click)="goToStep(2)">
                      Change Dates
                    </button>
                  </div>
                </div>
              } @else {
                <div class="vehicles-grid">
                  @for (veh of matchingVehicles(); track veh.publicId) {
                    <div class="vehicle-card">
                      <div class="vehicle-img-wrap">
                        <img
                          [src]="veh.primaryImageUrl || '/assets/images/vehicle-placeholder.png'"
                          [alt]="veh.title"
                          class="vehicle-img"
                        />
                        <span class="partner-badge" *ngIf="veh.verifiedPartner">
                          ✓ Verified Shop
                        </span>
                      </div>

                      <div class="vehicle-info">
                        <div class="title-row">
                          <h3>{{ veh.title }}</h3>
                          <span class="seat-badge">{{ veh.seatingCapacity }} Seats</span>
                        </div>

                        <p class="shop-name">
                          🏪 <strong>{{ veh.partnerTradeName }}</strong>
                        </p>

                        <div class="specs-chips">
                          <span class="chip">{{ veh.transmissionType }}</span>
                          <span class="chip">{{ veh.fuelType }}</span>
                          <span class="chip" *ngIf="veh.pickupLocation">{{ veh.pickupLocation.name }}</span>
                        </div>

                        <div class="price-action-row">
                          <div class="price-box">
                            <span class="rate">₹{{ veh.dailyRate }}</span>
                            <span class="per-day">/ day</span>
                          </div>

                          <button
                            type="button"
                            (click)="onBookVehicle(veh)"
                            class="ir-btn ir-btn-primary btn-book"
                          >
                            Hold & Book &rarr;
                          </button>
                        </div>
                      </div>
                    </div>
                  }
                </div>
              }

              <!-- Verified Island Rental Shops Directory -->
              <section class="shops-section mt-xl">
                <div class="shops-section-header">
                  <div>
                    <h2>Verified Rental Shops on {{ getSelectedIslandName() }}</h2>
                    <p class="muted">
                      Approved local partners. Shops remain accessible even when their fleet is fully booked for specific dates.
                    </p>
                  </div>
                  <a [routerLink]="['/shops']" [queryParams]="{ islandId: selectedIslandId() }" class="link-all-shops">
                    View Complete Shop Directory &rarr;
                  </a>
                </div>

                @if (islandShops().length === 0) {
                  <p class="muted">No independent shops currently registered on this island.</p>
                } @else {
                  <div class="shops-grid">
                    @for (shop of islandShops(); track shop.publicId) {
                      <div class="shop-item-card">
                        <div class="shop-top">
                          <div class="shop-logo-ph">🏢</div>
                          <div class="shop-meta">
                            <h4>{{ shop.tradeName }}</h4>
                            <span class="shop-hub">{{ shop.address }}</span>
                          </div>
                        </div>
                        <p class="shop-desc">{{ shop.description || 'Verified Andaman vehicle rental operator.' }}</p>
                        <div class="shop-footer">
                          <span class="fleet-count">🚗 Verified Fleet Operator</span>
                          <a [routerLink]="['/shops', shop.publicId]" class="btn-view-shop">
                            View Shop &rarr;
                          </a>
                        </div>
                      </div>
                    }
                  </div>
                }
              </section>
            }
          </section>
        }
      </main>
    </div>
  `,
  styles: [`
    .rental-search-page {
      background: #f8fafc;
      min-height: calc(100vh - 120px);
      padding-bottom: 4rem;
    }
    .rs-container {
      max-width: 1100px;
      margin: 0 auto;
      padding: 0 1.5rem;
    }
    .rs-header {
      background: #0f172a;
      color: #ffffff;
      padding: 3rem 0 2rem 0;
      text-align: center;
    }
    .rs-badge {
      display: inline-block;
      background: #0284c7;
      color: #ffffff;
      font-size: 0.8rem;
      font-weight: 700;
      padding: 0.25rem 0.75rem;
      border-radius: 9999px;
      text-transform: uppercase;
      letter-spacing: 0.05em;
      margin-bottom: 0.75rem;
    }
    .rs-header h1 {
      font-size: 2.25rem;
      font-weight: 800;
      margin: 0 0 0.5rem 0;
    }
    .rs-sub {
      color: #94a3b8;
      font-size: 1.05rem;
      max-width: 600px;
      margin: 0 auto 2rem auto;
    }
    /* Stepper */
    .stepper-wrap {
      display: flex;
      align-items: center;
      justify-content: center;
      max-width: 750px;
      margin: 0 auto;
      padding-top: 1rem;
    }
    .step-item {
      display: flex;
      flex-direction: column;
      align-items: center;
      cursor: pointer;
      z-index: 2;
    }
    .step-num {
      width: 36px;
      height: 36px;
      border-radius: 50%;
      background: #334155;
      color: #94a3b8;
      display: flex;
      align-items: center;
      justify-content: center;
      font-weight: 700;
      font-size: 0.9rem;
      transition: all 0.2s;
    }
    .step-label {
      font-size: 0.75rem;
      color: #94a3b8;
      margin-top: 0.4rem;
      font-weight: 600;
    }
    .step-item.active .step-num {
      background: #0284c7;
      color: #ffffff;
      box-shadow: 0 0 0 4px rgba(2, 132, 199, 0.25);
    }
    .step-item.active .step-label {
      color: #ffffff;
    }
    .step-item.completed .step-num {
      background: #10b981;
      color: #ffffff;
    }
    .step-line {
      flex: 1;
      height: 3px;
      background: #334155;
      margin: -1.2rem 0.5rem 0 0.5rem;
      transition: background 0.3s;
    }
    .step-line.filled { background: #10b981; }
    .main-content { margin-top: 2rem; }
    .step-card {
      background: #ffffff;
      border-radius: 12px;
      padding: 2.25rem;
      border: 1px solid #e2e8f0;
      box-shadow: 0 4px 6px -1px rgba(0,0,0,0.05);
    }
    .step-card-header { margin-bottom: 2rem; }
    .step-card-header h2 {
      font-size: 1.4rem;
      font-weight: 700;
      color: #0f172a;
      margin: 0 0 0.35rem 0;
    }
    .island-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
      gap: 1.25rem;
      margin-bottom: 2rem;
    }
    .island-choice-card {
      display: flex;
      align-items: center;
      padding: 1.25rem;
      border: 2px solid #e2e8f0;
      border-radius: 10px;
      cursor: pointer;
      transition: all 0.2s;
      background: #ffffff;
    }
    .island-choice-card:hover {
      border-color: #94a3b8;
    }
    .island-choice-card.selected {
      border-color: #0284c7;
      background: #f0f9ff;
    }
    .island-icon {
      font-size: 2rem;
      margin-right: 1rem;
    }
    .island-details {
      flex: 1;
    }
    .island-details h3 {
      font-size: 1.05rem;
      margin: 0 0 0.25rem 0;
      color: #0f172a;
      font-weight: 700;
    }
    .island-desc {
      font-size: 0.8rem;
      color: #64748b;
      margin: 0 0 0.35rem 0;
    }
    .hub-tag {
      font-size: 0.7rem;
      background: #e2e8f0;
      padding: 0.15rem 0.5rem;
      border-radius: 4px;
      color: #475569;
      font-weight: 600;
    }
    .radio-indicator {
      width: 20px;
      height: 20px;
      border-radius: 50%;
      border: 2px solid #cbd5e1;
      display: flex;
      align-items: center;
      justify-content: center;
    }
    .island-choice-card.selected .radio-indicator {
      border-color: #0284c7;
    }
    .radio-indicator .dot {
      width: 10px;
      height: 10px;
      border-radius: 50%;
      background: #0284c7;
    }
    /* Dates Grid */
    .dates-form-grid {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 1.5rem;
      margin-bottom: 1.5rem;
    }
    .date-input-group label {
      display: block;
      font-size: 0.875rem;
      font-weight: 700;
      color: #334155;
      margin-bottom: 0.4rem;
    }
    .date-input-group .hint {
      display: block;
      font-size: 0.75rem;
      color: #64748b;
      margin-top: 0.35rem;
    }
    .duration-callout {
      background: #f0fdf4;
      border: 1px solid #bbf7d0;
      border-radius: 10px;
      padding: 1.25rem 1.5rem;
      margin-bottom: 2rem;
      display: flex;
      justify-content: space-between;
      align-items: center;
      flex-wrap: wrap;
      gap: 1rem;
    }
    .duration-badge {
      display: flex;
      align-items: center;
      gap: 0.75rem;
    }
    .duration-icon { font-size: 1.75rem; }
    .duration-title { display: block; font-size: 0.8rem; color: #166534; }
    .duration-val { font-size: 1.2rem; color: #14532d; }
    .duration-meta {
      display: flex;
      gap: 1.25rem;
      font-size: 0.85rem;
      color: #166534;
    }
    /* Seater Grid */
    .seater-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
      gap: 1.25rem;
      margin-bottom: 2rem;
    }
    .seater-card {
      border: 2px solid #e2e8f0;
      border-radius: 10px;
      padding: 1.25rem;
      cursor: pointer;
      transition: all 0.2s;
      background: #ffffff;
      display: flex;
      flex-direction: column;
      position: relative;
    }
    .seater-card:hover { border-color: #94a3b8; }
    .seater-card.selected { border-color: #0284c7; background: #f0f9ff; }
    .seater-icon { font-size: 2.25rem; margin-bottom: 0.75rem; }
    .seater-info { flex: 1; }
    .seater-info h3 { font-size: 1.05rem; font-weight: 700; margin: 0 0 0.25rem 0; color: #0f172a; }
    .seats-pill {
      display: inline-block;
      background: #e0f2fe;
      color: #0369a1;
      font-size: 0.75rem;
      font-weight: 700;
      padding: 0.15rem 0.5rem;
      border-radius: 4px;
      margin-bottom: 0.5rem;
    }
    .seater-info p { font-size: 0.8rem; color: #64748b; margin: 0; line-height: 1.4; }
    .seater-card .radio-indicator { position: absolute; top: 1rem; right: 1rem; }
    .step-actions { display: flex; justify-content: flex-end; padding-top: 1.25rem; border-top: 1px solid #e2e8f0; }
    .step-actions.split { justify-content: space-between; }
    .search-summary-bar { display: flex; justify-content: space-between; align-items: center; background: #fff; border: 1px solid #e2e8f0; border-radius: 8px; padding: 1rem 1.5rem; margin-bottom: 1.5rem; }
    .summary-tokens { display: flex; gap: 1.5rem; font-size: 0.875rem; color: #334155; }
    .results-header { margin-bottom: 1.5rem; }
    .results-header h2 { font-size: 1.5rem; font-weight: 800; color: #0f172a; margin: 0 0 0.25rem 0; }
    .vehicles-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(320px, 1fr)); gap: 1.5rem; }
    .vehicle-card { background: #fff; border: 1px solid #e2e8f0; border-radius: 12px; overflow: hidden; box-shadow: 0 4px 6px -1px rgba(0,0,0,0.05); transition: transform 0.2s, box-shadow 0.2s; }
    .vehicle-card:hover { transform: translateY(-3px); box-shadow: 0 10px 15px -3px rgba(0,0,0,0.1); }
    .vehicle-img-wrap { position: relative; height: 190px; background: #f1f5f9; display: flex; align-items: center; justify-content: center; }
    .vehicle-img { width: 100%; height: 100%; object-fit: cover; }
    .partner-badge { position: absolute; bottom: 10px; left: 10px; background: #10b981; color: #fff; font-size: 0.7rem; font-weight: 700; padding: 0.2rem 0.5rem; border-radius: 4px; }
    .vehicle-info { padding: 1.25rem; }
    .title-row { display: flex; justify-content: space-between; align-items: baseline; margin-bottom: 0.35rem; }
    .title-row h3 { font-size: 1.1rem; font-weight: 700; margin: 0; color: #0f172a; }
    .seat-badge { font-size: 0.75rem; background: #f1f5f9; color: #475569; padding: 0.15rem 0.4rem; border-radius: 4px; font-weight: 600; }
    .shop-name { font-size: 0.85rem; color: #334155; margin: 0 0 0.75rem 0; }
    .specs-chips { display: flex; gap: 0.5rem; flex-wrap: wrap; margin-bottom: 1rem; }
    .chip { font-size: 0.75rem; background: #f8fafc; border: 1px solid #e2e8f0; color: #64748b; padding: 0.2rem 0.5rem; border-radius: 4px; }
    .price-action-row { display: flex; justify-content: space-between; align-items: center; padding-top: 0.75rem; border-top: 1px solid #f1f5f9; }
    .price-box .rate { font-size: 1.35rem; font-weight: 800; color: #0f172a; }
    .price-box .per-day { font-size: 0.8rem; color: #64748b; margin-left: 0.2rem; }
    .btn-book { padding: 0.5rem 1.1rem; font-size: 0.875rem; font-weight: 600; }
    .empty-results-box { background: #fff; border: 1px solid #e2e8f0; border-radius: 12px; padding: 3rem; text-align: center; }
    .empty-icon { font-size: 3rem; margin-bottom: 1rem; }
    .empty-actions { display: flex; gap: 1rem; justify-content: center; margin-top: 1.5rem; }
    .shops-section { margin-top: 3rem; }
    .shops-section-header { display: flex; justify-content: space-between; align-items: baseline; margin-bottom: 1.25rem; }
    .shops-section-header h2 { font-size: 1.3rem; font-weight: 700; color: #0f172a; margin: 0 0 0.25rem 0; }
    .link-all-shops { color: #0284c7; font-weight: 600; font-size: 0.875rem; text-decoration: none; }
    .shops-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 1rem; }
    .shop-item-card { background: #fff; border: 1px solid #e2e8f0; border-radius: 8px; padding: 1.25rem; display: flex; flex-direction: column; }
    .shop-top { display: flex; align-items: center; gap: 0.75rem; margin-bottom: 0.5rem; }
    .shop-logo-ph { font-size: 1.5rem; }
    .shop-meta h4 { margin: 0; font-size: 0.95rem; font-weight: 700; color: #0f172a; }
    .shop-hub { font-size: 0.75rem; color: #64748b; }
    .shop-desc { font-size: 0.8rem; color: #475569; flex: 1; margin: 0 0 1rem 0; line-height: 1.4; }
    .shop-footer { display: flex; justify-content: space-between; align-items: center; border-top: 1px solid #f1f5f9; padding-top: 0.75rem; }
    .fleet-count { font-size: 0.75rem; color: #166534; font-weight: 600; }
    .btn-view-shop { font-size: 0.8rem; color: #0284c7; font-weight: 600; text-decoration: none; }
    .loading-state { text-align: center; padding: 3rem 1rem; color: #64748b; }
    .spinner { border: 3px solid #e2e8f0; border-top: 3px solid #0284c7; border-radius: 50%; width: 28px; height: 28px; animation: spin 1s linear infinite; margin: 0 auto 1rem auto; }
    @keyframes spin { 0% { transform: rotate(0deg); } 100% { transform: rotate(360deg); } }
    .mb-lg { margin-bottom: 1.5rem; }
    .mt-xl { margin-top: 2.5rem; }
  `]
})
export class RentalSearchComponent implements OnInit {
  private readonly catalogService = inject(CatalogService);
  private readonly shopService = inject(ShopService);
  private readonly authService = inject(AuthService);
  private readonly bookingService = inject(BookingService);
  private readonly bookingStateService = inject(BookingStateService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  currentStep = signal<number>(1);
  validationError = signal<string | null>(null);

  // Data
  islands = signal<IslandDto[]>([]);
  categories = signal<VehicleCategoryDto[]>([]);
  islandShops = signal<PublicShopSummaryDto[]>([]);
  matchingVehicles = signal<PublicVehicleSummaryDto[]>([]);

  loadingIslands = signal<boolean>(false);
  searchingVehicles = signal<boolean>(false);

  // Selections
  selectedIslandId = signal<number | null>(null);
  selectedSeater = signal<RentalSeaterCategory>('ALL');

  pickupDateLocal: string = '';
  returnDateLocal: string = '';

  ngOnInit(): void {
    this.initDefaultDates();
    this.loadMetadata();
    this.restorePendingBooking();

    // Check query params
    this.route.queryParams.subscribe((params) => {
      if (params['islandId']) {
        const id = Number(params['islandId']);
        if (!isNaN(id)) {
          this.selectedIslandId.set(id);
        }
      }
    });
  }

  private restorePendingBooking(): void {
    const pending = this.bookingStateService.getPendingBooking();
    if (pending && pending.serviceType === 'RENTAL') {
      if (pending.islandId) this.selectedIslandId.set(pending.islandId);
      if (pending.pickupTime) this.pickupDateLocal = this.toLocalInputString(new Date(pending.pickupTime));
      if (pending.returnTime) this.returnDateLocal = this.toLocalInputString(new Date(pending.returnTime));

      if (this.authService.isAuthenticated() && pending.vehiclePublicId) {
        const idempKey = `hld_${pending.vehiclePublicId}_${Date.now()}`;
        this.bookingService
          .acquireHold(
            {
              vehiclePublicId: pending.vehiclePublicId,
              startTime: pending.pickupTime!,
              endTime: pending.returnTime!,
              purpose: 'CHECKOUT',
              idempotencyKey: idempKey,
            },
            idempKey
          )
          .subscribe({
            next: (hold) => {
              this.bookingStateService.clearPendingBooking();
              this.router.navigate(['/tourist/checkout', hold.publicId]);
            },
            error: () => {
              this.bookingStateService.clearPendingBooking();
              this.executeRentalSearch();
            },
          });
      }
    }
  }

  private initDefaultDates(): void {
    const tomorrow = new Date();
    tomorrow.setDate(tomorrow.getDate() + 1);
    tomorrow.setHours(9, 0, 0, 0);

    const returnDate = new Date(tomorrow);
    returnDate.setDate(returnDate.getDate() + 3);

    this.pickupDateLocal = this.toLocalInputString(tomorrow);
    this.returnDateLocal = this.toLocalInputString(returnDate);
  }

  private toLocalInputString(d: Date): string {
    const pad = (n: number) => (n < 10 ? '0' + n : n);
    return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
  }

  loadMetadata(): void {
    this.loadingIslands.set(true);
    this.catalogService.getIslands().subscribe({
      next: (res) => {
        this.islands.set(res.filter(i => i.active));
        this.loadingIslands.set(false);
        if (!this.selectedIslandId() && this.islands().length > 0) {
          this.selectedIslandId.set(this.islands()[0].id);
        }
      },
      error: () => this.loadingIslands.set(false)
    });

    this.catalogService.getCategories().subscribe({
      next: (res) => this.categories.set(res.filter(c => c.active))
    });
  }

  selectIsland(id: number): void {
    this.selectedIslandId.set(id);
    this.validationError.set(null);
  }

  goToStep(step: number): void {
    if (step === 2 && !this.selectedIslandId()) {
      this.validationError.set('Please select an island first.');
      return;
    }
    if (step >= 3 && (!this.durationInfo() || this.durationInfo()!.hours < 2)) {
      this.validationError.set('Please select valid pickup and return dates.');
      return;
    }
    this.validationError.set(null);
    this.currentStep.set(step);
  }

  nextFromIsland(): void {
    if (!this.selectedIslandId()) {
      this.validationError.set('Please select an island destination.');
      return;
    }
    this.currentStep.set(2);
  }

  onDateChange(): void {
    this.validationError.set(null);
  }

  durationInfo = computed(() => {
    if (!this.pickupDateLocal || !this.returnDateLocal) return null;
    const start = new Date(this.pickupDateLocal).getTime();
    const end = new Date(this.returnDateLocal).getTime();
    if (isNaN(start) || isNaN(end) || end <= start) return null;

    const diffMs = end - start;
    const totalHours = Math.round(diffMs / (1000 * 60 * 60));
    const days = Math.floor(totalHours / 24);
    const remHours = totalHours % 24;
    const billableDays = Math.ceil(totalHours / 24);

    let label = '';
    if (days > 0 && remHours > 0) {
      label = `${days} Day${days > 1 ? 's' : ''}, ${remHours} Hour${remHours > 1 ? 's' : ''}`;
    } else if (days > 0) {
      label = `${days} Day${days > 1 ? 's' : ''} (${totalHours} hrs)`;
    } else {
      label = `${totalHours} Hours`;
    }

    return {
      hours: totalHours,
      days,
      remHours,
      billableDays,
      label
    };
  });

  nextFromDates(): void {
    const dur = this.durationInfo();
    if (!dur) {
      this.validationError.set('Please specify valid pickup and return dates.');
      return;
    }
    if (dur.hours < 2) {
      this.validationError.set('Minimum vehicle rental period is 2 hours.');
      return;
    }
    const start = new Date(this.pickupDateLocal).getTime();
    if (start < Date.now() - 60000) {
      this.validationError.set('Pickup date and time must be in the future.');
      return;
    }
    this.currentStep.set(3);
  }

  selectSeater(cat: RentalSeaterCategory): void {
    this.selectedSeater.set(cat);
  }

  executeRentalSearch(): void {
    this.currentStep.set(4);
    this.searchingVehicles.set(true);
    this.validationError.set(null);

    const islandId = this.selectedIslandId() || undefined;
    const startIso = this.getPickupIso();
    const endIso = this.getReturnIso();

    let vehicleTypeParam: any = undefined;
    let minSeatsParam: number | undefined = undefined;

    const seater = this.selectedSeater();
    if (seater === 'TWO_WHEELER') {
      vehicleTypeParam = 'TWO_WHEELER';
    } else if (seater === 'FOUR_SEATER') {
      vehicleTypeParam = 'FOUR_WHEELER';
      minSeatsParam = 4;
    } else if (seater === 'SEVEN_SEATER') {
      vehicleTypeParam = 'FOUR_WHEELER';
      minSeatsParam = 6;
    } else if (seater === 'GROUP_VEHICLE') {
      minSeatsParam = 8;
    }

    // Load available vehicles from backend catalog
    this.catalogService.searchVehicles({
      islandId,
      vehicleType: vehicleTypeParam,
      minSeats: minSeatsParam,
      startTime: startIso,
      endTime: endIso,
      size: 50
    }).subscribe({
      next: (page: PageResponse<PublicVehicleSummaryDto>) => {
        let items = page.content || [];
        // Additional in-memory filtering for seating buckets if needed
        if (seater === 'FOUR_SEATER') {
          items = items.filter(v => v.seatingCapacity >= 4 && v.seatingCapacity <= 5);
        } else if (seater === 'SEVEN_SEATER') {
          items = items.filter(v => v.seatingCapacity >= 6 && v.seatingCapacity <= 8);
        } else if (seater === 'GROUP_VEHICLE') {
          items = items.filter(v => v.seatingCapacity >= 9);
        }

        this.matchingVehicles.set(items);
        this.searchingVehicles.set(false);
      },
      error: (err) => {
        this.validationError.set(err.error?.message || 'Failed to search available vehicles.');
        this.searchingVehicles.set(false);
      }
    });

    // Also load verified shops on this island (they remain visible even if all their vehicles are booked)
    if (islandId) {
      this.shopService.listShops(islandId, undefined, 0, 10).subscribe({
        next: (page) => this.islandShops.set(page.content || []),
        error: () => this.islandShops.set([])
      });
    }
  }

  getPickupIso(): string {
    return new Date(this.pickupDateLocal).toISOString();
  }

  getReturnIso(): string {
    return new Date(this.returnDateLocal).toISOString();
  }

  getSelectedIslandName(): string {
    const id = this.selectedIslandId();
    const isl = this.islands().find(i => i.id === id);
    return isl ? (isl.displayAlias || isl.name) : 'Selected Island';
  }

  getCategoryLabel(): string {
    switch (this.selectedSeater()) {
      case 'TWO_WHEELER': return 'Scooters & Bikes (2 Seater)';
      case 'FOUR_SEATER': return '4 Seater Cars';
      case 'SEVEN_SEATER': return '7 Seater SUVs & MUVs';
      case 'GROUP_VEHICLE': return 'Group Vehicles (9+ Seater)';
      default: return 'All Categories';
    }
  }

  onBookVehicle(veh: PublicVehicleSummaryDto): void {
    const pickup = this.getPickupIso();
    const returnTime = this.getReturnIso();

    if (!this.authService.isAuthenticated()) {
      this.bookingStateService.savePendingBooking({
        serviceType: 'RENTAL',
        vehiclePublicId: veh.publicId,
        vehicleTitle: veh.title,
        partnerTradeName: veh.partnerTradeName,
        dailyRate: veh.dailyRate,
        islandId: this.selectedIslandId() || undefined,
        pickupTime: pickup,
        returnTime: returnTime,
        returnUrl: '/rentals/search',
      });
      this.router.navigate(['/auth/login'], { queryParams: { returnUrl: '/rentals/search' } });
      return;
    }

    const idempKey = `hld_${veh.publicId}_${Date.now()}`;
    this.bookingService
      .acquireHold(
        {
          vehiclePublicId: veh.publicId,
          startTime: pickup,
          endTime: returnTime,
          purpose: 'CHECKOUT',
          idempotencyKey: idempKey,
        },
        idempKey
      )
      .subscribe({
        next: (hold) => {
          this.bookingStateService.clearPendingBooking();
          this.router.navigate(['/tourist/checkout', hold.publicId]);
        },
        error: (err) => {
          this.validationError.set(err?.error?.detail || err?.error?.message || 'Could not acquire inventory hold.');
        },
      });
  }
}
