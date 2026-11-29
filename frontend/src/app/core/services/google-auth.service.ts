import { Injectable, signal } from '@angular/core';
import { Observable, Subject } from 'rxjs';
import { environment } from '../../../environments/environment';

declare const google: any;

export interface GoogleCredentialResponse {
  credential: string; // The ID token (JWT)
  select_by?: string;
}

@Injectable({
  providedIn: 'root'
})
export class GoogleAuthService {
  private scriptLoaded = false;
  private readonly credentialSubject = new Subject<GoogleCredentialResponse>();
  readonly googleCredential$ = this.credentialSubject.asObservable();
  readonly isConfigured = signal<boolean>(!!environment.googleClientId && environment.googleClientId.trim().length > 0);

  /**
   * Dynamically loads the official Google Identity Services (GSI) library.
   */
  loadGoogleScript(): Promise<boolean> {
    if (typeof window === 'undefined') {
      return Promise.resolve(false);
    }

    if ((window as any).google?.accounts?.id) {
      this.scriptLoaded = true;
      return Promise.resolve(true);
    }

    return new Promise((resolve) => {
      const existing = document.getElementById('google-gsi-script');
      if (existing) {
        existing.addEventListener('load', () => {
          this.scriptLoaded = true;
          resolve(true);
        });
        existing.addEventListener('error', () => resolve(false));
        return;
      }

      const script = document.createElement('script');
      script.id = 'google-gsi-script';
      script.src = 'https://accounts.google.com/gsi/client';
      script.async = true;
      script.defer = true;
      script.onload = () => {
        this.scriptLoaded = true;
        resolve(true);
      };
      script.onerror = () => {
        this.scriptLoaded = false;
        resolve(false);
      };
      document.head.appendChild(script);
    });
  }

  /**
   * Initializes Google Identity Services and renders the official button in the given DOM container.
   */
  async renderButton(container: HTMLElement, options?: { theme?: string; size?: string; text?: string; width?: number }): Promise<boolean> {
    const clientId = environment.googleClientId?.trim();
    if (!clientId) {
      this.isConfigured.set(false);
      return false;
    }

    const loaded = await this.loadGoogleScript();
    if (!loaded || !(window as any).google?.accounts?.id) {
      return false;
    }

    try {
      google.accounts.id.initialize({
        client_id: clientId,
        callback: (response: GoogleCredentialResponse) => {
          if (response && response.credential) {
            this.credentialSubject.next(response);
          }
        },
        auto_select: false,
        cancel_on_tap_outside: true,
      });

      google.accounts.id.renderButton(container, {
        theme: options?.theme || 'outline',
        size: options?.size || 'large',
        text: options?.text || 'continue_with',
        shape: 'rectangular',
        logo_alignment: 'left',
        width: options?.width || 320,
      });

      return true;
    } catch (err) {
      console.warn('Failed to render Google Sign-In button:', err);
      return false;
    }
  }

  /**
   * Prompts the Google One-Tap account chooser if supported.
   */
  promptOneTap(): void {
    if ((window as any).google?.accounts?.id) {
      google.accounts.id.prompt();
    }
  }
}

