import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';
import { AdminApiService } from './admin-api.service';
import { permissionGuard } from './auth.guard';

describe('permissionGuard', () => {
  let api: AdminApiService;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    api = TestBed.inject(AdminApiService);
  });

  function withPermissions(permissions: string[]) {
    api.session.set({ id: 'a', email: 'a@b.c', fullName: 'A', mfaEnabled: true, mfaPassed: true, permissions });
  }

  function run(data: Record<string, unknown>) {
    const route = { data } as unknown as ActivatedRouteSnapshot;
    return TestBed.runInInjectionContext(() => permissionGuard(route, {} as RouterStateSnapshot));
  }

  function isForbidden(result: unknown) {
    const router = TestBed.inject(Router);
    return result instanceof UrlTree && router.serializeUrl(result) === '/forbidden';
  }

  it('lets a single required permission through', () => {
    withPermissions(['AI_READ']);
    expect(run({ permission: 'AI_READ' })).toBe(true);
    expect(isForbidden(run({ permission: 'USERS_READ' }))).toBe(true);
  });

  it('accepts any one of an anyPermission list', () => {
    withPermissions(['USERS_READ']);
    expect(run({ anyPermission: ['AI_READ', 'USERS_READ'] })).toBe(true);
    withPermissions(['AI_READ']);
    expect(run({ anyPermission: ['AI_READ', 'USERS_READ'] })).toBe(true);
  });

  it('sends a role with none of the listed permissions to /forbidden', () => {
    withPermissions(['BILLING_READ']);
    expect(isForbidden(run({ anyPermission: ['AI_READ', 'USERS_READ'] }))).toBe(true);
    api.session.set(null);
    expect(isForbidden(run({ anyPermission: ['AI_READ'] }))).toBe(true);
  });
});
