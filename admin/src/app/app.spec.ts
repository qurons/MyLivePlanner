import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { AdminApiService } from './core/admin-api.service';
import { adminAuthInterceptor } from './core/admin-auth.interceptor';
import { apiErrorMessage } from './core/api-error';
import { HttpErrorResponse } from '@angular/common/http';

describe('Admin app', () => {
  let http: HttpTestingController;
  let api: AdminApiService;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [
        provideHttpClient(withInterceptors([adminAuthInterceptor])),
        provideHttpClientTesting(),
        provideRouter([{ path: 'login', children: [] }])
      ]
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    api = TestBed.inject(AdminApiService);
  });

  afterEach(() => http.verify());

  it('shows only the sections the role allows', () => {
    api.session.set({ id: 'a', email: 'a@b.c', fullName: 'A', mfaEnabled: true, mfaPassed: true,
      role: 'SUPPORT', permissions: ['DASHBOARD_READ', 'USERS_READ', 'TICKETS_READ'] });
    const routes = TestBed.createComponent(App).componentInstance.navItems().map(i => i.route);
    expect(routes).toEqual(['/dashboard', '/users', '/usage', '/content']);
    expect(api.can('ADMINS_MANAGE')).toBe(false);
  });

  it('shows the usage section to a role with either AI_READ or USERS_READ', () => {
    api.session.set({ id: 'a', email: 'a@b.c', fullName: 'A', mfaEnabled: true, mfaPassed: true,
      role: 'AI', permissions: ['AI_READ'] });
    const app = TestBed.createComponent(App).componentInstance;
    expect(app.navItems().map(i => i.route)).toEqual(['/ai', '/usage']);
    api.session.set({ id: 'a', email: 'a@b.c', fullName: 'A', mfaEnabled: true, mfaPassed: true,
      role: 'BILLING', permissions: ['BILLING_READ'] });
    expect(app.navItems().map(i => i.route)).toEqual(['/billing']);
  });

  it('creates the shell', () => {
    expect(TestBed.createComponent(App).componentInstance).toBeTruthy();
  });

  it('sends the cookie and the anti-CSRF header, never a token from storage', () => {
    api.grantPremium('u1', 30, 'reason').subscribe();
    const req = http.expectOne('/api/admin/v1/users/u1/premium');
    expect(req.request.withCredentials).toBe(true);
    expect(req.request.headers.get('X-Admin-Request')).toBe('1');
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush({});
  });

  it('surfaces a failed action instead of pretending it worked', () => {
    let failed: unknown = null;
    api.setUserBlocked('u1', true, 'r').subscribe({ error: e => (failed = e) });
    http.expectOne('/api/admin/v1/users/u1/block')
      .flush({ detail: 'Foydalanuvchi topilmadi', code: 'NOT_FOUND' }, { status: 404, statusText: 'Not Found' });
    expect(failed).toBeTruthy();
    expect(apiErrorMessage(failed)).toContain('Foydalanuvchi topilmadi');
  });

  it('ends the session on 401', () => {
    api.session.set({ id: 'a', email: 'a@b.c', fullName: 'A', mfaEnabled: true, mfaPassed: true });
    api.dashboardMetrics().subscribe({ error: () => undefined });
    http.expectOne('/api/admin/v1/dashboard/metrics').flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(api.session()).toBeNull();
  });

  it('reads aggregate product metrics from the server', () => {
    let wau = -1;
    api.productMetrics().subscribe(p => (wau = p.product.wau));
    http.expectOne('/api/admin/v1/dashboard/product').flush({
      product: { dau: 1, wau: 4, mau: 9, signups30d: 2, cohortSize: 2, activationRate: 0.5,
        retentionD1: null, retentionD7: null, retentionD30: null, tasksCompleted7d: 3, tasksCompletedPerWau: 0.75 },
      aiRequestsMonth: 12, aiRequestsPerMau: 1.33
    });
    expect(wau).toBe(4);
  });

  it('explains a network failure', () => {
    expect(apiErrorMessage(new HttpErrorResponse({ status: 0 }))).toContain('aloqa');
  });
});
