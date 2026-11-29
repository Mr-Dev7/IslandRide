import { Injectable, inject, signal, computed } from '@angular/core';
import { CatalogService } from './catalog.service';
import { IslandDto } from '../models/vehicle.models';

const STORAGE_KEY = 'islandride_selected_island_id';

@Injectable({
  providedIn: 'root'
})
export class IslandContextService {
  private readonly catalogService = inject(CatalogService);

  readonly islands = signal<IslandDto[]>([]);
  readonly selectedIslandId = signal<number | null>(this.getInitialIslandId());

  readonly selectedIsland = computed(() => {
    const id = this.selectedIslandId();
    if (id == null) return null;
    return this.islands().find(i => i.id === id) ?? null;
  });

  constructor() {
    this.loadIslands();
  }

  loadIslands(): void {
    this.catalogService.getIslands().subscribe({
      next: (list) => {
        if (list && list.length > 0) {
          this.islands.set(list);
        }
      },
      error: (err) => {
        // Fallback default islands if offline
        console.warn('Could not load islands from API, using fallback defaults', err);
        if (this.islands().length === 0) {
          this.islands.set([
            { id: 1, name: 'South Andaman', displayAlias: 'Sri Vijaya Puram (Port Blair)', code: 'PORT_BLAIR', description: 'Capital hub', displayOrder: 1, active: true },
            { id: 2, name: 'Swaraj Dweep', displayAlias: 'Havelock Island', code: 'HAVELOCK', description: 'Beaches & watersports', displayOrder: 2, active: true },
            { id: 3, name: 'Shaheed Dweep', displayAlias: 'Neil Island', code: 'NEIL', description: 'Serene coral beaches', displayOrder: 3, active: true },
            { id: 4, name: 'Middle Andaman', displayAlias: 'Baratang & Rangat', code: 'MIDDLE_ANDAMAN', description: 'Mangroves & ATR corridor', displayOrder: 4, active: true },
            { id: 5, name: 'North Andaman', displayAlias: 'Diglipur', code: 'DIGLIPUR', description: 'Twin islands & peaks', displayOrder: 5, active: true },
          ]);
        }
      }
    });
  }

  setSelectedIsland(islandId: number | null): void {
    this.selectedIslandId.set(islandId);
    try {
      if (islandId != null) {
        localStorage.setItem(STORAGE_KEY, islandId.toString());
      } else {
        localStorage.removeItem(STORAGE_KEY);
      }
    } catch {
      // Storage unavailable or disabled
    }
  }

  private getInitialIslandId(): number | null {
    try {
      const stored = localStorage.getItem(STORAGE_KEY);
      return stored ? parseInt(stored, 10) : null;
    } catch {
      return null;
    }
  }
}

