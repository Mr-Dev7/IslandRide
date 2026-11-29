import { Injectable, signal } from '@angular/core';

export interface PendingBooking {
  serviceType: 'RENTAL' | 'CAB' | 'GUIDE' | 'EVENT';
  vehiclePublicId?: string;
  vehicleTitle?: string;
  partnerTradeName?: string;
  categoryCode?: string;
  categoryName?: string;
  islandId?: number;
  islandName?: string;
  tripPurpose?: string;
  durationType?: string;
  pickupTime?: string;
  returnTime?: string;
  pickupLocationName?: string;
  destinationName?: string;
  passengerCount?: number;
  dailyRate?: number;
  estimatedPrice?: number;
  itineraryNotes?: string;
  returnUrl: string;
}

const STORAGE_KEY = 'islandride_pending_booking';

@Injectable({
  providedIn: 'root',
})
export class BookingStateService {
  private readonly pendingBooking = signal<PendingBooking | null>(null);

  constructor() {
    this.restoreFromStorage();
  }

  private restoreFromStorage(): void {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (raw) {
        const parsed = JSON.parse(raw) as PendingBooking;
        this.pendingBooking.set(parsed);
      }
    } catch {
      localStorage.removeItem(STORAGE_KEY);
    }
  }

  savePendingBooking(booking: PendingBooking): void {
    this.pendingBooking.set(booking);
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(booking));
    } catch (e) {
      console.warn('Failed to persist pending booking to localStorage', e);
    }
  }

  getPendingBooking(): PendingBooking | null {
    if (!this.pendingBooking()) {
      this.restoreFromStorage();
    }
    return this.pendingBooking();
  }

  clearPendingBooking(): void {
    this.pendingBooking.set(null);
    try {
      localStorage.removeItem(STORAGE_KEY);
    } catch {
      // ignore
    }
  }

  hasPendingBooking(): boolean {
    return this.getPendingBooking() !== null;
  }
}

