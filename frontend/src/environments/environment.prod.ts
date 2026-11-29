export const environment = {
  production: true,
  apiBaseUrl: '/api/v1',
  appName: 'IslandRide',
  googleClientId: (typeof window !== 'undefined' && (window as any).__ENV?.GOOGLE_CLIENT_ID) || ''
};

