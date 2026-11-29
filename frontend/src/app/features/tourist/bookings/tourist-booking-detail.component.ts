import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { BookingService } from '../../../core/services/booking.service';
import { AuthService } from '../../../core/services/auth.service';
import { RazorpayLoaderService } from '../../../core/services/razorpay-loader.service';
import {
  BookingDetailDto,
  BookingExtensionDto,
  CancellationPreviewResponse,
  ExtensionPreviewDto,
  GatewayCheckoutOrderResponse,
  MockPaymentSimulateResponse,
  PaymentVerificationResponse,
} from '../../../core/models/booking.models';
import {
  RazorpayConstructor,
  RazorpayErrorResponse,
  RazorpayOptions,
  RazorpayPaymentSuccessResponse,
} from '../../../core/models/razorpay.models';

@Component({
  selector: 'app-tourist-booking-detail',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="detail-page">
      <div class="detail-nav">
        <a routerLink="/tourist/bookings" class="back-link">← Back to My Reservations</a>
      </div>

      @if (loading()) {
        <div class="card pad">Loading reservation details...</div>
      } @else if (error()) {
        <div class="alert alert-error">{{ error() }}</div>
      } @else if (booking(); as b) {
        <div class="header-card card pad">
          <div class="header-left">
            <span class="ref-pill">{{ b.summary.bookingReference }}</span>
            <h1>{{ b.summary.vehicleTitle }}</h1>
            <p class="muted">{{ b.summary.partnerTradeName }} · Andaman Islands</p>
          </div>
          <div class="header-right">
            <span class="badge" [ngClass]="badgeClass(b.summary.status)">{{ b.summary.status }}</span>
            <span class="badge badge-outline">{{ b.summary.paymentSummaryStatus }}</span>
          </div>
        </div>

        <!-- Action Banners -->
        @if (b.summary.status === 'PENDING_PAYMENT' || b.summary.status === 'APPROVED' || b.summary.status === 'PAYMENT_FAILED') {
          <div class="action-banner warning" [class.danger]="b.summary.status === 'PAYMENT_FAILED'">
            <div class="banner-content">
              <strong>
                {{ b.summary.status === 'PAYMENT_FAILED' ? 'Payment Failed · Action Required' : 'Payment Required to Confirm Vehicle' }}
              </strong>
              <p class="small">
                @if (b.summary.status === 'PAYMENT_FAILED') {
                  Your previous payment attempt was not completed. Please retry payment before
                  <strong>{{ b.summary.paymentDeadlineAt | date: 'medium' }}</strong> to secure your vehicle.
                } @else {
                  Please complete payment before <strong>{{ b.summary.paymentDeadlineAt | date: 'medium' }}</strong>. Unpaid reservations are released automatically.
                }
              </p>
              @if (paymentStatus() && submitting()) {
                <div class="alert alert-info mt-xs">{{ paymentStatus() }}</div>
              }
              @if (paymentError()) {
                <div class="alert alert-error mt-xs">{{ paymentError() }}</div>
              }
            </div>
            <button
              type="button"
              class="btn btn-primary"
              (click)="openPaymentModal(b)"
              [disabled]="submitting() || actionLoading() || isPaymentDeadlineExpired(b) || razorpayModalActive()"
            >
              @if (submitting()) {
                <span>{{ paymentStatus() || 'Processing Payment...' }}</span>
              } @else if (b.summary.status === 'PAYMENT_FAILED') {
                <span>Retry Payment Online</span>
              } @else {
                <span>Pay Online Now</span>
              }
            </button>
          </div>
        }

        <div class="content-grid">
          <div class="main-col">
            <!-- Rental Itinerary -->
            <div class="card pad">
              <h3>Rental Itinerary</h3>
              <div class="itinerary-grid">
                <div>
                  <span class="muted small">Pickup Hub & Time</span>
                  <strong>{{ b.summary.startTime | date: 'medium' }}</strong>
                  <span>{{ b.summary.pickupLocationName || 'Main Hub' }}</span>
                </div>
                <div class="divider">→</div>
                <div>
                  <span class="muted small">Return Hub & Time</span>
                  <strong>{{ b.summary.endTime | date: 'medium' }}</strong>
                  <span>{{ b.summary.returnLocationName || 'Main Hub' }}</span>
                </div>
              </div>

              <!-- Driver details -->
              <h4 class="mt-md">Driver Verification</h4>
              <div class="driver-info">
                <div><span class="muted small">License Number:</span> <strong>{{ b.customerDlNumber }}</strong></div>
                <div><span class="muted small">Emergency Contact:</span> <strong>{{ b.customerEmergencyContact }}</strong></div>
              </div>

              <!-- Reschedule & Cancellation & Extension buttons -->
              <div class="manage-actions mt-md">
                @if (b.summary.status === 'CONFIRMED' || b.summary.status === 'APPROVED' || b.summary.status === 'PENDING_PAYMENT') {
                  <button type="button" class="btn btn-outline" (click)="openRescheduleModal(b)">
                    Reschedule / Change Dates
                  </button>
                  <button type="button" class="btn btn-danger-outline" (click)="openCancelModal(b)">
                    Cancel Reservation
                  </button>
                }
                @if (b.summary.status === 'CONFIRMED' || b.summary.status === 'ACTIVE') {
                  <button type="button" class="btn btn-outline" (click)="openExtensionModal(b)">
                    ⏱ Request Rental Extension
                  </button>
                }
              </div>
            </div>

            <!-- Handover & Inspection records -->
            @if (b.inspections.length > 0) {
              <div class="card pad mt-md">
                <h3>Vehicle Handover Records</h3>
                @for (insp of b.inspections; track insp.publicId) {
                  <div class="inspection-record">
                    <div class="record-head">
                      <strong>{{ insp.handoverType === 'PICKUP' ? 'Vehicle Pickup Handover' : 'Vehicle Return Inspection' }}</strong>
                      <span class="small muted">{{ insp.completedAt | date: 'medium' }}</span>
                    </div>
                    <div class="record-stats">
                      <div><span class="muted small">Odometer:</span> <strong>{{ insp.odometerReading }} km</strong></div>
                      <div><span class="muted small">Fuel Level:</span> <strong>{{ insp.fuelPercentage }}%</strong></div>
                    </div>
                    @if (insp.notes) {
                      <p class="small mt-xs muted">Notes: {{ insp.notes }}</p>
                    }
                  </div>
                }
              </div>
            }

            <!-- Modifications History -->
            @if (b.modifications.length > 0) {
              <div class="card pad mt-md">
                <h3>Reschedule History</h3>
                @for (m of b.modifications; track m.publicId) {
                  <div class="mod-record">
                    <span class="small muted">{{ m.createdAt | date: 'medium' }}</span>
                    <div>
                      Previous: {{ m.previousStartTime | date: 'shortDate' }} → {{ m.previousEndTime | date: 'shortDate' }} |
                      New: {{ m.newStartTime | date: 'shortDate' }} → {{ m.newEndTime | date: 'shortDate' }}
                    </div>
                    <div class="small">Price Delta: ₹{{ m.priceDelta | number: '1.2-2' }} ({{ m.adjustmentType }})</div>
                  </div>
                }
              </div>
            }

            <!-- Duration Extension Requests -->
            @if (extensions().length > 0) {
              <div class="card pad mt-md">
                <h3>Rental Extension Requests</h3>
                @for (ext of extensions(); track ext.publicId) {
                  <div class="ext-record">
                    <div class="record-head">
                      <div>
                        <strong>Requested End: {{ ext.requestedEndTime | date: 'medium' }}</strong>
                        <span class="badge ml-xs" [ngClass]="extBadgeClass(ext.status)">{{ ext.status }}</span>
                      </div>
                      <span class="small muted">{{ ext.createdAt | date: 'short' }}</span>
                    </div>
                    <div class="small mt-xs">
                      Additional Hours: {{ ext.additionalHours }}h | Additional Price: ₹{{ ext.additionalPrice | number: '1.2-2' }}
                    </div>
                    @if (ext.notes) {
                      <p class="small muted mt-xs">Notes: {{ ext.notes }}</p>
                    }
                    @if (ext.rejectionReason) {
                      <p class="small mt-xs text-warning">Partner Note: {{ ext.rejectionReason }}</p>
                    }
                  </div>
                }
              </div>
            }
          </div>

          <!-- Right Column: Financial Breakdown -->
          <div class="side-col">
            <div class="card pad summary-card">
              <h3>Financial Ledger</h3>
              <dl class="pricing-list">
                <div><dt>Base Rental</dt><dd>₹{{ b.baseRentalAmount | number: '1.2-2' }}</dd></div>
                @if (b.seasonalAdjustmentAmount !== 0) {
                  <div><dt>Seasonal Adjustment</dt><dd>₹{{ b.seasonalAdjustmentAmount | number: '1.2-2' }}</dd></div>
                }
                @if (b.cleaningFee > 0) {
                  <div><dt>Cleaning Fee</dt><dd>₹{{ b.cleaningFee | number: '1.2-2' }}</dd></div>
                }
                @if (b.deliveryFee > 0) {
                  <div><dt>Delivery Fee</dt><dd>₹{{ b.deliveryFee | number: '1.2-2' }}</dd></div>
                }
                <div><dt>GST Taxes</dt><dd>₹{{ b.taxAmount | number: '1.2-2' }}</dd></div>
                <div class="total-row"><dt><strong>Total Payable</strong></dt><dd><strong>₹{{ b.summary.totalPayableAmount | number: '1.2-2' }}</strong></dd></div>
                <div><dt>Online Paid</dt><dd class="text-success">₹{{ b.summary.advancePaidAmount | number: '1.2-2' }}</dd></div>
                <div><dt>Pickup Balance Due</dt><dd [class.text-warning]="b.summary.pickupBalanceDue > 0">₹{{ b.summary.pickupBalanceDue | number: '1.2-2' }}</dd></div>
              </dl>

              <!-- Security Deposit Card -->
              @if (b.securityDeposit; as dep) {
                <div class="deposit-box mt-md">
                  <div class="dep-head">
                    <span>🛡 Security Deposit</span>
                    <strong>₹{{ dep.expectedAmount | number: '1.0-0' }}</strong>
                  </div>
                  <div class="dep-status">
                    <span class="badge" [ngClass]="dep.status === 'COLLECTED' ? 'badge-success' : 'badge-neutral'">{{ dep.status }}</span>
                    <span class="small muted">{{ dep.collectionMethod === 'AT_PICKUP' ? 'Payable at pickup' : 'Online' }}</span>
                  </div>
                  @if (dep.refundedAmount > 0) {
                    <p class="small text-success mt-xs">Refunded: ₹{{ dep.refundedAmount | number: '1.2-2' }}</p>
                  }
                </div>
              }
            </div>
          </div>
        </div>

        <!-- Reschedule Modal -->
        @if (showRescheduleModal()) {
          <div class="modal-backdrop">
            <div class="modal-card">
              <h3>Reschedule Reservation</h3>
              <p class="small muted">Change your reservation dates. Self-exclusion guarantees non-overlapping conflicts are ignored.</p>

              <div class="field mt-sm">
                <label>New Pickup Timestamp</label>
                <input type="datetime-local" [(ngModel)]="newStartTime" />
              </div>
              <div class="field mt-sm">
                <label>New Return Timestamp</label>
                <input type="datetime-local" [(ngModel)]="newEndTime" />
              </div>
              <div class="field mt-sm">
                <label>Reason for modification</label>
                <input type="text" [(ngModel)]="modifyReason" placeholder="e.g. Flight timing changed" />
              </div>

              @if (modalError()) {
                <div class="alert alert-error mt-sm">{{ modalError() }}</div>
              }

              <div class="modal-actions mt-md">
                <button type="button" class="btn btn-primary" (click)="submitReschedule(b)" [disabled]="actionLoading()">
                  {{ actionLoading() ? 'Updating...' : 'Confirm Reschedule' }}
                </button>
                <button type="button" class="btn btn-outline" (click)="showRescheduleModal.set(false)">Cancel</button>
              </div>
            </div>
          </div>
        }

        <!-- Cancellation Preview Modal -->
        @if (showCancelModal()) {
          <div class="modal-backdrop">
            <div class="modal-card">
              <h3>Cancel Reservation</h3>
              @if (cancellationPreview(); as prev) {
                <div class="cancel-preview-box">
                  <p class="small muted">{{ prev.policyAppliedDescription }}</p>
                  <dl class="pricing-list mt-sm">
                    <div><dt>Rental Paid</dt><dd>₹{{ prev.rentalOnlinePaid | number: '1.2-2' }}</dd></div>
                    <div><dt>Cancellation Penalty</dt><dd class="text-danger">-₹{{ prev.rentalPenaltyAmount | number: '1.2-2' }}</dd></div>
                    <div><dt>Refund to Original Account</dt><dd class="text-success"><strong>₹{{ prev.totalRefundAmount | number: '1.2-2' }}</strong></dd></div>
                  </dl>
                  <p class="small mt-sm" [class.text-success]="prev.depositProtected">
                    {{ prev.depositProtected ? '✓ Security Deposit is 100% protected and waived.' : '' }}
                  </p>
                </div>
              }

              <div class="field mt-sm">
                <label>Cancellation Reason</label>
                <input type="text" [(ngModel)]="cancelReason" placeholder="Reason for cancellation" />
              </div>

              @if (modalError()) {
                <div class="alert alert-error mt-sm">{{ modalError() }}</div>
              }

              <div class="modal-actions mt-md">
                <button type="button" class="btn btn-danger" (click)="submitCancel(b)" [disabled]="actionLoading()">
                  {{ actionLoading() ? 'Cancelling...' : 'Confirm Cancellation' }}
                </button>
                <button type="button" class="btn btn-outline" (click)="showCancelModal.set(false)">Back</button>
              </div>
            </div>
          </div>
        }

        <!-- Extension Request Modal -->
        @if (showExtensionModal()) {
          <div class="modal-backdrop">
            <div class="modal-card">
              <h3>Request Rental Extension</h3>
              <p class="small muted">Extend your reservation without rebooking. The partner will review vehicle availability.</p>

              <div class="field mt-sm">
                <label>Current Return Time</label>
                <input type="text" [value]="b.summary.endTime | date: 'medium'" disabled />
              </div>

              <div class="field mt-sm">
                <label>Requested New Return Time</label>
                <input
                  type="datetime-local"
                  [(ngModel)]="newExtensionEndTime"
                  (change)="onExtensionTimeChange(b)"
                  [min]="minExtensionDate(b)"
                />
              </div>

              @if (extChecking()) {
                <div class="alert alert-info mt-sm">Checking vehicle availability and calculating quote...</div>
              } @else if (extPreview(); as prev) {
                <div class="ext-preview-box mt-sm">
                  <div class="pricing-list">
                    <div><dt>Additional Duration</dt><dd><strong>{{ prev.additionalHours }} hours</strong></dd></div>
                    <div><dt>Additional Rental Cost</dt><dd class="text-success"><strong>₹{{ prev.additionalPrice | number: '1.2-2' }}</strong></dd></div>
                  </div>
                  @if (!prev.available) {
                    <div class="alert alert-error mt-xs">
                      ⚠️ Vehicle is not available for requested period: {{ prev.conflictReason }}
                    </div>
                  } @else {
                    <p class="small text-success mt-xs">
                      ✓ Vehicle is available! Note: Extension payment of ₹{{ prev.additionalPrice | number: '1.2-2' }} will be payable at vehicle return.
                    </p>
                  }
                </div>
              }

              <div class="field mt-sm">
                <label>Reason / Notes for Partner</label>
                <input type="text" [(ngModel)]="extensionNotes" placeholder="e.g. Flight timing rescheduled, extended sightseeing" />
              </div>

              @if (extModalError()) {
                <div class="alert alert-error mt-sm">{{ extModalError() }}</div>
              }

              <div class="modal-actions mt-md">
                <button
                  type="button"
                  class="btn btn-primary"
                  (click)="submitExtensionRequest(b)"
                  [disabled]="extSubmitting() || extChecking() || !extPreview()?.available || !newExtensionEndTime"
                >
                  {{ extSubmitting() ? 'Submitting...' : 'Submit Extension Request' }}
                </button>
                <button type="button" class="btn btn-outline" (click)="closeExtensionModal()">Cancel</button>
              </div>
            </div>
          </div>
        }

        <!-- Payment Simulator Modal -->
        @if (activeOrder(); as order) {
          <div class="modal-backdrop">
            <div class="modal-card">
              <h3>Gateway Payment Simulator</h3>
              <p class="muted small">Order: <code>{{ order.gatewayOrderId }}</code></p>
              <div class="amount-box">
                <h2>₹{{ order.amount | number: '1.2-2' }} {{ order.currency }}</h2>
              </div>
              <div class="modal-actions mt-sm">
                <button type="button" class="btn btn-success" (click)="completeMockPayment(b, order)" [disabled]="actionLoading()">
                  Pay Now (Mock Signature Success)
                </button>
                <button type="button" class="btn btn-outline" (click)="activeOrder.set(null)">Close</button>
              </div>
            </div>
          </div>
        }
      }
    </div>
  `,
  styles: [`
    .detail-page { max-width: 1050px; margin: 0 auto; }
    .detail-nav { margin-bottom: 1rem; }
    .back-link { font-size: 0.875rem; color: var(--ir-teal); text-decoration: none; font-weight: 600; }
    .back-link:hover { text-decoration: underline; }
    .card { background: var(--ir-surface); border: 1px solid var(--ir-border); border-radius: var(--ir-radius-md); box-shadow: var(--ir-shadow-sm); }
    .pad { padding: 1.5rem; }
    .header-card { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 1rem; gap: 1rem; }
    .header-left h1 { font-size: 1.5rem; font-weight: 700; color: var(--ir-navy); margin: 0.25rem 0; }
    .ref-pill { display: inline-block; font-size: 0.75rem; background: var(--ir-sea-mist); color: var(--ir-navy); padding: 3px 8px; border-radius: var(--ir-radius-sm); font-weight: 700; border: 1px solid #c2e0d8; }
    .header-right { display: flex; flex-direction: column; gap: 0.4rem; align-items: flex-end; }
    .badge { font-size: 0.75rem; padding: 3px 10px; border-radius: var(--ir-radius-full); font-weight: 700; text-transform: uppercase; letter-spacing: 0.03em; }
    .badge-outline { background: transparent; border: 1px solid var(--ir-border); color: var(--ir-charcoal); }
    .badge-success { background: #dcfce7; color: #15803d; }
    .badge-warning { background: #fef3c7; color: #b45309; }
    .badge-info { background: #e0f2fe; color: #0369a1; }
    .badge-danger { background: #fee2e2; color: #b91c1c; }
    .badge-neutral { background: #f1f5f9; color: var(--ir-charcoal); }
    .action-banner { padding: 1rem 1.5rem; border-radius: var(--ir-radius-md); display: flex; justify-content: space-between; align-items: center; margin-bottom: 1rem; gap: 1rem; flex-wrap: wrap; }
    .action-banner.warning { background: #fef3c7; border: 1px solid #fde68a; color: #92400e; }
    .action-banner.danger { background: #fee2e2; border: 1px solid #fecaca; color: #991b1b; }
    .banner-content { display: flex; flex-direction: column; gap: 0.25rem; }
    .alert-info { background: #eff6ff; color: #1e40af; border: 1px solid #bfdbfe; padding: 0.5rem 0.75rem; border-radius: var(--ir-radius-sm); font-size: 0.8125rem; }
    .content-grid { display: grid; grid-template-columns: 1.6fr 1.1fr; gap: 1.5rem; }
    .itinerary-grid { display: flex; justify-content: space-between; align-items: center; background: var(--ir-sea-mist); padding: 1rem 1.25rem; border-radius: var(--ir-radius-sm); margin-top: 0.5rem; border: 1px solid #c2e0d8; }
    .itinerary-grid div { display: flex; flex-direction: column; gap: 0.2rem; }
    .itinerary-grid strong { color: var(--ir-navy); }
    .divider { font-size: 1.5rem; color: var(--ir-teal); font-weight: 700; }
    .driver-info { display: grid; grid-template-columns: 1fr 1fr; gap: 0.75rem; background: var(--ir-sea-mist); padding: 0.875rem 1rem; border-radius: var(--ir-radius-sm); margin-top: 0.5rem; font-size: 0.875rem; border: 1px solid #c2e0d8; }
    .manage-actions { display: flex; gap: 0.75rem; flex-wrap: wrap; }
    .btn { padding: 0.5rem 1rem; border-radius: var(--ir-radius-sm); font-weight: 600; cursor: pointer; border: none; font-size: 0.875rem; min-height: 40px; display: inline-flex; align-items: center; justify-content: center; transition: all var(--ir-transition); }
    .btn-primary { background: var(--ir-teal); color: #fff; }
    .btn-primary:hover { background: #0f8275; }
    .btn-outline { background: transparent; border: 1px solid var(--ir-border); color: var(--ir-teal); }
    .btn-outline:hover { background: var(--ir-sea-mist); border-color: var(--ir-teal); }
    .btn-danger-outline { background: transparent; border: 1px solid #fca5a5; color: #dc2626; }
    .btn-danger-outline:hover { background: #fee2e2; }
    .btn-danger { background: #dc2626; color: #fff; }
    .btn-danger:hover { background: #b91c1c; }
    .btn-success { background: #16a34a; color: #fff; }
    .btn-success:hover { background: #15803d; }
    .summary-card { background: var(--ir-surface); border: 1px solid var(--ir-border); }
    .summary-card h3 { font-size: 1.125rem; font-weight: 700; color: var(--ir-navy); margin: 0; }
    .pricing-list { display: flex; flex-direction: column; gap: 0.45rem; font-size: 0.875rem; margin-top: 0.75rem; }
    .pricing-list div { display: flex; justify-content: space-between; width: 100%; }
    .total-row { border-top: 1px solid var(--ir-border); padding-top: 0.5rem; margin-top: 0.25rem; font-size: 1.05rem; color: var(--ir-navy); font-weight: 700; }
    .deposit-box { background: var(--ir-sea-mist); border: 1px solid #c2e0d8; padding: 0.875rem; border-radius: var(--ir-radius-sm); }
    .dep-head { display: flex; justify-content: space-between; font-weight: 700; font-size: 0.875rem; color: var(--ir-navy); }
    .dep-status { display: flex; justify-content: space-between; align-items: center; margin-top: 0.4rem; }
    .inspection-record, .mod-record, .ext-record { background: var(--ir-sea-mist); padding: 0.875rem; border-radius: var(--ir-radius-sm); margin-top: 0.5rem; font-size: 0.875rem; border: 1px solid #c2e0d8; }
    .ext-preview-box { background: var(--ir-sea-mist); padding: 0.875rem; border-radius: var(--ir-radius-sm); border: 1px solid #c2e0d8; }
    .ml-xs { margin-left: 0.5rem; }
    .record-head { display: flex; justify-content: space-between; }
    .record-stats { display: flex; gap: 1.5rem; margin-top: 0.25rem; }
    .text-success { color: #15803d; font-weight: 600; }
    .text-warning { color: #b45309; font-weight: 600; }
    .text-danger { color: #b91c1c; font-weight: 600; }
    .small { font-size: 0.8125rem; }
    .muted { color: var(--ir-muted); }
    .mt-xs { margin-top: 0.25rem; }
    .mt-sm { margin-top: 0.5rem; }
    .mt-md { margin-top: 1rem; }
    .modal-backdrop { position: fixed; inset: 0; background: rgba(18, 59, 74, 0.65); display: flex; align-items: center; justify-content: center; z-index: 1000; padding: 1rem; }
    .modal-card { background: var(--ir-surface); padding: 1.75rem; border-radius: var(--ir-radius-lg); max-width: 480px; width: 100%; box-shadow: var(--ir-shadow-lg); border: 1px solid var(--ir-border); }
    .modal-card h3 { font-size: 1.25rem; font-weight: 700; color: var(--ir-navy); margin: 0 0 0.35rem 0; }
    .modal-actions { display: flex; gap: 0.5rem; justify-content: flex-end; }
    .cancel-preview-box { background: var(--ir-sea-mist); padding: 0.875rem; border-radius: var(--ir-radius-sm); margin-top: 0.5rem; border: 1px solid #c2e0d8; }
    .amount-box { text-align: center; margin: 1rem 0; background: var(--ir-sea-mist); padding: 1rem; border-radius: var(--ir-radius-sm); border: 1px dashed #c2e0d8; }
    .amount-box h2 { font-size: 1.75rem; font-weight: 800; color: var(--ir-navy); margin: 0; }
    .field { display: flex; flex-direction: column; gap: 0.35rem; }
    .field input { padding: 0.55rem 0.75rem; border: 1px solid var(--ir-border); border-radius: var(--ir-radius-sm); font-size: 0.875rem; }
    .field input:focus { outline: none; border-color: var(--ir-teal); box-shadow: 0 0 0 3px rgba(22, 184, 166, 0.15); }
    .alert-error { background: #fee2e2; color: #991b1b; padding: 0.5rem 0.75rem; border-radius: var(--ir-radius-sm); font-size: 0.8125rem; }
    @media (max-width: 850px) { .content-grid { grid-template-columns: 1fr; } }
  `]
})
export class TouristBookingDetailComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly bookingService = inject(BookingService);
  private readonly authService = inject(AuthService);
  private readonly razorpayLoader = inject(RazorpayLoaderService);

  bookingPublicId = '';
  booking = signal<BookingDetailDto | null>(null);
  loading = signal<boolean>(true);
  error = signal<string | null>(null);
  paymentStatus = signal<string | null>(null);
  paymentError = signal<string | null>(null);
  submitting = signal<boolean>(false);
  razorpayModalActive = signal<boolean>(false);
  private verifyingOrderId: string | null = null;

  showRescheduleModal = signal<boolean>(false);
  newStartTime = '';
  newEndTime = '';
  modifyReason = '';

  showCancelModal = signal<boolean>(false);
  cancelReason = '';
  cancellationPreview = signal<CancellationPreviewResponse | null>(null);

  extensions = signal<BookingExtensionDto[]>([]);
  showExtensionModal = signal<boolean>(false);
  newExtensionEndTime = '';
  extensionNotes = '';
  extChecking = signal<boolean>(false);
  extSubmitting = signal<boolean>(false);
  extPreview = signal<ExtensionPreviewDto | null>(null);
  extModalError = signal<string | null>(null);

  activeOrder = signal<GatewayCheckoutOrderResponse | null>(null);
  actionLoading = signal<boolean>(false);
  modalError = signal<string | null>(null);

  ngOnInit(): void {
    this.bookingPublicId = this.route.snapshot.paramMap.get('publicId') || '';
    if (!this.bookingPublicId) {
      this.error.set('Missing booking public identifier.');
      this.loading.set(false);
      return;
    }
    this.fetchBooking();
  }

  fetchBooking(): void {
    this.bookingService.getMyBooking(this.bookingPublicId).subscribe({
      next: (b) => {
        this.booking.set(b);
        this.loading.set(false);
        this.fetchExtensions();
      },
      error: (err) => {
        this.error.set(err?.error?.detail || err?.message || 'Failed to load booking details.');
        this.loading.set(false);
      },
    });
  }

  isPaymentDeadlineExpired(b: BookingDetailDto): boolean {
    if (!b.summary.paymentDeadlineAt) {
      return false;
    }
    return new Date(b.summary.paymentDeadlineAt).getTime() <= Date.now();
  }

  openPaymentModal(b: BookingDetailDto): void {
    if (this.submitting() || this.actionLoading() || this.razorpayModalActive()) {
      return;
    }
    this.submitting.set(true);
    this.paymentError.set(null);
    this.paymentStatus.set('Initializing secure payment order...');

    const idempKey = `retry_pay_${b.summary.publicId}_${Date.now()}`;

    this.bookingService.initiateCheckoutOrder(b.summary.publicId, idempKey).subscribe({
      next: (order: GatewayCheckoutOrderResponse) => {
        this.handleOrderReceived(order, b);
      },
      error: (err: any) => {
        this.submitting.set(false);
        this.paymentStatus.set(null);
        this.paymentError.set(err?.error?.detail || err?.error?.message || 'Could not initiate payment order.');
      },
    });
  }

  private handleOrderReceived(order: GatewayCheckoutOrderResponse, b: BookingDetailDto): void {
    if (order.gatewayProvider === 'razorpay') {
      this.launchRazorpay(order, b);
    } else {
      // Mock gateway simulation modal
      this.razorpayModalActive.set(false);
      this.submitting.set(false);
      this.paymentStatus.set(null);
      this.activeOrder.set(order);
    }
  }

  private launchRazorpay(order: GatewayCheckoutOrderResponse, b: BookingDetailDto): void {
    if (!order.keyId || !order.keyId.trim()) {
      this.razorpayModalActive.set(false);
      this.submitting.set(false);
      this.paymentStatus.set(null);
      this.paymentError.set('Payment gateway configuration error: public Key ID is missing.');
      return;
    }

    this.submitting.set(true);
    this.paymentStatus.set('Loading secure payment gateway...');
    this.paymentError.set(null);

    this.razorpayLoader.load().then(
      (Razorpay) => {
        try {
          this.openRazorpayModal(Razorpay, order, b);
        } catch (err: any) {
          this.razorpayModalActive.set(false);
          this.submitting.set(false);
          this.paymentStatus.set(null);
          this.paymentError.set('Failed to initialize Razorpay Checkout: ' + (err?.message || 'Unknown error'));
        }
      },
      (err: any) => {
        this.razorpayModalActive.set(false);
        this.submitting.set(false);
        this.paymentStatus.set(null);
        this.paymentError.set(
          err?.message || 'Failed to load Razorpay payment SDK. Please check your internet connection or ad blocker settings.'
        );
      }
    );
  }

  private openRazorpayModal(
    Razorpay: RazorpayConstructor,
    order: GatewayCheckoutOrderResponse,
    b: BookingDetailDto
  ): void {
    const user = this.authService.currentUser();
    const userName = user ? `${user.firstName || ''} ${user.lastName || ''}`.trim() : '';

    const options: RazorpayOptions = {
      key: order.keyId!,
      amount: Math.round(order.amount * 100), // paise
      currency: order.currency || 'INR',
      name: 'IslandRide',
      description: `Rental Booking: ${order.bookingReference}`,
      order_id: order.gatewayOrderId,
      prefill: {
        name: userName || undefined,
        email: user?.email || undefined,
        contact: b.customerEmergencyContact || user?.phone || undefined,
      },
      theme: {
        color: '#0f766e',
      },
      modal: {
        ondismiss: () => {
          this.razorpayModalActive.set(false);
          this.submitting.set(false);
          this.paymentStatus.set(null);
          this.paymentError.set(
            'Payment was not completed. You can retry before your payment window expires.'
          );
        },
      },
      handler: (response: RazorpayPaymentSuccessResponse) => {
        this.handlePaymentSuccess(response, b);
      },
    };

    const rzp = new Razorpay(options);

    rzp.on('payment.failed', (errResponse: RazorpayErrorResponse) => {
      // The modal remains open so the customer can retry with an alternative payment method.
      // Keep submitting and razorpayModalActive true to prevent overlapping checkout instances.
      const reason = errResponse?.error?.description || errResponse?.error?.reason || 'Payment was declined or failed.';
      this.paymentError.set(
        `Payment failed: ${reason}. You can retry with another payment method in the checkout window or close it to retry later.`
      );
      this.paymentStatus.set('Payment attempt failed. Checkout window is still active.');
    });

    this.razorpayModalActive.set(true);
    this.paymentStatus.set('Awaiting payment authorization...');
    rzp.open();
  }

  private handlePaymentSuccess(
    response: RazorpayPaymentSuccessResponse,
    b: BookingDetailDto
  ): void {
    if (this.verifyingOrderId === response.razorpay_order_id) {
      return;
    }
    this.verifyingOrderId = response.razorpay_order_id;
    this.razorpayModalActive.set(false);

    this.submitting.set(true);
    this.paymentStatus.set('Payment authorized. Verifying cryptographic signature with server...');
    this.paymentError.set(null);

    const verifyPayload = {
      bookingPublicId: b.summary.publicId,
      gatewayOrderId: response.razorpay_order_id,
      gatewayPaymentId: response.razorpay_payment_id,
      gatewaySignature: response.razorpay_signature,
    };
    const idempKey = `ver_${response.razorpay_order_id}`;

    this.bookingService.verifyPayment(verifyPayload, idempKey).subscribe({
      next: (_res: PaymentVerificationResponse) => {
        this.verifyingOrderId = null;
        this.submitting.set(false);
        this.paymentStatus.set(null);
        this.paymentError.set(null);
        this.fetchBooking();
      },
      error: (err: any) => {
        this.verifyingOrderId = null;
        this.submitting.set(false);
        this.paymentStatus.set(null);
        const errorDetail = err?.error?.detail || err?.error?.message || err?.message || 'Verification failed.';
        this.paymentError.set(
          `Payment verification error: ${errorDetail}. If your account was debited, your reservation will be updated automatically via webhook reconciliation.`
        );
      },
    });
  }

  completeMockPayment(b: BookingDetailDto, order: GatewayCheckoutOrderResponse): void {
    this.actionLoading.set(true);
    this.paymentError.set(null);
    this.bookingService.simulateMockPayment(order.gatewayOrderId, 'CAPTURE_SUCCESS').subscribe({
      next: (simRes: MockPaymentSimulateResponse) => {
        this.bookingService
          .verifyPayment(
            {
              bookingPublicId: b.summary.publicId,
              gatewayOrderId: simRes.gatewayOrderId,
              gatewayPaymentId: simRes.gatewayPaymentId,
              gatewaySignature: simRes.checkoutSignature,
            },
            `ver_${simRes.gatewayOrderId}`
          )
          .subscribe({
            next: () => {
              this.actionLoading.set(false);
              this.activeOrder.set(null);
              this.fetchBooking();
            },
            error: (err) => {
              this.actionLoading.set(false);
              this.paymentError.set(err?.error?.detail || 'Payment verification failed.');
            },
          });
      },
      error: (err) => {
        this.actionLoading.set(false);
        this.paymentError.set(err?.error?.detail || 'Simulation error.');
      },
    });
  }

  openRescheduleModal(b: BookingDetailDto): void {
    this.newStartTime = b.summary.startTime.slice(0, 16);
    this.newEndTime = b.summary.endTime.slice(0, 16);
    this.modifyReason = '';
    this.modalError.set(null);
    this.showRescheduleModal.set(true);
  }

  submitReschedule(b: BookingDetailDto): void {
    this.actionLoading.set(true);
    this.modalError.set(null);
    const startIso = new Date(this.newStartTime).toISOString();
    const endIso = new Date(this.newEndTime).toISOString();

    this.bookingService
      .modifyBooking(b.summary.publicId, {
        newStartTime: startIso,
        newEndTime: endIso,
        reason: this.modifyReason || 'Tourist requested reschedule',
      })
      .subscribe({
        next: (updated) => {
          this.booking.set(updated);
          this.actionLoading.set(false);
          this.showRescheduleModal.set(false);
        },
        error: (err) => {
          this.actionLoading.set(false);
          this.modalError.set(err?.error?.detail || err?.message || 'Could not reschedule reservation.');
        },
      });
  }

  openCancelModal(b: BookingDetailDto): void {
    this.actionLoading.set(true);
    this.modalError.set(null);
    this.bookingService.previewCancellation(b.summary.publicId).subscribe({
      next: (prev) => {
        this.cancellationPreview.set(prev);
        this.actionLoading.set(false);
        this.showCancelModal.set(true);
      },
      error: (err) => {
        this.actionLoading.set(false);
        alert(err?.error?.detail || 'Could not calculate cancellation preview.');
      },
    });
  }

  submitCancel(b: BookingDetailDto): void {
    this.actionLoading.set(true);
    this.modalError.set(null);
    this.bookingService.cancelBooking(b.summary.publicId, this.cancelReason).subscribe({
      next: (cancelled) => {
        this.booking.set(cancelled);
        this.actionLoading.set(false);
        this.showCancelModal.set(false);
      },
      error: (err) => {
        this.actionLoading.set(false);
        this.modalError.set(err?.error?.detail || err?.message || 'Cancellation failed.');
      },
    });
  }

  fetchExtensions(): void {
    if (!this.bookingPublicId) return;
    this.bookingService.listExtensions(this.bookingPublicId).subscribe({
      next: (exts) => this.extensions.set(exts || []),
      error: () => {},
    });
  }

  openExtensionModal(b: BookingDetailDto): void {
    this.newExtensionEndTime = '';
    this.extensionNotes = '';
    this.extPreview.set(null);
    this.extModalError.set(null);
    this.showExtensionModal.set(true);
  }

  closeExtensionModal(): void {
    this.showExtensionModal.set(false);
    this.extPreview.set(null);
    this.extModalError.set(null);
  }

  minExtensionDate(b: BookingDetailDto): string {
    return b.summary.endTime ? b.summary.endTime.slice(0, 16) : '';
  }

  onExtensionTimeChange(b: BookingDetailDto): void {
    if (!this.newExtensionEndTime) {
      this.extPreview.set(null);
      return;
    }
    const requested = new Date(this.newExtensionEndTime);
    const current = new Date(b.summary.endTime);
    if (requested.getTime() <= current.getTime()) {
      this.extModalError.set('Requested end time must be after the current return time.');
      this.extPreview.set(null);
      return;
    }
    this.extModalError.set(null);
    this.extChecking.set(true);
    this.bookingService.previewExtension(b.summary.publicId, requested.toISOString()).subscribe({
      next: (prev) => {
        this.extPreview.set(prev);
        this.extChecking.set(false);
      },
      error: (err) => {
        this.extChecking.set(false);
        this.extModalError.set(err?.error?.detail || err?.message || 'Failed to check extension availability.');
      },
    });
  }

  submitExtensionRequest(b: BookingDetailDto): void {
    if (!this.newExtensionEndTime || !this.extPreview()?.available) {
      return;
    }
    this.extSubmitting.set(true);
    this.extModalError.set(null);
    const requested = new Date(this.newExtensionEndTime).toISOString();

    this.bookingService
      .requestExtension(
        b.summary.publicId,
        requested,
        this.extensionNotes || 'Customer requested rental extension'
      )
      .subscribe({
        next: () => {
          this.extSubmitting.set(false);
          this.closeExtensionModal();
          this.fetchBooking();
        },
        error: (err) => {
          this.extSubmitting.set(false);
          this.extModalError.set(err?.error?.detail || err?.message || 'Failed to submit extension request.');
        },
      });
  }

  extBadgeClass(status: string): string {
    switch (status) {
      case 'APPROVED':
        return 'badge-success';
      case 'PENDING':
        return 'badge-warning';
      case 'REJECTED':
        return 'badge-danger';
      default:
        return 'badge-neutral';
    }
  }

  badgeClass(status: string): string {
    switch (status) {
      case 'CONFIRMED':
      case 'COMPLETED':
        return 'badge-success';
      case 'ACTIVE':
        return 'badge-info';
      case 'AWAITING_PARTNER_APPROVAL':
      case 'APPROVED':
      case 'PENDING_PAYMENT':
        return 'badge-warning';
      case 'CANCELLED':
      case 'REJECTED':
      case 'EXPIRED':
      case 'NO_SHOW':
        return 'badge-danger';
      default:
        return 'badge-neutral';
    }
  }
}
