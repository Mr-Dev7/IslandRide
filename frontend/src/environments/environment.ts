export const environment = {
  production: false,
  apiBaseUrl: 'http://localhost:8080/api/v1',
  appName: 'IslandRide (Local Development)',
  googleClientId: (typeof window !== 'undefined' && (window as any).__ENV?.GOOGLE_CLIENT_ID) || ''
};

