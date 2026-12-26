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
  await expect(page.getByRole('heading', { name: 'Job cards' })).toBeVisible();
}

/** Fills the board with fictional job cards so every column has something in it. */
async function seed(api: APIRequestContext) {
  const login = await api.post(`${API}/auth/token`, { data: SUPPORT });
  const headers = { Authorization: `Bearer ${(await login.json()).accessToken}` };
  const create = async (path: string, data: object) => {
    const response = await api.post(`${API}/${path}`, { headers, data });
    expect(response.ok()).toBeTruthy();
    return (await response.json()).id as number;
  };
  const rows = [
    ['Priya Nair', 'DEMO 101', 'Perodua', 'Myvi', 'Air conditioning not cold', 'NORMAL', []],
    ['Daniel Lim', 'DEMO 102', 'Honda', 'City', 'Scheduled 40,000 km service', 'LOW', []],
    ['Ahmad Faiz', 'DEMO 103', 'Proton', 'Saga', 'Brake noise when stopping', 'URGENT', ['IN_WORKSHOP']],
    ['Mei Ling', 'DEMO 104', 'Toyota', 'Vios', 'Battery warning light on', 'NORMAL', ['IN_WORKSHOP', 'READY']],
  ] as const;
  for (const [name, plateNumber, make, model, title, priority, statuses] of rows) {
    const email = `${name.toLowerCase().replace(' ', '.')}@example.com`;
    const customerId = await create('customers', { name, email });
    const vehicleId = await create('vehicles', { customerId, plateNumber, make, model, year: 2021 });
    const id = await create('service-requests', {
      vehicleId, title, priority, mileage: 38500, description: title,
    });
    for (const status of statuses) {
      const moved = await api.patch(`${API}/service-requests/${id}/status`, {
        headers,
        data: { status },
      });
      expect(moved.ok()).toBeTruthy();
    }
  }
}

test('an advisor takes a car from booking to collection', async ({ page, request }) => {
  await seed(request);
  await signIn(page);

  await page.getByRole('button', { name: 'Add customer' }).click();
  const customerDialog = page.locator('dialog[open]');
  await customerDialog.getByLabel('Name').fill('Alex Tan');
  await customerDialog.getByLabel('Email').fill('alex.tan@example.com');
  await customerDialog.getByRole('button', { name: 'Add customer' }).click();
  await expect(page.getByRole('status')).toHaveText('Added Alex Tan');

  await page.getByRole('button', { name: 'Add vehicle' }).click();
  const vehicleDialog = page.locator('dialog[open]');
  await vehicleDialog.getByLabel('Owner').selectOption({ label: 'Alex Tan (alex.tan@example.com)' });
  await vehicleDialog.getByLabel('Plate number').fill('demo 105');
  await vehicleDialog.getByLabel('Make').fill('Perodua');
  await vehicleDialog.getByLabel('Model').fill('Axia');
  await vehicleDialog.getByRole('button', { name: 'Add vehicle' }).click();
  await expect(page.getByRole('status')).toHaveText('Added DEMO105');

  await page.getByRole('button', { name: 'New job card' }).click();
  const jobDialog = page.locator('dialog[open]');
  await jobDialog.getByLabel('Vehicle').selectOption({ label: 'DEMO105, Perodua Axia (Alex Tan)' });
  await jobDialog.getByLabel('Mileage').fill('61200');
  await jobDialog.getByLabel('Reported fault').fill('Engine overheating');
  await jobDialog.getByLabel('Details').fill('Temperature warning came on in traffic.');
  await jobDialog.getByRole('button', { name: 'Create job card' }).click();

  const ticket = page.locator('.ticket', { hasText: 'Engine overheating' });
  const column = (status: string) => page.locator(`.column[data-status="${status}"]`);
  await expect(column('BOOKED').locator(ticket)).toBeVisible();

  await ticket.dragTo(column('IN_WORKSHOP'));
  await expect(column('IN_WORKSHOP').locator(ticket)).toBeVisible();

  await ticket.click();
  const panel = page.locator('.panel');
  await expect(panel).toContainText('61,200 km');
  await panel.getByLabel('Note for this change').fill('Coolant hose replaced');
  await expect(panel.locator('.timeline li')).toHaveCount(2);
  await capture(page, 'request-detail');
  await panel.getByRole('button', { name: 'Move to Ready for collection' }).click();
  await expect(panel.locator('.timeline')).toContainText('Coolant hose replaced');

  page.once('dialog', (dialog) => dialog.accept());
  await panel.getByRole('button', { name: 'Move to Collected' }).click();
  await expect(panel.locator('.timeline li')).toHaveCount(4);
  await panel.getByRole('button', { name: 'Close', exact: true }).click();

  // Reload so the board shows what the database holds, not only what the page remembers.
  await page.reload();
  await expect(column('COLLECTED').locator(ticket)).toBeVisible();
  await capture(page, 'dashboard');
});

test('a newly registered user cannot see job cards', async ({ page, request }) => {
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
