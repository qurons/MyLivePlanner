import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { map, of } from 'rxjs';
import { AdminApiService, AdminProfile } from './admin-api.service';

function decide(router: Router, p: AdminProfile | null, want: 'app' | 'mfa') {
  if (!p) return router.createUrlTree(['/login']);
  if (want === 'app') return p.mfaPassed ? true : router.createUrlTree(['/mfa']);
  return p.mfaPassed ? router.createUrlTree(['/dashboard']) : true;
}

/** Admin pages: a signed-in admin who passed TOTP. */
export const adminGuard: CanActivateFn = () => {
  const api = inject(AdminApiService);
  const router = inject(Router);
  const known = api.session();
  if (known !== undefined) return of(decide(router, known, 'app'));
  return api.checkSession().pipe(map(p => decide(router, p, 'app')));
};

/**
 * A page that needs one permission of the admin's role (route data.permission), or at least one
 * of several (route data.anyPermission). The server still checks every request.
 */
export const permissionGuard: CanActivateFn = route => {
  const api = inject(AdminApiService);
  const router = inject(Router);
  const need = route.data?.['permission'] as string | undefined;
  const any = route.data?.['anyPermission'] as string[] | undefined;
  const ok = (!need || api.can(need)) && (!any || api.canAny(any));
  return ok ? true : router.createUrlTree(['/forbidden']);
};

/** The TOTP enrollment page: signed in by password, TOTP not yet passed. */
export const mfaGuard: CanActivateFn = () => {
  const api = inject(AdminApiService);
  const router = inject(Router);
  const known = api.session();
  if (known !== undefined) return of(decide(router, known, 'mfa'));
  return api.checkSession().pipe(map(p => decide(router, p, 'mfa')));
};
