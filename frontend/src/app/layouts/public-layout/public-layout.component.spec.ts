import { ComponentFixture, TestBed } from '@angular/core/testing';
import { PublicLayoutComponent } from './public-layout.component';
import { AuthService } from '../../core/services/auth.service';
import { IslandContextService } from '../../core/services/island-context.service';
import { provideRouter } from '@angular/router';
import { signal } from '@angular/core';
import { UserDto } from '../../core/models/auth.models';
import { of } from 'rxjs';

describe('PublicLayoutComponent (Responsive Header & Navigation)', () => {
  let component: PublicLayoutComponent;
  let fixture: ComponentFixture<PublicLayoutComponent>;

  let mockCurrentUser = signal<UserDto | null>(null);
  let mockIsAuthenticated = signal<boolean>(false);
  let mockIsTourist = signal<boolean>(false);
  let mockIsPartner = signal<boolean>(false);
  let mockIsAdmin = signal<boolean>(false);

  let mockAuthService: any;
  let mockIslandContext: any;

  beforeEach(async () => {
    mockCurrentUser.set(null);
    mockIsAuthenticated.set(false);
    mockIsTourist.set(false);
    mockIsPartner.set(false);
    mockIsAdmin.set(false);

    mockAuthService = {
      currentUser: mockCurrentUser,
      isAuthenticated: mockIsAuthenticated,
      isTourist: mockIsTourist,
      isPartner: mockIsPartner,
      isAdmin: mockIsAdmin,
      logout: jasmine.createSpy('logout').and.returnValue(of(true))
    };

    mockIslandContext = {
      islands: signal([
        { id: 1, name: 'South Andaman', displayAlias: 'Sri Vijaya Puram (Port Blair)', code: 'PORT_BLAIR', description: '', displayOrder: 1, active: true },
        { id: 2, name: 'Swaraj Dweep', displayAlias: 'Havelock Island', code: 'HAVELOCK', description: '', displayOrder: 2, active: true },
      ]),
      selectedIslandId: signal<number | null>(null),
      setSelectedIsland: jasmine.createSpy('setSelectedIsland')
    };

    await TestBed.configureTestingModule({
      imports: [PublicLayoutComponent],
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: mockAuthService },
        { provide: IslandContextService, useValue: mockIslandContext }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(PublicLayoutComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('renders brand logo and island location selector', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    const logo = compiled.querySelector('.logo');
    expect(logo).toBeTruthy();
    expect(logo?.textContent).toContain('Island');
    expect(logo?.textContent).toContain('Ride');

    const selector = compiled.querySelector('.header-location-selector');
    expect(selector).toBeTruthy();
    const select = compiled.querySelector('.island-select') as HTMLSelectElement;
    expect(select).toBeTruthy();
    expect(select.options.length).toBe(3); // All Andaman + 2 mock islands
  });

  it('renders all four core services in desktop navigation', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    const navLinks = Array.from(compiled.querySelectorAll('.desktop-nav .nav-link'))
      .map(el => el.textContent?.trim());

    expect(navLinks.some(text => text?.includes('Shops'))).toBeTrue();
    expect(navLinks.some(text => text?.includes('Rentals'))).toBeTrue();
    expect(navLinks.some(text => text?.includes('Cabs'))).toBeTrue();
    expect(navLinks.some(text => text?.includes('Guides'))).toBeTrue();
    expect(navLinks.some(text => text?.includes('Events'))).toBeTrue();
  });

  it('unauthenticated state displays Sign In and Become a Partner; never displays Sign Out', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    const signInBtn = compiled.querySelector('.btn-signin');
    expect(signInBtn).toBeTruthy();
    expect(signInBtn?.textContent).toContain('Sign In');

    const becomePartnerBtn = compiled.querySelector('.btn-become-partner');
    expect(becomePartnerBtn).toBeTruthy();

    const signOutBtn = compiled.querySelector('.btn-logout');
    expect(signOutBtn).toBeFalsy();
    const userMenu = compiled.querySelector('.user-menu-wrapper');
    expect(userMenu).toBeFalsy();
  });

  it('authenticated Tourist state displays Tourist Bookings and Profile Menu; does NOT display Sign In', () => {
    mockCurrentUser.set({
      publicId: 'usr_tourist_101',
      email: 'rajesh@example.com',
      phone: '+91 9876543210',
      firstName: 'Rajesh',
      lastName: 'Sharma',
      status: 'ACTIVE',
      roles: ['ROLE_TOURIST']
    });
    mockIsAuthenticated.set(true);
    mockIsTourist.set(true);
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;

    // Sign in button must be hidden
    expect(compiled.querySelector('.btn-signin')).toBeFalsy();

    // Tourist Bookings link must be present
    const bookingsLink = compiled.querySelector('.nav-bookings');
    expect(bookingsLink).toBeTruthy();
    expect(bookingsLink?.textContent).toContain('Tourist Bookings');

    // User profile button must display first name and initials
    const userBtn = compiled.querySelector('.user-profile-btn');
    expect(userBtn).toBeTruthy();
    expect(userBtn?.textContent).toContain('Rajesh');
    expect(compiled.querySelector('.user-avatar-badge')?.textContent?.trim()).toBe('RS');
  });

  it('toggles User Profile Dropdown menu on click', () => {
    mockCurrentUser.set({
      publicId: 'usr_tourist_101',
      email: 'rajesh@example.com',
      phone: '+91 9876543210',
      firstName: 'Rajesh',
      lastName: 'Sharma',
      status: 'ACTIVE',
      roles: ['ROLE_TOURIST']
    });
    mockIsAuthenticated.set(true);
    mockIsTourist.set(true);
    fixture.detectChanges();

    expect(component.userDropdownOpen()).toBeFalse();
    expect(fixture.nativeElement.querySelector('.user-dropdown-menu')).toBeFalsy();

    // Click profile button to open
    const userBtn = fixture.nativeElement.querySelector('.user-profile-btn') as HTMLElement;
    userBtn.click();
    fixture.detectChanges();

    expect(component.userDropdownOpen()).toBeTrue();
    const menu = fixture.nativeElement.querySelector('.user-dropdown-menu');
    expect(menu).toBeTruthy();
    expect(menu?.textContent).toContain('Rajesh Sharma');
    expect(menu?.textContent).toContain('My Bookings');
    expect(menu?.textContent).toContain('Sign Out');

    // Click outside closes menu
    component.onContainerClick();
    fixture.detectChanges();
    expect(component.userDropdownOpen()).toBeFalse();
  });

  it('changing island in dropdown updates IslandContextService', () => {
    const select = fixture.nativeElement.querySelector('.island-select') as HTMLSelectElement;
    select.value = '2';
    select.dispatchEvent(new Event('change'));

    expect(mockIslandContext.setSelectedIsland).toHaveBeenCalledWith(2);
  });

  it('mobile bottom navigation is present and includes all 4 core services and account link', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    const bottomNav = compiled.querySelector('.mobile-bottom-nav');
    expect(bottomNav).toBeTruthy();

    const labels = Array.from(bottomNav!.querySelectorAll('.b-label')).map(el => el.textContent?.trim());
    expect(labels).toContain('Home');
    expect(labels).toContain('Rentals');
    expect(labels).toContain('Cabs');
    expect(labels).toContain('Guides');
    expect(labels).toContain('Sign In');
  });
});

