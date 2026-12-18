import { expect, Page, test } from '@playwright/test';

const API = '**/api/admin/v1';

const admin = {
  id: '00000000-0000-0000-0000-000000000001',
  email: 'e2e-admin@example.test',
  fullName: 'E2E Admin',
  mfaEnabled: true,
  mfaPassed: true,
  role: 'SUPER_ADMIN',
  permissions: ['DASHBOARD_READ', 'USERS_READ', 'BILLING_READ', 'AI_READ', 'TICKETS_READ', 'FLAGS_READ', 'ADMINS_MANAGE'],
};

const metrics = {
  activeUsers: 1234,
  premiumSubscribers: 56,
  mrrUzs: 7890000,
  aiRequestsMonth: 4321,
  aiCostUsdMonth: 12.5,
  aiBudgetUsd: 100,
};

/** No session yet: /auth/me answers 401, like the server does without a cookie. */
async function signedOut(page: Page) {
  await page.route(`${API}/auth/me`, r => r.fulfill({ status: 401, json: { code: 'UNAUTHORIZED' } }));
}

test('unauthenticated visit is sent to the login page', async ({ page }) => {
  await signedOut(page);
  await page.goto('/dashboard');
  await expect(page).toHaveURL(/\/login$/);
  await expect(page.getByRole('heading', { name: 'Admin kirish' })).toBeVisible();
  await expect(page.getByLabel('Email')).toBeVisible();
  await expect(page.getByLabel('Parol')).toBeVisible();
});

test('wrong password shows the server error', async ({ page }) => {
  await signedOut(page);
  await page.route(`${API}/auth/login`, r =>
    r.fulfill({ status: 401, json: { code: 'BAD_CREDENTIALS', message: 'Email yoki parol notoʻgʻri' } }),
  );
  await page.goto('/login');
  await page.getByLabel('Email').fill(admin.email);
  await page.getByLabel('Parol').fill('wrong');
  await page.getByRole('button', { name: 'Kirish' }).click();
  await expect(page.getByRole('alert')).toContainText('Email yoki parol notoʻgʻri');
  await expect(page).toHaveURL(/\/login$/);
});

test('MFA_REQUIRED asks for the TOTP code', async ({ page }) => {
  await signedOut(page);
  await page.route(`${API}/auth/login`, r => r.fulfill({ status: 401, json: { code: 'MFA_REQUIRED' } }));
  await page.goto('/login');
  await page.getByLabel('Email').fill(admin.email);
  await page.getByLabel('Parol').fill('secret-for-e2e');
  await page.getByRole('button', { name: 'Kirish' }).click();
  await expect(page.getByLabel('Autentifikator ilovasidagi 6 xonali kod')).toBeVisible();
});

test('sign-in lands on the dashboard with metrics and navigation', async ({ page }) => {
  await signedOut(page);
  let loginBody: unknown;
  let adminHeader: string | undefined;
  await page.route(`${API}/auth/login`, r => {
    loginBody = r.request().postDataJSON();
    adminHeader = r.request().headers()['x-admin-request'];
    return r.fulfill({ json: admin });
  });
  await page.route(`${API}/dashboard/metrics`, r => r.fulfill({ json: metrics }));

  await page.goto('/login');
  await page.getByLabel('Email').fill(`  ${admin.email} `);
  await page.getByLabel('Parol').fill('secret-for-e2e');
  await page.getByRole('button', { name: 'Kirish' }).click();

  await expect(page).toHaveURL(/\/dashboard$/);
  await expect(page.getByRole('heading', { name: 'Dashboard' })).toBeVisible();
  await expect(page.getByText('1,234')).toBeVisible();
  await expect(page.getByRole('link', { name: 'Foydalanuvchilar' })).toBeVisible();
  await expect(page.getByText('E2E Admin')).toBeVisible();
  expect(loginBody).toMatchObject({ email: admin.email, password: 'secret-for-e2e' });
  expect(adminHeader).toBe('1');
});

test('an expired session on a data call returns to login', async ({ page }) => {
  await page.route(`${API}/auth/me`, r => r.fulfill({ json: admin }));
  await page.route(`${API}/dashboard/metrics`, r => r.fulfill({ status: 401, json: { code: 'UNAUTHORIZED' } }));
  await page.goto('/dashboard');
  await expect(page).toHaveURL(/\/login$/);
});

test('a page without permission is forbidden', async ({ page }) => {
  await page.route(`${API}/auth/me`, r => r.fulfill({ json: { ...admin, permissions: ['DASHBOARD_READ'] } }));
  await page.route(`${API}/dashboard/metrics`, r => r.fulfill({ json: metrics }));
  await page.goto('/admins');
  await expect(page).toHaveURL(/\/forbidden$/);
  await expect(page.getByRole('link', { name: 'Adminlar' })).toHaveCount(0);
});
