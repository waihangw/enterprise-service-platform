import { APIRequestContext, expect, Page, test } from '@playwright/test';

const API = 'http://localhost:8080/api';
const SUPPORT = { email: 'support@example.com', password: 'e2e-only-password-123' };

/** Refreshes a README image. Opt in, so an ordinary local run does not overwrite them. */
async function capture(page: Page, name: string) {
  if (process.env['UPDATE_SCREENSHOT']) {
    await page.screenshot({ path: `../docs/${name}.png`, animations: 'disabled' });
  }
}

async function signIn(page: Page) {
  await page.goto('/login');
  await expect(page.getByRole('button', { name: 'Sign in' })).toBeVisible();
  await capture(page, 'sign-in');
  await page.getByLabel('Email').fill(SUPPORT.email);
  await page.getByLabel('Password').fill(SUPPORT.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByRole('heading', { name: 'Service requests' })).toBeVisible();
}

/** Fills the board with fictional requests so every column has something in it. */
async function seed(api: APIRequestContext) {
  const login = await api.post(`${API}/auth/token`, { data: SUPPORT });
  const headers = { Authorization: `Bearer ${(await login.json()).accessToken}` };
  const rows: [string, string, string[]][] = [
    ['Priya Nair', 'Invoice shows the wrong address', []],
    ['Daniel Lim', 'Dashboard loads slowly', []],
    ['Ahmad Faiz', 'Password reset email not arriving', ['IN_PROGRESS']],
    ['Mei Ling', 'Export to CSV times out', ['IN_PROGRESS', 'RESOLVED']],
  ];
  for (const [name, title, statuses] of rows) {
    const email = `${name.toLowerCase().replace(' ', '.')}@example.com`;
    const customer = await api.post(`${API}/customers`, { headers, data: { name, email } });
    expect(customer.ok()).toBeTruthy();
    const created = await api.post(`${API}/service-requests`, {
      headers,
      data: { customerId: (await customer.json()).id, title, description: title },
    });
    expect(created.ok()).toBeTruthy();
    const { id } = await created.json();
    for (const status of statuses) {
      const moved = await api.patch(`${API}/service-requests/${id}/status`, {
        headers,
        data: { status },
      });
      expect(moved.ok()).toBeTruthy();
    }
  }
}

test('a support user takes a request from open to closed', async ({ page, request }) => {
  await seed(request);
  await signIn(page);

  await page.getByRole('button', { name: 'Add customer' }).click();
  const customerDialog = page.locator('dialog[open]');
  await customerDialog.getByLabel('Name').fill('Alex Tan');
  await customerDialog.getByLabel('Email').fill('alex.tan@example.com');
  await customerDialog.getByRole('button', { name: 'Add customer' }).click();
  await expect(page.getByRole('status')).toHaveText('Added Alex Tan');

  await page.getByRole('button', { name: 'New request' }).click();
  const requestDialog = page.locator('dialog[open]');
  await requestDialog.getByLabel('Customer').selectOption({ label: 'Alex Tan (alex.tan@example.com)' });
  await requestDialog.getByLabel('Title').fill('Unable to access account');
  await requestDialog.getByLabel('Description').fill('The customer cannot sign in.');
  await requestDialog.getByRole('button', { name: 'Create request' }).click();

  const ticket = page.locator('.ticket', { hasText: 'Unable to access account' });
  const column = (status: string) => page.locator(`.column[data-status="${status}"]`);
  await expect(column('OPEN').locator(ticket)).toBeVisible();

  await ticket.dragTo(column('IN_PROGRESS'));
  await expect(column('IN_PROGRESS').locator(ticket)).toBeVisible();

  await ticket.click();
  const panel = page.locator('.panel');
  await panel.getByLabel('Note for this change').fill('Password reset sent');
  await expect(panel.locator('.timeline li')).toHaveCount(2);
  await capture(page, 'request-detail');
  await panel.getByRole('button', { name: 'Move to Resolved' }).click();
  await expect(panel.locator('.timeline')).toContainText('Password reset sent');

  page.once('dialog', (dialog) => dialog.accept());
  await panel.getByRole('button', { name: 'Move to Closed' }).click();
  await expect(panel.locator('.timeline li')).toHaveCount(4);
  await panel.getByRole('button', { name: 'Close', exact: true }).click();

  // Reload so the board shows what the database holds, not only what the page remembers.
  await page.reload();
  await expect(column('CLOSED').locator(ticket)).toBeVisible();
  await capture(page, 'dashboard');
});

test('a newly registered user cannot see service requests', async ({ page, request }) => {
  const user = { email: 'new.user@example.com', password: 'e2e-only-password-456' };
  const registered = await request.post(`${API}/auth/register`, {
    data: { fullName: 'New User', ...user },
  });
  expect(registered.ok()).toBeTruthy();

  await page.goto('/login');
  await page.getByLabel('Email').fill(user.email);
  await page.getByLabel('Password').fill(user.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByText('does not have access')).toBeVisible();
});
