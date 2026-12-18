import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, catchError, of, tap } from 'rxjs';

/** The signed-in admin. mfaPassed is false until TOTP is verified (or enrolled). */
export interface AdminProfile {
  id: string;
  email: string;
  fullName: string;
  mfaEnabled: boolean;
  mfaPassed: boolean;
  role?: string | null;
  permissions?: string[];
}

export interface AdminAccount {
  id: string;
  email: string;
  fullName: string;
  role: string | null;
  active: boolean;
  mfaEnabled: boolean;
  createdAt: string;
}

export interface AdminRoleInfo {
  code: string;
  name: string;
  permissions: string[];
}

export interface MfaSetup {
  secret: string;
  otpauthUri: string;
}

/** Aggregate product analytics: counts and ratios only (ratios 0..1, null until there is data). */
export interface ProductMetrics {
  product: {
    dau: number; wau: number; mau: number;
    signups30d: number; cohortSize: number;
    activationRate: number | null;
    retentionD1: number | null; retentionD7: number | null; retentionD30: number | null;
    tasksCompleted7d: number; tasksCompletedPerWau: number | null;
  };
  aiRequestsMonth: number;
  aiRequestsPerMau: number | null;
}

export interface DashboardMetrics {
  activeUsers: number;
  premiumSubscribers: number;
  mrrUzs: number;
  aiRequestsMonth: number;
  aiCostUsdMonth: number;
  aiBudgetUsd: number;
}

export interface AdminUserMeta {
  id: string;
  maskedPhone: string | null;
  email: string | null;
  status: string;
  plan: string | null;
  createdAt: string;
}

export interface AiUsageSummary {
  totalRequests: number;
  totalCostUsd: number;
  monthlyBudgetUsd: number;
}

export interface AiPromptItem {
  id: string;
  promptKey: string;
  locale: string;
  version: number;
  model: string;
  trafficPct: number;
  active: boolean;
}

export interface AuditLogItem {
  id: string;
  adminId: string;
  action: string;
  entity: string;
  entityId: string;
  reason: string;
  ipAddress: string | null;
  createdAt: string;
}

export interface FeatureFlagItem {
  flagKey: string;
  enabled: boolean;
  rolloutPct: number;
  description: string | null;
}

export interface SupportTicketItem {
  id: string;
  userId: string;
  subject: string;
  message: string;
  status: string;
  createdAt: string;
}

export interface SubscriptionSummary {
  id: string;
  userId: string;
  provider: string;
  status: string;
  currentPeriodEnd: string | null;
}

/** One user's AI spend over a period (GET /ai/costs/users). Sorted by costUsd, highest first. */
export interface AiUserCost {
  userId: string;
  email: string | null;
  requests: number;
  tokensIn: number;
  tokensOut: number;
  costUsd: number;
  failed: number;
  lastUsedAt: string;
}

/** One user's push delivery state (GET /push/users). Counters cover the last 7 days. */
export interface PushUserStatus {
  userId: string;
  email: string | null;
  devices: number;
  devicesWithToken: number;
  platforms: string[];
  lastSeenAt: string | null;
  lastPushStatus: string | null;
  lastPushAt: string | null;
  sentLast7d: number;
  failedLast7d: number;
}

/**
 * Typed client for the admin API. Only real server data is shown: there is no demo data and no
 * optimistic update, and every failure reaches the caller so the page can show it.
 * The session lives in an httpOnly cookie that page scripts cannot read.
 */
