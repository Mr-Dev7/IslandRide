import { ComponentFixture, TestBed, fakeAsync, tick } from '@angular/core/testing';
import { LoginComponent } from './login.component';
import { AuthService } from '../../../core/services/auth.service';
import { GoogleAuthService } from '../../../core/services/google-auth.service';
import { BookingStateService } from '../../../core/services/booking-state.service';
import { ActivatedRoute, Router } from '@angular/router';
import { of, throwError } from 'rxjs';

describe('LoginComponent', () => {
  let component: LoginComponent;
  let fixture: ComponentFixture<LoginComponent>;
  let authServiceSpy: jasmine.SpyObj<AuthService>;
  let googleAuthServiceSpy: jasmine.SpyObj<GoogleAuthService>;
  let bookingStateServiceSpy: jasmine.SpyObj<BookingStateService>;
  let routerSpy: jasmine.SpyObj<Router>;

  beforeEach(async () => {
    authServiceSpy = jasmine.createSpyObj('AuthService', ['sendOtp', 'verifyOtp', 'login', 'loginWithGoogle', 'logout']);
    googleAuthServiceSpy = jasmine.createSpyObj('GoogleAuthService', ['isConfigured', 'renderButton', 'promptOneTap'], {
      googleCredential$: of(null),
    });
    bookingStateServiceSpy = jasmine.createSpyObj('BookingStateService', [
      'savePendingBooking',
      'getPendingBooking',
      'clearPendingBooking',
      'hasPendingBooking',
    ]);
    routerSpy = jasmine.createSpyObj('Router', ['navigate', 'navigateByUrl']);

    bookingStateServiceSpy.hasPendingBooking.and.returnValue(false);
    bookingStateServiceSpy.getPendingBooking.and.returnValue(null);

    await TestBed.configureTestingModule({
      imports: [LoginComponent],
      providers: [
        { provide: AuthService, useValue: authServiceSpy },
        { provide: GoogleAuthService, useValue: googleAuthServiceSpy },
        { provide: BookingStateService, useValue: bookingStateServiceSpy },
        { provide: Router, useValue: routerSpy },
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: {
              queryParams: {},
            },
          },
        },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(LoginComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should initialize with TOURIST mode and OTP tab by default', () => {
    expect(component.activeMode()).toBe('TOURIST');
    expect(component.loginMethod()).toBe('OTP');
  });

  it('should switch between portal modes and login method tabs', () => {
    component.selectMode('PARTNER');
    expect(component.activeMode()).toBe('PARTNER');

    component.setMethod('PASSWORD');
    expect(component.loginMethod()).toBe('PASSWORD');

    component.setMethod('GOOGLE');
    expect(component.loginMethod()).toBe('GOOGLE');
  });

  it('should send mobile OTP and start cooldown countdown', fakeAsync(() => {
    component.mobileInput = '9876543210';
    authServiceSpy.sendOtp.and.returnValue(of({
      message: 'OTP sent',
      cooldownSeconds: 60,
      expiresInSeconds: 300,
      devOtp: '123456',
    }));

    component.sendMobileOtp();
    tick();

    expect(authServiceSpy.sendOtp).toHaveBeenCalledWith('9876543210', '+91');
    expect(component.otpSent()).toBeTrue();
    expect(component.devSimulatedOtp()).toBe('123456');
    expect(component.cooldownCountdown()).toBe(60);

    // Auto-fill dev OTP
    component.autoFillDevOtp();
    expect(component.otpCode).toBe('123456');

    // Cooldown ticks down
    tick(1000);
    expect(component.cooldownCountdown()).toBe(59);
  }));

  it('should verify OTP and redirect back to in-flight pending booking', fakeAsync(() => {
    component.mobileInput = '9876543210';
    component.otpCode = '123456';
    component.otpSent.set(true);

    bookingStateServiceSpy.getPendingBooking.and.returnValue({
      serviceType: 'CAB',
      returnUrl: '/cabs',
    });

    authServiceSpy.verifyOtp.and.returnValue(of({
      accessToken: 'jwt_mock_token',
      tokenType: 'Bearer',
      expiresIn: 900,
      user: {
        publicId: 'usr_mock',
        email: 'phone.9876543210@tourist.islandride.in',
        firstName: 'Island',
        lastName: 'Traveler',
        status: 'ACTIVE',
        roles: ['ROLE_TOURIST'],
      },
    }));

    component.verifyMobileOtp();
    tick();

    expect(authServiceSpy.verifyOtp).toHaveBeenCalled();
    expect(routerSpy.navigateByUrl).toHaveBeenCalledWith('/cabs');
  }));

  it('should authenticate with Email or Mobile + Password', fakeAsync(() => {
    component.setMethod('PASSWORD');
    component.loginForm.setValue({
      identifier: '9811122334',
      password: 'IslandRide@2026',
    });

    authServiceSpy.login.and.returnValue(of({
      accessToken: 'jwt_mock_token',
      tokenType: 'Bearer',
      expiresIn: 900,
      user: {
        publicId: 'usr_mock',
        email: 'tourist@islandride.in',
        firstName: 'Arjun',
        lastName: 'Mehta',
        status: 'ACTIVE',
        roles: ['ROLE_TOURIST'],
      },
    }));

    component.onSubmitPassword();
    tick();

    expect(authServiceSpy.login).toHaveBeenCalledWith({
      email: '9811122334',
      password: 'IslandRide@2026',
      loginMode: 'TOURIST',
    });
    expect(routerSpy.navigate).toHaveBeenCalledWith(['/tourist']);
  }));

  it('should toggle password visibility', () => {
    expect(component.showPassword()).toBeFalse();
    component.togglePasswordVisibility();
    expect(component.showPassword()).toBeTrue();
    component.togglePasswordVisibility();
    expect(component.showPassword()).toBeFalse();
  });
});

