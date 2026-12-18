import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AdminApiService, AiUserCost, PushUserStatus } from './admin-api.service';
import { adminAuthInterceptor } from './admin-auth.interceptor';

describe('AdminApiService usage endpoints', () => {
  let http: HttpTestingController;
  let api: AdminApiService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([adminAuthInterceptor])), provideHttpClientTesting()]
    });
    http = TestBed.inject(HttpTestingController);
    api = TestBed.inject(AdminApiService);
  });

  afterEach(() => http.verify());

  it('asks for per-user AI cost with days and limit', () => {
    const row: AiUserCost = { userId: 'u1', email: 'a@b.c', requests: 3, tokensIn: 100, tokensOut: 50,
      costUsd: 0.0123, failed: 1, lastUsedAt: '2026-12-17T10:00:00Z' };
    let got: AiUserCost[] = [];
    api.aiUserCosts(7).subscribe(r => (got = r));
    const req = http.expectOne(r => r.url === '/api/admin/v1/ai/costs/users');
    expect(req.request.method).toBe('GET');
    expect(req.request.params.get('days')).toBe('7');
    expect(req.request.params.get('limit')).toBe('50');
    expect(req.request.withCredentials).toBe(true);
    req.flush([row]);
    expect(got).toEqual([row]);
  });

  it('asks for per-user push status with a trimmed email filter', () => {
    const row: PushUserStatus = { userId: 'u1', email: null, devices: 2, devicesWithToken: 0, platforms: ['ANDROID'],
      lastSeenAt: null, lastPushStatus: null, lastPushAt: null, sentLast7d: 0, failedLast7d: 0 };
    let got: PushUserStatus[] = [];
    api.pushUsers('  ali@ ', 20).subscribe(r => (got = r));
    const req = http.expectOne(r => r.url === '/api/admin/v1/push/users');
    expect(req.request.method).toBe('GET');
    expect(req.request.params.get('q')).toBe('ali@');
    expect(req.request.params.get('limit')).toBe('20');
    req.flush([row]);
    expect(got).toEqual([row]);
  });

  it('leaves out an empty push filter', () => {
    api.pushUsers('   ').subscribe();
    const req = http.expectOne(r => r.url === '/api/admin/v1/push/users');
    expect(req.request.params.has('q')).toBe(false);
    expect(req.request.params.get('limit')).toBe('50');
    req.flush([]);
  });

  it('canAny is true when the role has at least one of the permissions', () => {
    api.session.set({ id: 'a', email: 'a@b.c', fullName: 'A', mfaEnabled: true, mfaPassed: true, permissions: ['USERS_READ'] });
    expect(api.canAny(['AI_READ', 'USERS_READ'])).toBe(true);
    expect(api.canAny(['AI_READ'])).toBe(false);
    expect(api.canAny([])).toBe(false);
  });
});
