import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { AdminApiService } from './admin-api.service';

/**
 * Admin requests carry the session cookie (withCredentials) and the X-Admin-Request header that the
 * server requires on state changes; a cross-site form cannot set it. A 401 ends the session.
 */
export const adminAuthInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith('/api/admin/')) return next(req);
  const api = inject(AdminApiService);
  const router = inject(Router);
  const authed = req.clone({ withCredentials: true, setHeaders: { 'X-Admin-Request': '1' } });
  return next(authed).pipe(
    catchError((err: unknown) => {
      const isAuthCall = req.url.includes('/auth/');
      if (err instanceof HttpErrorResponse && err.status === 401 && !isAuthCall) {
        api.sessionExpired();
        router.navigate(['/login']);
      }
      return throwError(() => err);
    })
  );
};
