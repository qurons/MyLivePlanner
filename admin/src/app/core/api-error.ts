import { HttpErrorResponse } from '@angular/common/http';

/** A readable message for an admin API failure. Errors are always shown, never swallowed. */
export function apiErrorMessage(err: unknown): string {
  if (err instanceof HttpErrorResponse) {
    if (err.status === 0) return 'Server bilan aloqa yoʻq. Internet yoki serverni tekshiring.';
    const body = err.error as { message?: string; detail?: string; title?: string } | null;
    const text = body?.message ?? body?.detail ?? body?.title;
    if (err.status === 403) return text ?? 'Bu amal uchun ruxsat yoʻq.';
    if (err.status === 429) return 'Juda koʻp urinish. Birozdan keyin qayta urinib koʻring.';
    return text ? `${text} (${err.status})` : `Server xatosi (${err.status})`;
  }
  return 'Kutilmagan xato';
}

export function apiErrorCode(err: unknown): string | null {
  if (err instanceof HttpErrorResponse) {
    const body = err.error as { code?: string } | null;
    return body?.code ?? null;
  }
  return null;
}
