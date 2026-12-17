import { Injectable, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { catchError, of } from 'rxjs';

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
  name: string;
  maskedPhone: string;
  plan: 'FREE' | 'PREMIUM' | 'TRIAL';
  locale: string;
  device: string;
  lastActive: string;
  aiUsage: string;
  status: 'ACTIVE' | 'INACTIVE' | 'BLOCKED';
}

export interface AiPromptItem {
  id: string;
  promptKey: string;
  locale: string;
  version: number;
  model: string;
  trafficPct: number;
  active: boolean;
  text: string;
}

export interface AuditLogItem {
  id: string;
  action: string;
  entity: string;
  entityId: string;
  reason: string;
  createdAt: string;
}

export interface FeatureFlagItem {
  flagKey: string;
  enabled: boolean;
  rolloutPct: number;
  description: string;
}

@Injectable({ providedIn: 'root' })
export class AdminApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/admin/v1';

  readonly backendConnected = signal(false);
  readonly isAuthenticated = signal(
    typeof localStorage !== 'undefined' && Boolean(localStorage.getItem('mlp_admin_token'))
  );
  readonly darkMode = signal(false);
  readonly locale = signal<'uz-Latn' | 'ru' | 'en'>('uz-Latn');

  readonly users = signal<AdminUserMeta[]>([
    { id: 'u_8f21a', name: 'Sardor A.', maskedPhone: '+998 9* *** ** 12', plan: 'PREMIUM', locale: 'Oʻzbek', device: 'Android 16', lastActive: '2 daqiqa oldin', aiUsage: '7/200', status: 'ACTIVE' },
    { id: 'u_77c02', name: 'Malika Y.', maskedPhone: '+998 9* *** ** 48', plan: 'FREE', locale: 'Oʻzbek', device: 'Android 15', lastActive: '1 soat oldin', aiUsage: '10/10', status: 'ACTIVE' },
    { id: 'u_51d9e', name: 'Javohir T.', maskedPhone: '+998 9* *** ** 07', plan: 'PREMIUM', locale: 'Rus', device: 'Android 16', lastActive: 'Bugun 09:14', aiUsage: '3/200', status: 'ACTIVE' },
    { id: 'u_3be44', name: 'Dilnoza R.', maskedPhone: '+998 9* *** ** 90', plan: 'FREE', locale: 'Oʻzbek', device: 'Android 14', lastActive: 'Kecha', aiUsage: '0/10', status: 'ACTIVE' },
    { id: 'u_c0a17', name: 'Bekzod M.', maskedPhone: '+998 9* *** ** 33', plan: 'TRIAL', locale: 'Ingliz', device: 'Android 16', lastActive: 'Kecha', aiUsage: '4/10', status: 'ACTIVE' },
    { id: 'u_9e2f0', name: 'Nodira K.', maskedPhone: '+998 9* *** ** 61', plan: 'FREE', locale: 'Oʻzbek', device: 'Android 13', lastActive: '5 kun oldin', aiUsage: '0/10', status: 'INACTIVE' },
    { id: 'u_2a7b3', name: 'Timur S.', maskedPhone: '+998 9* *** ** 25', plan: 'PREMIUM', locale: 'Rus', device: 'Android 16', lastActive: '3 kun oldin', aiUsage: '1/200', status: 'ACTIVE' },
    { id: 'u_6d118', name: 'Gulnora H.', maskedPhone: '+998 9* *** ** 84', plan: 'FREE', locale: 'Oʻzbek', device: 'Android 15', lastActive: '12 kun oldin', aiUsage: '0/10', status: 'BLOCKED' }
  ]);

  readonly prompts = signal<AiPromptItem[]>([
    {
      id: 'p-1',
      promptKey: 'goal.decompose',
      locale: 'uz-Latn',
      version: 8,
      model: 'claude-sonnet-5-5',
      trafficPct: 20,
      active: true,
      text: 'Sen My Live Planner ilovasining murabbiyisan. Foydalanuvchi maqsadini 4 darajaga boʻl: uzoq muddatli, yillik, choraklik va birinchi hafta vazifalari. Har bir daraja oʻlchanadigan boʻlsin. Javobni faqat berilgan JSON sxemada qaytar.'
    },
    {
      id: 'p-2',
      promptKey: 'week.plan',
      locale: 'uz-Latn',
      version: 5,
      model: 'claude-sonnet-5-5',
      trafficPct: 100,
      active: true,
      text: 'Foydalanuvchining rollari va katta toshlaridan haftalik jadval tuzib ber.'
    },
    {
      id: 'p-3',
      promptKey: 'nl.parse',
      locale: 'uz-Latn',
      version: 11,
      model: 'claude-haiku-5-5',
      trafficPct: 100,
      active: true,
      text: 'Tabiiy tildagi matnni vazifa, odat yoki moliyaviy tranzaksiya JSON qoralamasiga aylantir.'
    }
  ]);

  readonly featureFlags = signal<FeatureFlagItem[]>([
    { flagKey: 'ai.voice_stt', enabled: false, rolloutPct: 0, description: 'Oʻzbekcha ovozli kiritish (v1.1)' },
    { flagKey: 'planning.odyssey_plans', enabled: true, rolloutPct: 100, description: '3 ta hayot varianti (Odisseya)' },
    { flagKey: 'finance.cbu_auto_sync', enabled: true, rolloutPct: 100, description: 'Markaziy bank kurslari sinxroni' }
  ]);

  readonly auditLogs = signal<AuditLogItem[]>([
    { id: 'al-1', action: 'AI_PROMPT_SAVE', entity: 'AI_PROMPT', entityId: 'goal.decompose v8', reason: 'A/B test 20% ga yoqildi', createdAt: '2026-11-23 10:15' },
    { id: 'al-2', action: 'USER_BLOCK', entity: 'USER', entityId: 'u_6d118', reason: 'Spam OTP urinishlari', createdAt: '2026-11-22 18:40' }
  ]);

  login(email: string, password: string) {
    return this.http.post<{ accessToken: string }>(`${this.baseUrl}/auth/login`, { email, password });
  }

  setSessionToken(token: string) {
    if (typeof localStorage !== 'undefined') {
      localStorage.setItem('mlp_admin_token', token);
    }
    this.isAuthenticated.set(true);
    this.backendConnected.set(true);
    this.refreshLiveData();
  }

  logout() {
    if (typeof localStorage !== 'undefined') {
      localStorage.removeItem('mlp_admin_token');
    }
    this.isAuthenticated.set(false);
    this.backendConnected.set(false);
  }

  refreshLiveData() {
    this.http.get<FeatureFlagItem[]>(`${this.baseUrl}/feature-flags`).pipe(catchError(() => of(null)))
      .subscribe(flags => { if (flags?.length) this.featureFlags.set(flags); });
    this.http.get<AuditLogItem[]>(`${this.baseUrl}/audit-logs`).pipe(catchError(() => of(null)))
      .subscribe(logs => { if (logs?.length) this.auditLogs.set(logs); });
  }

  loadDashboardMetrics() {
    return this.http.get<DashboardMetrics>(`${this.baseUrl}/dashboard/metrics`).pipe(
      catchError(() => of(null))
    );
  }

  toggleUserBlock(userId: string, blocked: boolean, reason: string) {
    this.users.update(list =>
      list.map(u => (u.id === userId ? { ...u, status: blocked ? 'BLOCKED' : 'ACTIVE' } : u))
    );
    this.auditLogs.update(logs => [
      {
        id: 'al-' + Date.now(),
        action: blocked ? 'USER_BLOCK' : 'USER_UNBLOCK',
        entity: 'USER',
        entityId: userId,
        reason,
        createdAt: new Date().toISOString().slice(0, 16).replace('T', ' ')
      },
      ...logs
    ]);
    return this.http.post(`${this.baseUrl}/users/${userId}/block`, { blocked, reason }).pipe(
      catchError(() => of({ userId, blocked }))
    );
  }

  grantPremium(userId: string, days: number, reason: string) {
    this.users.update(list =>
      list.map(u => (u.id === userId ? { ...u, plan: 'PREMIUM', aiUsage: '0/200' } : u))
    );
    this.auditLogs.update(logs => [
      {
        id: 'al-' + Date.now(),
        action: 'GRANT_PREMIUM',
        entity: 'USER',
        entityId: userId,
        reason: `${days} kun · ${reason}`,
        createdAt: new Date().toISOString().slice(0, 16).replace('T', ' ')
      },
      ...logs
    ]);
    return this.http.post(`${this.baseUrl}/users/${userId}/premium`, { days, reason }).pipe(
      catchError(() => of({ userId, plan: 'PREMIUM' }))
    );
  }

  savePromptVersion(promptKey: string, text: string, model: string) {
    const nextVer = Math.max(0, ...this.prompts().filter(p => p.promptKey === promptKey).map(p => p.version)) + 1;
    const item: AiPromptItem = {
      id: 'p-' + Date.now(),
      promptKey,
      locale: this.locale(),
      version: nextVer,
      model,
      trafficPct: 100,
      active: true,
      text
    };
    this.prompts.update(list => [item, ...list]);
    return this.http.post(`${this.baseUrl}/ai/prompts`, item).pipe(
      catchError(() => of(item))
    );
  }

  toggleFeatureFlag(flagKey: string, enabled: boolean) {
    this.featureFlags.update(list =>
      list.map(f => (f.flagKey === flagKey ? { ...f, enabled, rolloutPct: enabled ? 100 : 0 } : f))
    );
    return this.http.put(`${this.baseUrl}/feature-flags`, { flagKey, enabled, rolloutPct: enabled ? 100 : 0 }).pipe(
      catchError(() => of({ flagKey, enabled }))
    );
  }
}
