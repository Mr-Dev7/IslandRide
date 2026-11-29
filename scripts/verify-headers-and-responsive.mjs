import http from 'http';
import fs from 'fs';
import path from 'path';
import { spawn } from 'child_process';

const chromePath = "C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe";
const tempUserDataDir = path.join(process.env.TEMP || 'C:\\Temp', 'chrome_header_verifier_' + Date.now());
const screenshotsDir = path.resolve('docs/screenshots');
const distDir = path.resolve('frontend/dist/islandride-frontend/browser');

if (!fs.existsSync(screenshotsDir)) {
  fs.mkdirSync(screenshotsDir, { recursive: true });
}

console.log('=== IslandRide Post-Login Header & Responsive Layout Verifier ===');

// 1. In-Memory Session State for Mock API
let currentAuthUser = null;

const mockIslands = [
  { id: 1, name: 'South Andaman', displayAlias: 'Sri Vijaya Puram (Port Blair)', code: 'PORT_BLAIR', description: 'Capital hub', displayOrder: 1, active: true },
  { id: 2, name: 'Swaraj Dweep', displayAlias: 'Havelock Island', code: 'HAVELOCK', description: 'Beaches & watersports', displayOrder: 2, active: true },
  { id: 3, name: 'Shaheed Dweep', displayAlias: 'Neil Island', code: 'NEIL', description: 'Serene coral beaches', displayOrder: 3, active: true },
  { id: 4, name: 'Middle Andaman', displayAlias: 'Baratang & Rangat', code: 'MIDDLE_ANDAMAN', description: 'Mangroves & ATR corridor', displayOrder: 4, active: true },
  { id: 5, name: 'North Andaman', displayAlias: 'Diglipur', code: 'DIGLIPUR', description: 'Twin islands & peaks', displayOrder: 5, active: true }
];

const mimeTypes = {
  '.html': 'text/html',
  '.js': 'application/javascript',
  '.css': 'text/css',
  '.json': 'application/json',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.svg': 'image/svg+xml',
  '.ico': 'image/x-icon',
  '.woff2': 'font/woff2',
  '.woff': 'font/woff'
};

// 2. Start HTTP Server on port 4200 serving distDir + mock API
const server = http.createServer((req, res) => {
  const urlPath = req.url.split('?')[0];

  // API Mocks
  if (urlPath === '/api/v1/locations/islands') {
    res.writeHead(200, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify(mockIslands));
    return;
  }

  if (urlPath === '/api/v1/auth/refresh') {
    if (currentAuthUser) {
      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({
        accessToken: 'mock_jwt_token_header_test',
        tokenType: 'Bearer',
        expiresIn: 900000,
        user: currentAuthUser
      }));
    } else {
      res.writeHead(401, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({ error: 'Unauthorized' }));
    }
    return;
  }

  if (urlPath === '/api/v1/auth/login' && req.method === 'POST') {
    let body = '';
    req.on('data', chunk => body += chunk);
    req.on('end', () => {
      let email = 'tourist@islandride.in';
      try {
        const parsed = JSON.parse(body);
        if (parsed.email) email = parsed.email;
      } catch {}

      if (email.includes('partner')) {
        currentAuthUser = {
          publicId: 'usr_partner_001',
          email: email,
          firstName: 'Vikram',
          lastName: 'Singhania',
          status: 'ACTIVE',
          roles: ['ROLE_PARTNER_OWNER'],
          businessId: 101,
          partnerVerificationStatus: 'APPROVED'
        };
      } else if (email.includes('admin')) {
        currentAuthUser = {
          publicId: 'usr_admin_001',
          email: email,
          firstName: 'Ananya',
          lastName: 'Deshmukh',
          status: 'ACTIVE',
          roles: ['ROLE_SUPER_ADMIN']
        };
      } else {
        currentAuthUser = {
          publicId: 'usr_tourist_001',
          email: email,
          firstName: 'Rajesh',
          lastName: 'Sharma',
          phone: '+91 9876543210',
          status: 'ACTIVE',
          roles: ['ROLE_TOURIST']
        };
      }

      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({
        accessToken: 'mock_jwt_token_' + Date.now(),
        tokenType: 'Bearer',
        expiresIn: 900000,
        user: currentAuthUser
      }));
    });
    return;
  }

  if (urlPath === '/api/v1/auth/logout') {
    currentAuthUser = null;
    res.writeHead(200, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify({ message: 'Logged out successfully' }));
    return;
  }

  if (urlPath.includes('/notifications/unread-count') || urlPath.includes('/unread-count')) {
    res.writeHead(200, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify({ unreadCount: 2 }));
    return;
  }

  if (urlPath.startsWith('/api/')) {
    res.writeHead(200, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify([]));
    return;
  }

  // Static File Serving with Angular index.html fallback
  let filePath = path.join(distDir, urlPath);
  if (!fs.existsSync(filePath) || fs.statSync(filePath).isDirectory()) {
    filePath = path.join(distDir, 'index.html');
  }

  const ext = path.extname(filePath).toLowerCase();
  const contentType = mimeTypes[ext] || 'application/octet-stream';

  try {
    const content = fs.readFileSync(filePath);
    res.writeHead(200, { 'Content-Type': contentType });
    res.end(content);
  } catch (err) {
    res.writeHead(404, { 'Content-Type': 'text/plain' });
    res.end('Not Found');
  }
});