@Injectable({ providedIn: 'root' })
export class AdminApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/admin/v1';

  /** undefined: not checked yet; null: signed out. */
  readonly session = signal<AdminProfile | null | undefined>(undefined);
  readonly darkMode = signal(false);

  // --- session ---

  /** Asks the server who is signed in (the cookie is invisible to scripts). */
  checkSession(): Observable<AdminProfile | null> {
    return this.http.get<AdminProfile>(`${this.baseUrl}/auth/me`).pipe(
      catchError(() => of(null)),
      tap(p => this.session.set(p))
    );
  }

  login(email: string, password: string, totpCode?: string): Observable<AdminProfile> {
    const body: Record<string, string> = { email, password };
    if (totpCode) body['totpCode'] = totpCode;
    return this.http.post<AdminProfile>(`${this.baseUrl}/auth/login`, body).pipe(tap(p => this.session.set(p)));
  }

  logout(): Observable<unknown> {
    return this.http.post(`${this.baseUrl}/auth/logout`, {}).pipe(
      catchError(() => of(null)),
      tap(() => this.session.set(null))
    );
  }

  /** Called by the interceptor when the server says the session is gone. */
  sessionExpired() {
    this.session.set(null);
  }

  setupMfa(): Observable<MfaSetup> {
    return this.http.post<MfaSetup>(`${this.baseUrl}/auth/mfa/setup`, {});
  }

  enableMfa(code: string): Observable<AdminProfile> {
    return this.http.post<AdminProfile>(`${this.baseUrl}/auth/mfa/enable`, { code }).pipe(tap(p => this.session.set(p)));
  }

  // --- data ---

  dashboardMetrics(): Observable<DashboardMetrics> {
    return this.http.get<DashboardMetrics>(`${this.baseUrl}/dashboard/metrics`);
  }

  productMetrics(): Observable<ProductMetrics> {
    return this.http.get<ProductMetrics>(`${this.baseUrl}/dashboard/product`);
  }

  users(filter: { q?: string; status?: string; plan?: string; page?: number; size?: number }): Observable<AdminUserMeta[]> {
    let params = new HttpParams();
    for (const [k, v] of Object.entries(filter)) {
      if (v !== undefined && v !== null && v !== '') params = params.set(k, String(v));
    }
    return this.http.get<AdminUserMeta[]>(`${this.baseUrl}/users`, { params });
  }

  setUserBlocked(userId: string, blocked: boolean, reason: string): Observable<unknown> {
    return this.http.post(`${this.baseUrl}/users/${userId}/block`, { blocked, reason });
  }

  grantPremium(userId: string, days: number, reason: string): Observable<unknown> {
    return this.http.post(`${this.baseUrl}/users/${userId}/premium`, { days, reason });
  }

  aiUsage(): Observable<AiUsageSummary> {
    return this.http.get<AiUsageSummary>(`${this.baseUrl}/ai/usage`);
  }

  aiPrompts(): Observable<AiPromptItem[]> {
    return this.http.get<AiPromptItem[]>(`${this.baseUrl}/ai/prompts`);
  }

  savePrompt(p: { promptKey: string; locale: string; text: string; model: string; trafficPct: number; active: boolean }): Observable<AiPromptItem> {
    return this.http.post<AiPromptItem>(`${this.baseUrl}/ai/prompts`, p);
  }

  /** Per-user AI cost for the last `days` days (needs AI_READ). */
  aiUserCosts(days: number, limit = 50): Observable<AiUserCost[]> {
    const params = new HttpParams().set('days', String(days)).set('limit', String(limit));
    return this.http.get<AiUserCost[]>(`${this.baseUrl}/ai/costs/users`, { params });
  }

  /** Per-user push status, optionally filtered by an email substring (needs USERS_READ). */
  pushUsers(q?: string, limit = 50): Observable<PushUserStatus[]> {
    let params = new HttpParams().set('limit', String(limit));
    if (q && q.trim()) params = params.set('q', q.trim());
    return this.http.get<PushUserStatus[]>(`${this.baseUrl}/push/users`, { params });
  }

  featureFlags(): Observable<FeatureFlagItem[]> {
    return this.http.get<FeatureFlagItem[]>(`${this.baseUrl}/feature-flags`);
  }

  saveFeatureFlag(f: FeatureFlagItem): Observable<FeatureFlagItem> {
    return this.http.put<FeatureFlagItem>(`${this.baseUrl}/feature-flags`, f);
  }

  auditLogs(): Observable<AuditLogItem[]> {
    return this.http.get<AuditLogItem[]>(`${this.baseUrl}/audit-logs`);
  }

  tickets(): Observable<SupportTicketItem[]> {
    return this.http.get<SupportTicketItem[]>(`${this.baseUrl}/tickets`);
  }

  setTicketStatus(id: string, status: string): Observable<SupportTicketItem> {
    return this.http.patch<SupportTicketItem>(`${this.baseUrl}/tickets/${id}`, { status });
  }

  can(permission: string): boolean {
    return !!this.session()?.permissions?.includes(permission);
  }

  /** True when the admin's role has at least one of the permissions. */
  canAny(permissions: readonly string[]): boolean {
    return permissions.some(p => this.can(p));
  }

  admins(): Observable<AdminAccount[]> {
    return this.http.get<AdminAccount[]>(`${this.baseUrl}/admins`);
  }

  adminRoles(): Observable<AdminRoleInfo[]> {
    return this.http.get<AdminRoleInfo[]>(`${this.baseUrl}/admins/roles`);
  }

  createAdmin(a: { email: string; fullName: string; role: string; password: string }): Observable<AdminAccount> {
    return this.http.post<AdminAccount>(`${this.baseUrl}/admins`, a);
  }

  updateAdmin(id: string, change: { role?: string; active?: boolean }): Observable<AdminAccount> {
    return this.http.patch<AdminAccount>(`${this.baseUrl}/admins/${id}`, change);
  }

  resetAdminMfa(id: string): Observable<AdminAccount> {
    return this.http.post<AdminAccount>(`${this.baseUrl}/admins/${id}/mfa/reset`, {});
  }

  subscriptions(): Observable<SubscriptionSummary[]> {
    return this.http.get<SubscriptionSummary[]>(`${this.baseUrl}/subscriptions`);
  }
}
