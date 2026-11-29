import { Routes } from '@angular/router';
import { PublicLayoutComponent } from './layouts/public-layout/public-layout.component';
import { TouristLayoutComponent } from './layouts/tourist-layout/tourist-layout.component';
import { PartnerLayoutComponent } from './layouts/partner-layout/partner-layout.component';
import { AdminLayoutComponent } from './layouts/admin-layout/admin-layout.component';
import { authGuard } from './core/guards/auth.guard';
import { roleGuard } from './core/guards/role.guard';

export const routes: Routes = [
  // Public Portal Layout
  {
    path: '',
    component: PublicLayoutComponent,
    children: [
      {
        path: '',
        loadComponent: () => import('./features/home/home.component').then((m) => m.HomeComponent),
      },
      {
        path: 'shops',
        loadComponent: () =>
          import('./features/shops/shop-directory.component').then((m) => m.ShopDirectoryComponent),
      },
      {
        path: 'shops/:shopPublicId',
        loadComponent: () =>
          import('./features/shops/shop-profile.component').then((m) => m.ShopProfileComponent),
      },
      {
        path: 'become-a-partner',
        loadComponent: () =>
          import('./features/partner/become-partner.component').then((m) => m.BecomePartnerComponent),
      },
      {
        path: 'cabs',
        loadComponent: () =>
          import('./features/cabs/cab-catalog.component').then((m) => m.CabCatalogComponent),
      },
      {
        path: 'buses',
        redirectTo: 'cabs',
        pathMatch: 'full',
      },
      {
        path: 'guides',
        loadComponent: () =>
          import('./features/services/service-landing.component').then((m) => m.ServiceLandingComponent),
      },
      {
        path: 'events',
        loadComponent: () =>
          import('./features/services/service-landing.component').then((m) => m.ServiceLandingComponent),
      },
      {
        path: 'rentals/search',
        loadComponent: () =>
          import('./features/catalog/rental-search.component').then((m) => m.RentalSearchComponent),
      },
      {
        path: 'rentals',
        redirectTo: 'rentals/search',
        pathMatch: 'full',
      },
      {
        path: 'search',
        loadComponent: () =>
          import('./features/catalog/rental-search.component').then((m) => m.RentalSearchComponent),
      },
      {
        path: 'vehicles',
        loadComponent: () =>
          import('./features/catalog/vehicle-catalog.component').then((m) => m.VehicleCatalogComponent),
      },
      {
        path: 'vehicles/:publicId',
        loadComponent: () =>
          import('./features/catalog/vehicle-detail.component').then((m) => m.VehicleDetailComponent),
      },
      {
        path: 'auth/login',
        loadComponent: () => import('./features/auth/login/login.component').then((m) => m.LoginComponent),
      },
      {
        path: 'auth/register',
        loadComponent: () => import('./features/auth/register/register.component').then((m) => m.RegisterComponent),
      },
      {
        path: 'auth/forgot-password',
        loadComponent: () =>
          import('./features/auth/forgot-password/forgot-password.component').then(
            (m) => m.ForgotPasswordComponent
          ),
      },
      {
        path: 'auth/reset-password',
        loadComponent: () =>
          import('./features/auth/reset-password/reset-password.component').then(
            (m) => m.ResetPasswordComponent
          ),
      },
      {
        path: 'auth/access-denied',
        loadComponent: () =>
          import('./features/auth/access-denied/access-denied.component').then((m) => m.AccessDeniedComponent),
      },
      {
        path: 'partner/register',
        loadComponent: () =>
          import('./features/partner/register/partner-register.component').then(
            (m) => m.PartnerRegisterComponent
          ),
      },
      {
        path: 'partner/application-status',
        loadComponent: () =>
          import('./features/partner/partner-application-status.component').then(
            (m) => m.PartnerApplicationStatusComponent
          ),
      },
    ],
  },

  // Dedicated Admin Console Entry Point (https://admin.islandride.in)
  {
    path: 'admin/login',
    loadComponent: () =>
      import('./features/admin-management/admin-login.component').then((m) => m.AdminLoginComponent),
  },

  // Tourist Dashboard Layout (Protected)
  {
    path: 'tourist',
    component: TouristLayoutComponent,
    canActivate: [authGuard, roleGuard],
    data: { roles: ['ROLE_TOURIST'] },
    children: [
      {
        path: '',
        redirectTo: 'bookings',
        pathMatch: 'full',
      },
      {
        path: 'bookings',
        loadComponent: () =>
          import('./features/tourist/bookings/tourist-bookings.component').then(
            (m) => m.TouristBookingsComponent
          ),
      },
      {
        path: 'bookings/:publicId',
        loadComponent: () =>
          import('./features/tourist/bookings/tourist-booking-detail.component').then(
            (m) => m.TouristBookingDetailComponent
          ),
      },
      {
        path: 'checkout/:holdPublicId',
        loadComponent: () =>
          import('./features/tourist/checkout/tourist-checkout.component').then(
            (m) => m.TouristCheckoutComponent
          ),
      },
      {
        path: 'notifications',
        loadComponent: () =>
          import('./features/tourist/notifications/tourist-notifications.component').then(
            (m) => m.TouristNotificationsComponent
          ),
      },
    ],
  },

  // Partner Console Layout (Protected)
  {
    path: 'partner',
    component: PartnerLayoutComponent,
    canActivate: [authGuard, roleGuard],
    data: { roles: ['ROLE_PARTNER_OWNER', 'ROLE_PARTNER_MANAGER', 'ROLE_PARTNER_STAFF'] },
    children: [
      {
        path: '',
        loadComponent: () =>
          import('./features/partner-dashboard/partner-dashboard.component').then(
            (m) => m.PartnerDashboardComponent
          ),
      },
      {
        path: 'fleet',
        loadComponent: () =>
          import('./features/partner-fleet/partner-fleet-list.component').then(
            (m) => m.PartnerFleetListComponent
          ),
      },
      {
        path: 'fleet/new',
        canActivate: [roleGuard],
        data: { roles: ['ROLE_PARTNER_OWNER', 'ROLE_PARTNER_MANAGER'] },
        loadComponent: () =>
          import('./features/partner-fleet/partner-vehicle-form.component').then(
            (m) => m.PartnerVehicleFormComponent
          ),
      },
      {
        path: 'fleet/:publicId/edit',
        canActivate: [roleGuard],
        data: { roles: ['ROLE_PARTNER_OWNER', 'ROLE_PARTNER_MANAGER'] },
        loadComponent: () =>
          import('./features/partner-fleet/partner-vehicle-form.component').then(
            (m) => m.PartnerVehicleFormComponent
          ),
      },
      {
        path: 'fleet/:publicId',
        loadComponent: () =>
          import('./features/partner-fleet/partner-vehicle-manage.component').then(
            (m) => m.PartnerVehicleManageComponent
          ),
      },
      {
        path: 'calendar',
        loadComponent: () =>
          import('./features/partner-fleet/partner-calendar-hubs.component').then(
            (m) => m.PartnerCalendarHubsComponent
          ),
      },
      {
        path: 'bookings',
        loadComponent: () =>
          import('./features/partner-fleet/partner-bookings-list.component').then(
            (m) => m.PartnerBookingsListComponent
          ),
      },
      {
        path: 'bookings/:publicId',
        loadComponent: () =>
          import('./features/partner-fleet/partner-booking-detail.component').then(
            (m) => m.PartnerBookingDetailComponent
          ),
      },
      {
        path: 'financials',
        canActivate: [roleGuard],
        data: { roles: ['ROLE_PARTNER_OWNER', 'ROLE_PARTNER_MANAGER'] },
        loadComponent: () =>
          import('./features/partner-fleet/partner-financials.component').then(
            (m) => m.PartnerFinancialsComponent
          ),
      },
      {
        path: 'profile',
        loadComponent: () =>
          import('./features/partner/profile/partner-profile.component').then(
            (m) => m.PartnerProfileComponent
          ),
      },
      {
        path: 'extensions',
        loadComponent: () =>
          import('./features/partner-fleet/partner-extensions.component').then(
            (m) => m.PartnerExtensionsComponent
          ),
      },
      {
        path: 'cabs',
        canActivate: [roleGuard],
        data: { roles: ['ROLE_PARTNER_OWNER', 'ROLE_PARTNER_MANAGER', 'ROLE_PARTNER_STAFF'] },
        loadComponent: () =>
          import('./features/partner-fleet/partner-cab-fleet.component').then(
            (m) => m.PartnerCabFleetComponent
          ),
      },
      {
        path: 'notifications',
        loadComponent: () =>
          import('./features/partner/notifications/partner-notifications.component').then(
            (m) => m.PartnerNotificationsComponent
          ),
      },
    ],
  },

  // Admin Governance Layout (Protected)
  {
    path: 'admin',
    component: AdminLayoutComponent,
    canActivate: [authGuard, roleGuard],
    data: {
      roles: ['ROLE_SUPER_ADMIN', 'ROLE_OPERATIONS_ADMIN', 'ROLE_FINANCE_ADMIN', 'ROLE_SUPPORT_AGENT'],
    },
    children: [
      {
        path: '',
        loadComponent: () =>
          import('./features/admin-dashboard/admin-dashboard.component').then(
            (m) => m.AdminDashboardComponent
          ),
      },
      {
        path: 'fleet',
        canActivate: [roleGuard],
        data: { roles: ['ROLE_SUPER_ADMIN', 'ROLE_OPERATIONS_ADMIN'] },
        loadComponent: () =>
          import('./features/admin-fleet/admin-moderation-queue.component').then(
            (m) => m.AdminModerationQueueComponent
          ),
      },
      {
        path: 'fleet/:publicId',
        canActivate: [roleGuard],
        data: { roles: ['ROLE_SUPER_ADMIN', 'ROLE_OPERATIONS_ADMIN'] },
        loadComponent: () =>
          import('./features/admin-fleet/admin-vehicle-review.component').then(
            (m) => m.AdminVehicleReviewComponent
          ),
      },
      {
        path: 'catalog-config',
        canActivate: [roleGuard],
        data: { roles: ['ROLE_SUPER_ADMIN', 'ROLE_OPERATIONS_ADMIN'] },
        loadComponent: () =>
          import('./features/admin-fleet/admin-catalog-config.component').then(
            (m) => m.AdminCatalogConfigComponent
          ),
      },
      {
        path: 'bookings',
        canActivate: [roleGuard],
        data: { roles: ['ROLE_SUPER_ADMIN', 'ROLE_OPERATIONS_ADMIN', 'ROLE_SUPPORT_AGENT'] },
        loadComponent: () =>
          import('./features/admin-fleet/admin-bookings.component').then(
            (m) => m.AdminBookingsComponent
          ),
      },
      {
        path: 'finance',
        canActivate: [roleGuard],
        data: { roles: ['ROLE_SUPER_ADMIN', 'ROLE_FINANCE_ADMIN'] },
        loadComponent: () =>
          import('./features/admin-fleet/admin-finance.component').then(
            (m) => m.AdminFinanceComponent
          ),
      },
      {
        path: 'customers',
        canActivate: [roleGuard],
        data: { roles: ['ROLE_SUPER_ADMIN', 'ROLE_OPERATIONS_ADMIN', 'ROLE_SUPPORT_AGENT'] },
        loadComponent: () =>
          import('./features/admin-management/admin-customers.component').then(
            (m) => m.AdminCustomersComponent
          ),
      },
      {
        path: 'partners',
        canActivate: [roleGuard],
        data: { roles: ['ROLE_SUPER_ADMIN', 'ROLE_OPERATIONS_ADMIN'] },
        loadComponent: () =>
          import('./features/admin-management/admin-partners.component').then(
            (m) => m.AdminPartnersComponent
          ),
      },
      {
        path: 'commissions',
        canActivate: [roleGuard],
        data: { roles: ['ROLE_SUPER_ADMIN', 'ROLE_FINANCE_ADMIN'] },
        loadComponent: () =>
          import('./features/admin-management/admin-commissions.component').then(
            (m) => m.AdminCommissionsComponent
          ),
      },
      {
        path: 'support',
        canActivate: [roleGuard],
        data: { roles: ['ROLE_SUPER_ADMIN', 'ROLE_OPERATIONS_ADMIN', 'ROLE_SUPPORT_AGENT'] },
        loadComponent: () =>
          import('./features/admin-management/admin-support.component').then(
            (m) => m.AdminSupportComponent
          ),
      },
      {
        path: 'settings',
        canActivate: [roleGuard],
        data: { roles: ['ROLE_SUPER_ADMIN', 'ROLE_OPERATIONS_ADMIN'] },
        loadComponent: () =>
          import('./features/admin-management/admin-settings.component').then(
            (m) => m.AdminSettingsComponent
          ),
      },
      {
        path: 'audit-logs',
        canActivate: [roleGuard],
        data: { roles: ['ROLE_SUPER_ADMIN', 'ROLE_OPERATIONS_ADMIN', 'ROLE_FINANCE_ADMIN'] },
        loadComponent: () =>
          import('./features/admin-management/admin-audit.component').then(
            (m) => m.AdminAuditComponent
          ),
      },
      {
        path: 'subadmins',
        canActivate: [roleGuard],
        data: { roles: ['ROLE_SUPER_ADMIN'] },
        loadComponent: () =>
          import('./features/admin-management/admin-subadmins.component').then(
            (m) => m.AdminSubadminsComponent
          ),
      },
      {
        path: 'verification',
        canActivate: [roleGuard],
        data: { roles: ['ROLE_SUPER_ADMIN', 'ROLE_OPERATIONS_ADMIN'] },
        loadComponent: () =>
          import('./features/admin-management/admin-verification.component').then(
            (m) => m.AdminVerificationComponent
          ),
      },
      {
        path: 'registration-forms',
        canActivate: [roleGuard],
        data: { roles: ['ROLE_SUPER_ADMIN', 'ROLE_OPERATIONS_ADMIN'] },
        loadComponent: () =>
          import('./features/admin-management/admin-form-builder.component').then(
            (m) => m.AdminFormBuilderComponent
          ),
      },
    ],
  },

  // Catch-all Redirect
  {
    path: '**',
    redirectTo: '',
  },
];