server.listen(4200, '127.0.0.1', async () => {
  console.log('Static distribution server listening on http://127.0.0.1:4200');

  // Launch Chrome with remote debugging
  console.log('Launching Headless Chrome for visual audit...');
  const chrome = spawn(chromePath, [
    '--headless=new',
    '--remote-debugging-port=9222',
    `--user-data-dir=${tempUserDataDir}`,
    '--disable-gpu',
    '--no-first-run',
    '--window-size=1920,1080',
    'about:blank'
  ]);

  await new Promise(r => setTimeout(r, 2200));

  let ws;
  let messageId = 1;
  const callbacks = new Map();

  function send(method, params = {}) {
    return new Promise((resolve, reject) => {
      const id = messageId++;
      callbacks.set(id, { resolve, reject });
      ws.send(JSON.stringify({ id, method, params }));
    });
  }

  try {
    const versionRes = await fetch('http://127.0.0.1:9222/json/version');
    const versionData = await versionRes.json();
    console.log(`Connected to Chrome version: ${versionData.Browser}`);

    const newTargetRes = await fetch('http://127.0.0.1:9222/json/new?about:blank', { method: 'PUT' });
    const targetData = await newTargetRes.json();
    ws = new WebSocket(targetData.webSocketDebuggerUrl);

    await new Promise((resolve, reject) => {
      ws.onopen = resolve;
      ws.onerror = reject;
    });

    ws.onmessage = (event) => {
      const msg = JSON.parse(event.data);
      if (msg.id && callbacks.has(msg.id)) {
        const { resolve, reject } = callbacks.get(msg.id);
        callbacks.delete(msg.id);
        if (msg.error) reject(new Error(msg.error.message));
        else resolve(msg.result);
      }
    };

    await send('Page.enable');
    await send('Runtime.enable');
    await send('DOM.enable');

    async function setViewport(width, height, isMobile = false) {
      await send('Emulation.setDeviceMetricsOverride', {
        width,
        height,
        deviceScaleFactor: 1,
        mobile: isMobile
      });
    }

    async function navigate(url, waitMs = 1500) {
      await send('Page.navigate', { url });
      await new Promise(r => setTimeout(r, waitMs));
    }

    async function captureScreenshot(filename) {
      const res = await send('Page.captureScreenshot', { format: 'png' });
      const buffer = Buffer.from(res.data, 'base64');
      const outPath = path.join(screenshotsDir, filename);
      fs.writeFileSync(outPath, buffer);
      console.log(`  -> Captured: ${filename} (${Math.round(buffer.length / 1024)} KB)`);
      return outPath;
    }

    async function evaluate(expression) {
      const res = await send('Runtime.evaluate', {
        expression,
        returnByValue: true,
        awaitPromise: true
      });
      if (res.exceptionDetails) {
        throw new Error(res.exceptionDetails.exception?.description || 'Evaluation error');
      }
      return res.result?.value;
    }

    const testResults = {
      timestamp: new Date().toISOString(),
      viewportAudits: [],
      screenshots: [],
      roleVerifications: []
    };

    // =========================================================================
    // AUDIT 1: Unauthenticated Public Header Across Viewports
    // =========================================================================
    console.log('\n--- 1. Testing Customer Header (Unauthenticated State) ---');
    currentAuthUser = null;

    const auditViewports = [
      { w: 1920, h: 1080, name: '1920px (Desktop Full HD)' },
      { w: 1551, h: 900,  name: '1551px (Wide Desktop)' },
      { w: 1440, h: 900,  name: '1440px (Standard Desktop)' },
      { w: 1280, h: 800,  name: '1280px (Compact Desktop)' },
      { w: 1024, h: 768,  name: '1024px (Tablet Landscape / Laptop)' },
      { w: 768,  h: 1024, name: '768px (Tablet Portrait)' },
      { w: 430,  h: 932,  name: '430px (iPhone 14 Pro Max)' },
      { w: 414,  h: 896,  name: '414px (iPhone XR / Plus)' },
      { w: 390,  h: 844,  name: '390px (iPhone 13 / 14)' },
      { w: 375,  h: 667,  name: '375px (iPhone SE / Standard)' },
      { w: 360,  h: 800,  name: '360px (Android Common)' },
      { w: 320,  h: 568,  name: '320px (Small Mobile)' },
    ];

    for (const vp of auditViewports) {
      await setViewport(vp.w, vp.h, vp.w < 768);
      await navigate('http://127.0.0.1:4200/', 1000);

      const hasOverflow = await evaluate('document.documentElement.scrollWidth > window.innerWidth');
      const headerVisible = await evaluate('!!document.querySelector(".public-header")');
      const signInBtn = await evaluate('!!document.querySelector(".btn-signin, .mobile-signin-btn")');
      const signOutBtn = await evaluate('!!document.querySelector(".btn-logout, .signout-item")');

      testResults.viewportAudits.push({
        state: 'Unauthenticated',
        viewport: vp.name,
        width: vp.w,
        hasHorizontalOverflow: hasOverflow,
        headerVisible,
        hasSignInBtn: signInBtn,
        hasSignOutBtn: signOutBtn
      });

      console.log(`  [${vp.w}px] Overflow: ${hasOverflow ? 'FAIL (OVERFLOW)' : 'PASS (Clean)'} | SignIn: ${signInBtn} | SignOut: ${signOutBtn}`);

      if ([1920, 1440, 1280, 1024, 768, 375].includes(vp.w)) {
        const fn = `header-unauth-${vp.w}px.png`;
        await captureScreenshot(fn);
        testResults.screenshots.push(fn);
      }
    }

    // =========================================================================
    // AUDIT 2: Authenticated Tourist Header & Account Dropdown
    // =========================================================================
    console.log('\n--- 2. Testing Customer Header (Authenticated Tourist) ---');
    currentAuthUser = {
      publicId: 'usr_tourist_001',
      email: 'rajesh.sharma@islandride.in',
      firstName: 'Rajesh',
      lastName: 'Sharma',
      phone: '+91 9876543210',
      status: 'ACTIVE',
      roles: ['ROLE_TOURIST']
    };

    // 2.1 Desktop 1440px
    await setViewport(1440, 900, false);
    await navigate('http://127.0.0.1:4200/', 1200);

    const touristName = await evaluate('document.querySelector(".user-name-text")?.textContent?.trim()');
    const hasBookingsLink = await evaluate('!!document.querySelector(".nav-bookings")');
    const hasSignInWhenAuth = await evaluate('!!document.querySelector(".btn-signin")');

    console.log(`  Desktop 1440px: Name: '${touristName}' | Tourist Bookings link: ${hasBookingsLink} | SignIn shown: ${hasSignInWhenAuth}`);
    await captureScreenshot('header-auth-tourist-1440px.png');
    testResults.screenshots.push('header-auth-tourist-1440px.png');

    // 2.2 Click to open User Profile Dropdown Menu
    console.log('  Testing User Profile Dropdown menu interaction...');
    await evaluate('document.querySelector(".user-profile-btn")?.click()');
    await new Promise(r => setTimeout(r, 400));
    const dropdownVisible = await evaluate('!!document.querySelector(".user-dropdown-menu")');
    const dropdownRole = await evaluate('document.querySelector(".dropdown-user-role")?.textContent?.trim()');
    console.log(`  Dropdown Open: ${dropdownVisible} | Role Badge: '${dropdownRole}'`);
    await captureScreenshot('header-auth-tourist-dropdown-open.png');
    testResults.screenshots.push('header-auth-tourist-dropdown-open.png');

    // Close dropdown
    await evaluate('document.querySelector(".public-layout-container")?.click()');
    await new Promise(r => setTimeout(r, 300));

    // 2.3 Compact Desktop 1240px and 1024px
    for (const w of [1280, 1024]) {
      await setViewport(w, 800, false);
      await navigate('http://127.0.0.1:4200/', 1000);
      const ov = await evaluate('document.documentElement.scrollWidth > window.innerWidth');
      console.log(`  [${w}px Auth] Overflow: ${ov ? 'FAIL' : 'PASS'}`);
      const fn = `header-auth-tourist-${w}px.png`;
      await captureScreenshot(fn);
      testResults.screenshots.push(fn);
    }

    // 2.4 Mobile 375px & Drawer
    await setViewport(375, 667, true);
    await navigate('http://127.0.0.1:4200/', 1000);
    await captureScreenshot('header-auth-tourist-mobile-375px.png');
    testResults.screenshots.push('header-auth-tourist-mobile-375px.png');

    // Open Mobile Drawer
    await evaluate('document.querySelector(".mobile-hamburger")?.click()');
    await new Promise(r => setTimeout(r, 400));
    const drawerOpen = await evaluate('!!document.querySelector(".mobile-drawer")');
    console.log(`  Mobile Drawer Open: ${drawerOpen}`);
    await captureScreenshot('header-auth-tourist-mobile-drawer-open.png');
    testResults.screenshots.push('header-auth-tourist-mobile-drawer-open.png');

    // =========================================================================
    // AUDIT 3: Tourist Portal (/tourist/bookings)
    // =========================================================================
    console.log('\n--- 3. Testing Tourist Portal Header (/tourist/bookings) ---');
    await setViewport(1440, 900, false);
    await navigate('http://127.0.0.1:4200/tourist/bookings', 1200);
    const touristPortalHeader = await evaluate('!!document.querySelector(".tourist-header")');
    console.log(`  Tourist Portal Header: ${touristPortalHeader}`);
    await captureScreenshot('header-tourist-portal-1440px.png');
    testResults.screenshots.push('header-tourist-portal-1440px.png');

    // =========================================================================
    // AUDIT 4: Partner Portal Header & Dashboard
    // =========================================================================
    console.log('\n--- 4. Testing Partner Portal Header & Dashboard ---');
    currentAuthUser = {
      publicId: 'usr_partner_001',
      email: 'rental.partner@islandride.in',
      firstName: 'Vikram',
      lastName: 'Singhania',
      status: 'ACTIVE',
      roles: ['ROLE_PARTNER_OWNER'],
      businessId: 101,
      partnerVerificationStatus: 'APPROVED'
    };

    await setViewport(1440, 900, false);
    await navigate('http://127.0.0.1:4200/partner', 1200);
    const partnerTopbar = await evaluate('!!document.querySelector(".partner-topbar")');
    console.log(`  Partner Topbar: ${partnerTopbar}`);
    await captureScreenshot('header-partner-dashboard-1440px.png');
    testResults.screenshots.push('header-partner-dashboard-1440px.png');

    // Open Partner User Dropdown
    await evaluate('document.querySelector(".user-profile-btn")?.click()');
    await new Promise(r => setTimeout(r, 400));
    await captureScreenshot('header-partner-dropdown-open.png');
    testResults.screenshots.push('header-partner-dropdown-open.png');

    // Partner Mobile View
    await setViewport(375, 667, true);
    await navigate('http://127.0.0.1:4200/partner', 1000);
    await captureScreenshot('header-partner-mobile-375px.png');
    testResults.screenshots.push('header-partner-mobile-375px.png');

    // =========================================================================
    // AUDIT 5: Admin Portal Header & Governance Console
    // =========================================================================
    console.log('\n--- 5. Testing Admin Portal Header & Dashboard ---');
    currentAuthUser = {
      publicId: 'usr_admin_001',
      email: 'superadmin@islandride.in',
      firstName: 'Ananya',
      lastName: 'Deshmukh',
      status: 'ACTIVE',
      roles: ['ROLE_SUPER_ADMIN']
    };

    await setViewport(1440, 900, false);
    await navigate('http://127.0.0.1:4200/admin', 1200);
    const adminTopbar = await evaluate('!!document.querySelector(".admin-topbar")');
    console.log(`  Admin Topbar: ${adminTopbar}`);
    await captureScreenshot('header-admin-dashboard-1440px.png');
    testResults.screenshots.push('header-admin-dashboard-1440px.png');

    // Open Admin User Dropdown
    await evaluate('document.querySelector(".user-profile-btn")?.click()');
    await new Promise(r => setTimeout(r, 400));
    await captureScreenshot('header-admin-dropdown-open.png');
    testResults.screenshots.push('header-admin-dropdown-open.png');

    // Save JSON report
    fs.writeFileSync(
      path.join(screenshotsDir, 'header-verification-results.json'),
      JSON.stringify(testResults, null, 2)
    );

    console.log('\n=============================================================');
    console.log('Post-Login Header & Responsive Verification Complete:');
    console.log(`- Total Screenshots Captured: ${testResults.screenshots.length}`);
    console.log(`- Horizontal Overflows: ${testResults.viewportAudits.filter(a => a.hasHorizontalOverflow).length}`);
    console.log('=============================================================\n');

  } catch (err) {
    console.error('Audit Failure:', err);
  } finally {
    if (ws) ws.close();
    chrome.kill();
    server.close();
    try { fs.rmSync(tempUserDataDir, { recursive: true, force: true }); } catch {}
    process.exit(0);
  }
});

