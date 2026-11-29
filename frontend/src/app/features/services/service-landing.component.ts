import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';

interface ServiceInfo {
  tag: string;
  title: string;
  subtitle: string;
  icon: string;
  features: { icon: string; title: string; desc: string }[];
  hubs: string[];
  launchNote: string;
}

@Component({
  selector: 'app-service-landing',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="service-landing-container">
      <header class="service-hero">
        <span class="service-tag">{{ currentService()?.tag }}</span>
        <div class="title-with-icon">
          <span class="hero-icon">{{ currentService()?.icon }}</span>
          <h1>{{ currentService()?.title }}</h1>
        </div>
        <p class="service-sub">{{ currentService()?.subtitle }}</p>

        <div class="cta-row">
          <a routerLink="/become-a-partner" class="btn-partner-cta">
            Join as a {{ currentService()?.tag }} Provider &rarr;
          </a>
          <a routerLink="/shops" class="btn-secondary-cta">
            Browse Vehicle Rentals
          </a>
        </div>
      </header>

      <!-- Key Features Section -->
      <section class="features-section">
        <div class="section-heading">
          <h2>Key Platform Capabilities & Standards</h2>
          <p>Designed specifically for island travel logistics and local transport operators</p>
        </div>

        <div class="features-grid">
          @for (f of currentService()?.features; track f.title) {
            <div class="feature-card">
              <div class="feature-icon">{{ f.icon }}</div>
              <h3>{{ f.title }}</h3>
              <p>{{ f.desc }}</p>
            </div>
          }
        </div>
      </section>

      <!-- Islands & Operating Hubs -->
      <section class="hubs-section">
        <h2>Operating Islands & Transfer Corridors</h2>
        <div class="hubs-list">
          @for (hub of currentService()?.hubs; track hub) {
            <div class="hub-item">
              <span class="hub-bullet">&bull;</span>
              <span>{{ hub }}</span>
            </div>
          }
        </div>
      </section>

      <!-- Phase Launch Notice -->
      <section class="launch-notice">
        <div class="notice-card">
          <div class="notice-badge">Marketplace Rollout</div>
          <h3>{{ currentService()?.launchNote }}</h3>
          <p>
            Local Andaman operators and licensed professionals are actively being onboarded and verified.
            Get your business ready for tourists ahead of the upcoming travel season.
          </p>
          <a routerLink="/become-a-partner" class="btn-apply-now">
            Apply for Partner Verification &rarr;
          </a>
        </div>
      </section>
    </div>
  `,
  styles: [`
    .service-landing-container {
      max-width: 1140px;
      margin: 0 auto;
      padding: 1.5rem 1rem 4rem 1rem;
    }

    .service-hero {
      background: linear-gradient(135deg, var(--ir-navy) 0%, #0d4b58 100%);
      color: #ffffff;
      padding: 3.5rem 2rem;
      border-radius: 16px;
      text-align: center;
      margin-bottom: 2.5rem;
      box-shadow: 0 10px 25px rgba(15, 23, 42, 0.15);
    }

    .service-tag {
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
      margin-bottom: 1rem;
    }

    .title-with-icon {
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 0.75rem;
      margin-bottom: 1rem;
    }

    .hero-icon {
      font-size: 2.5rem;
    }

    .service-hero h1 {
      font-size: 2.25rem;
      font-weight: 800;
      letter-spacing: -0.025em;
      margin: 0;
      color: #ffffff;
    }

    .service-sub {
      color: #e2e8f0;
      max-width: 680px;
      margin: 0 auto 2rem auto;
      font-size: 1.05rem;
      line-height: 1.6;
    }

    .cta-row {
      display: flex;
      justify-content: center;
      gap: 1rem;
      flex-wrap: wrap;
    }

    .btn-partner-cta {
      background: var(--ir-teal, #14b8a6);
      color: #ffffff;
      padding: 0.75rem 1.5rem;
      border-radius: 8px;
      font-weight: 700;
      text-decoration: none;
      transition: background 0.2s ease;
    }

    .btn-partner-cta:hover {
      background: #0d9488;
    }

    .btn-secondary-cta {
      background: rgba(255, 255, 255, 0.12);
      color: #ffffff;
      border: 1px solid rgba(255, 255, 255, 0.2);
      padding: 0.75rem 1.5rem;
      border-radius: 8px;
      font-weight: 600;
      text-decoration: none;
      transition: all 0.2s ease;
    }

    .btn-secondary-cta:hover {
      background: rgba(255, 255, 255, 0.2);
    }

    .features-section {
      margin-bottom: 3rem;
    }

    .section-heading {
      text-align: center;
      margin-bottom: 2rem;
    }

    .section-heading h2 {
      font-size: 1.6rem;
      font-weight: 800;
      color: #0f172a;
      margin: 0 0 0.4rem 0;
    }

    .section-heading p {
      color: #64748b;
      font-size: 0.95rem;
      margin: 0;
    }

    .features-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(260px, 1fr));
      gap: 1.5rem;
    }

    .feature-card {
      background: #ffffff;
      border: 1px solid #e2e8f0;
      border-radius: 12px;
      padding: 1.75rem;
      box-shadow: 0 2px 6px rgba(0, 0, 0, 0.03);
    }

    .feature-icon {
      font-size: 2rem;
      margin-bottom: 0.75rem;
    }

    .feature-card h3 {
      font-size: 1.1rem;
      font-weight: 700;
      color: #0f172a;
      margin: 0 0 0.5rem 0;
    }

    .feature-card p {
      font-size: 0.875rem;
      color: #64748b;
      line-height: 1.5;
      margin: 0;
    }

    .hubs-section {
      background: #f8fafc;
      border: 1px solid #e2e8f0;
      border-radius: 16px;
      padding: 2rem;
      margin-bottom: 3rem;
      text-align: center;
    }

    .hubs-section h2 {
      font-size: 1.35rem;
      font-weight: 800;
      color: #0f172a;
      margin: 0 0 1.25rem 0;
    }

    .hubs-list {
      display: flex;
      justify-content: center;
      gap: 1.5rem;
      flex-wrap: wrap;
    }

    .hub-item {
      display: inline-flex;
      align-items: center;
      gap: 0.4rem;
      background: #ffffff;
      border: 1px solid #cbd5e1;
      padding: 0.4rem 1rem;
      border-radius: 9999px;
      font-size: 0.875rem;
      font-weight: 600;
      color: #334155;
    }

    .hub-bullet {
      color: var(--ir-teal, #14b8a6);
      font-size: 1.2rem;
    }

    .launch-notice {
      text-align: center;
    }

    .notice-card {
      background: #f0fdf4;
      border: 1.5px dashed #86efac;
      border-radius: 16px;
      padding: 2.5rem 2rem;
      max-width: 720px;
      margin: 0 auto;
    }

    .notice-badge {
      display: inline-block;
      background: #166534;
      color: #ffffff;
      padding: 2px 10px;
      border-radius: 9999px;
      font-size: 0.75rem;
      font-weight: 700;
      text-transform: uppercase;
      letter-spacing: 0.05em;
      margin-bottom: 1rem;
    }

    .notice-card h3 {
      font-size: 1.35rem;
      font-weight: 800;
      color: #14532d;
      margin: 0 0 0.5rem 0;
    }

    .notice-card p {
      font-size: 0.95rem;
      color: #166534;
      line-height: 1.6;
      margin: 0 0 1.5rem 0;
    }

    .btn-apply-now {
      display: inline-block;
      background: #15803d;
      color: #ffffff;
      padding: 0.75rem 1.5rem;
      border-radius: 8px;
      font-weight: 700;
      text-decoration: none;
      transition: background 0.2s ease;
    }

    .btn-apply-now:hover {
      background: #166534;
    }

    @media (max-width: 768px) {
      .service-hero {
        padding: 2rem 1rem;
      }
      .service-hero h1 {
        font-size: 1.75rem;
      }
    }
  `]
})
export class ServiceLandingComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);

  readonly currentService = signal<ServiceInfo | null>(null);

  private readonly serviceData: Record<string, ServiceInfo> = {
    cabs: {
      tag: 'Pre-booked Cabs',
      title: 'Island Cabs & Sightseeing Transfers',
      subtitle:
        'Reliable point-to-point transfers between Veer Savarkar Airport (Port Blair), Phoenix Bay Jetty, Haddo Wharf, and Swaraj Dweep / Shaheed Dweep destinations.',
      icon: '🚖',
      features: [
        {
          icon: '✈️',
          title: 'Airport & Jetty Pickup',
          desc: 'Guaranteed cab arrivals synced with flight landing and inter-island ferry berthing schedules.',
        },
        {
          icon: '🗺️',
          title: 'Full & Half-Day Sightseeing',
          desc: 'Explore Cellular Jail, Chidiya Tapu sunset, Corbyn’s Cove, and Radhanagar Beach at your pace.',
        },
        {
          icon: '🛣️',
          title: 'Outstation ATR Transfers',
          desc: 'Safe, permitted transit via the Andaman Trunk Road (ATR) to Baratang Limestone Caves and Diglipur.',
        },
      ],
      hubs: [
        'Port Blair (Airport / Phoenix Bay)',
        'Havelock (Govind Nagar Jetty)',
        'Neil (Bharatpur Jetty)',
        'Baratang & Rangat',
      ],
      launchNote: 'Full Cab Dispatch System Releasing in Phase 16',
    },
    buses: {
      tag: 'Bus & Coach Services',
      title: 'Scheduled Island Tourist Bus Routes',
      subtitle:
        'Affordable, comfortable coach transit across major Andaman island arteries with digital seat reservation and real-time departure boards.',
      icon: '🚌',
      features: [
        {
          icon: '💺',
          title: 'Interactive Seat Selection',
          desc: 'Select your preferred window or aisle seats with live occupancy view prior to checkout.',
        },
        {
          icon: '⏱️',
          title: 'Fixed Timetables',
          desc: 'Reliable scheduled departures connecting North, Middle, and South Andaman transit junctions.',
        },
        {
          icon: '🎫',
          title: 'Digital Boarding Passes',
          desc: 'QR-coded mobile boarding pass valid for swift ticket scan and check-in at bus bays.',
        },
      ],
      hubs: [
        'Port Blair Bus Terminus',
        'Baratang Transit Station',
        'Rangat Central Hub',
        'Mayabunder & Diglipur',
      ],
      launchNote: 'Bus Route Scheduling & Seat Picker Releasing in Phase 16',
    },
    guides: {
      tag: 'Certified Local Guides',
      title: 'Verified Andaman Experience Guides',
      subtitle:
        'Connect with certified local guides fluent in English, Hindi, and Bengali for heritage tours, deep jungle trekking, and coral reef snorkeling.',
      icon: '🧭',
      features: [
        {
          icon: '🏛️',
          title: 'Heritage & Freedom History',
          desc: 'Immersive storytelling at the Cellular Jail National Memorial, Ross Island (Netaji Subhash Chandra Bose Dweep), and Viper Island.',
        },
        {
          icon: '🤿',
          title: 'Marine Life & Coral Trails',
          desc: 'Safety-certified snorkeling guides for Elephant Beach, Nemo Reef, and Bharatpur coral gardens.',
        },
        {
          icon: '🌿',
          title: 'Trekking & Rainforest Expeditions',
          desc: 'Guided hikes to Mount Harriet (Mount Manipur National Park) and Chidiyatapu Munda Pahar.',
        },
      ],
      hubs: [
        'Port Blair Historic Zone',
        'Swaraj Dweep (Havelock Marine Parks)',
        'Shaheed Dweep (Neil Island Reefs)',
        'Baratang Mangrove Trails',
      ],
      launchNote: 'Guide Booking & Verification Releasing in Phase 17',
    },
    events: {
      tag: 'Island Events & Venue Passes',
      title: 'Andaman Island Events & Nightlife',
      subtitle:
        'Discover beachside acoustic sessions, seafood galas, water sport festivals, and cultural events across Havelock and Port Blair.',
      icon: '🎉',
      features: [
        {
          icon: '🏖️',
          title: 'Beachside Cultural Evenings',
          desc: 'Live acoustic music, local indigenous crafts, and Andaman seafood culinary galas under the stars.',
        },
        {
          icon: '🎟️',
          title: 'Strict 15-Day Prior Review',
          desc: 'All event venues and safety clearances are strictly verified and locked 15 days in advance.',
        },
        {
          icon: '📲',
          title: 'Instant QR Door Check-In',
          desc: 'Fast, secure entrance ticket scanning with anti-fraud single-use digital tokens.',
        },
      ],
      hubs: [
        'Radhanagar & Vijay Nagar (Havelock)',
        'Marina Park & Corbyn’s Cove (Port Blair)',
        'Laxmanpur Sunset Shore (Neil)',
      ],
      launchNote: 'Strict 15-Day Event Ticketing & QR Scanner Releasing in Phase 18',
    },
  };

  ngOnInit(): void {
    this.route.url.subscribe((segments) => {
      const path = segments[0]?.path || 'cabs';
      this.currentService.set(this.serviceData[path] || this.serviceData['cabs']);
    });
  }
}

