import { provideHttpClient, withInterceptors, HttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Auth, authInterceptor } from './core/auth';
import { errorMessage } from './core/api';
import { Requests } from './pages/requests';

describe('dashboard', () => {
  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: 'login', children: [] }]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
  });

  function signIn(role: string) {
    const auth = TestBed.inject(Auth);
    auth.login('a@example.com', 'secret').subscribe();
    TestBed.inject(HttpTestingController)
      .expectOne('/api/auth/token')
      .flush({ accessToken: 'token-1', role });
    return auth;
  }

  it('sends the token after sign-in and signs out on 401', () => {
    const auth = signIn('SUPPORT');
    TestBed.inject(HttpClient).get('/api/customers').subscribe({ error: () => {} });
    const call = TestBed.inject(HttpTestingController).expectOne('/api/customers');

    expect(call.request.headers.get('Authorization')).toBe('Bearer token-1');
    call.flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(auth.token()).toBeNull();
  });

  it('does not load data for a USER account', async () => {
    signIn('USER');
    const fixture = TestBed.createComponent(Requests);
    await fixture.whenStable();

    TestBed.inject(HttpTestingController).expectNone('/api/service-requests');
    expect(fixture.nativeElement.textContent).toContain('does not have access');
  });

  it('offers only the allowed next statuses', async () => {
    signIn('SUPPORT');
    const fixture = TestBed.createComponent(Requests);
    await fixture.whenStable();
    fixture.componentInstance.selected.set({
      id: 1, customerId: 1, customerName: 'Alex', vehicleId: 1, plateNumber: 'DEMO101', vehicleName: 'Perodua Myvi',
      mileage: 42000, priority: 'NORMAL', title: 'Brake noise', description: 'x',
      status: 'READY', createdAt: '2026-01-01T00:00:00Z',
    });
    await fixture.whenStable();

    const text: string = fixture.nativeElement.textContent;
    expect(text).toContain('Move to In workshop');
    expect(text).toContain('Move to Collected');
    expect(text).not.toContain('Move to Ready for collection');
  });

  it('allows dropping a card only on a valid next column', () => {
    signIn('SUPPORT');
    const component = TestBed.createComponent(Requests).componentInstance;
    component.dragged.set({
      id: 1, customerId: 1, customerName: 'Alex', vehicleId: 1, plateNumber: 'DEMO101', vehicleName: 'Perodua Myvi',
      mileage: 42000, priority: 'NORMAL', title: 'Brake noise', description: 'x',
      status: 'BOOKED', createdAt: '2026-01-01T00:00:00Z',
    });

    expect(component.canDrop('IN_WORKSHOP')).toBe(true);
    expect(component.canDrop('COLLECTED')).toBe(false);
  });

  it('turns both backend error shapes into a message', () => {
    expect(errorMessage({ error: { message: 'Nope' } })).toBe('Nope');
    expect(errorMessage({ error: { fieldErrors: [{ field: 'email', message: 'invalid' }] } }))
      .toBe('email: invalid');
  });
});
