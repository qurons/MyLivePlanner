import { TestBed, ComponentFixture } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AdminApiService, AiUserCost, PushUserStatus } from '../../core/admin-api.service';
import { UserUsageComponent } from './user-usage.component';

const COSTS = '/api/admin/v1/ai/costs/users';
const PUSH = '/api/admin/v1/push/users';

function cost(id: string, costUsd: number, extra: Partial<AiUserCost> = {}): AiUserCost {
  return { userId: id, email: `${id}@x.uz`, requests: 2, tokensIn: 10, tokensOut: 5, costUsd, failed: 0,
    lastUsedAt: '2026-12-17T10:00:00Z', ...extra };
}

function push(id: string, extra: Partial<PushUserStatus> = {}): PushUserStatus {
  return { userId: id, email: `${id}@x.uz`, devices: 1, devicesWithToken: 1, platforms: ['ANDROID'],
    lastSeenAt: '2026-12-17T10:00:00Z', lastPushStatus: 'SENT', lastPushAt: '2026-12-17T11:00:00Z',
    sentLast7d: 4, failedLast7d: 0, ...extra };
}

describe('UserUsageComponent', () => {
  let http: HttpTestingController;
  let api: AdminApiService;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [UserUsageComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()]
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    api = TestBed.inject(AdminApiService);
  });

  afterEach(() => http.verify());

  function signIn(permissions: string[]) {
    api.session.set({ id: 'a', email: 'a@b.c', fullName: 'A', mfaEnabled: true, mfaPassed: true, permissions });
  }

  function create(): ComponentFixture<UserUsageComponent> {
    const f = TestBed.createComponent(UserUsageComponent);
    f.detectChanges();
    return f;
  }

  const text = (f: ComponentFixture<UserUsageComponent>) => (f.nativeElement as HTMLElement).textContent ?? '';
  const tabs = (f: ComponentFixture<UserUsageComponent>) =>
    Array.from((f.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('[role=tab]'));

  it('shows both tabs to a role with both permissions and loads AI cost first', () => {
    signIn(['AI_READ', 'USERS_READ']);
    const f = create();
    expect(tabs(f).length).toBe(2);
    const req = http.expectOne(r => r.url === COSTS);
    expect(req.request.params.get('days')).toBe('30');
    expect(text(f)).toContain('Yuklanmoqda');
    req.flush([cost('u1', 0.1234), cost('u2', 0.0001)]);
    f.detectChanges();
    const t = text(f);
    expect(t).toContain('$0.1234');
    expect(t).toContain('$0.0001');
    expect(t).toContain('Jami (2 ta foydalanuvchi)');
    expect((f.nativeElement as HTMLElement).querySelector('.total-cost')?.textContent).toContain('$0.1235');
  });

  it('reloads AI cost for the chosen period', () => {
    signIn(['AI_READ']);
    const f = create();
    http.expectOne(r => r.url === COSTS).flush([]);
    f.detectChanges();
    expect(text(f)).toContain('Bu davrda AI soʻrovlari yoʻq');
    expect((f.nativeElement as HTMLElement).querySelector('tfoot')).toBeNull();
    const ninety = Array.from((f.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('button.period'))
      .find(b => b.textContent?.includes('90'))!;
    ninety.click();
    const req = http.expectOne(r => r.url === COSTS);
    expect(req.request.params.get('days')).toBe('90');
    req.flush([cost('u1', 1)]);
    f.detectChanges();
    expect(text(f)).toContain('$1.0000');
  });

  it('shows an AI cost error instead of an empty table', () => {
    signIn(['AI_READ']);
    const f = create();
    http.expectOne(r => r.url === COSTS).flush({ detail: 'Ruxsat yoʻq' }, { status: 403, statusText: 'Forbidden' });
    f.detectChanges();
    expect((f.nativeElement as HTMLElement).querySelector('[role=alert]')?.textContent).toContain('Ruxsat yoʻq');
  });

  it('opens only the push tab for a role without AI_READ and never calls the AI endpoint', () => {
    signIn(['USERS_READ']);
    const f = create();
    expect(tabs(f).map(b => b.id)).toEqual(['tab-push']);
    http.expectNone(r => r.url === COSTS);
    http.expectOne(r => r.url === PUSH).flush([]);
    f.detectChanges();
    expect(text(f)).toContain('Foydalanuvchi topilmadi');
    expect(f.componentInstance.openTab('ai')).toBeUndefined();
    expect(f.componentInstance.tab()).toBe('push');
  });

  it('highlights users with devices but no token and users with failed pushes', () => {
    signIn(['USERS_READ']);
    const f = create();
    http.expectOne(r => r.url === PUSH).flush([
      push('ok'),
      push('notoken', { devices: 2, devicesWithToken: 0 }),
      push('failing', { failedLast7d: 3 }),
      push('nodevice', { devices: 0, devicesWithToken: 0, platforms: [] })
    ]);
    f.detectChanges();
    const rows = Array.from((f.nativeElement as HTMLElement).querySelectorAll<HTMLTableRowElement>('tr.push-row'));
    expect(rows.length).toBe(4);
    expect(rows.map(r => r.classList.contains('warn-no-token'))).toEqual([false, true, false, false]);
    expect(rows.map(r => r.classList.contains('warn-failed'))).toEqual([false, false, true, false]);
    expect(rows[1].textContent).toContain('Push token yoʻq');
  });

  it('searches push status by email', () => {
    signIn(['USERS_READ']);
    const f = create();
    http.expectOne(r => r.url === PUSH).flush([]);
    f.componentInstance.query.set('ali@');
    f.componentInstance.loadPush();
    const req = http.expectOne(r => r.url === PUSH);
    expect(req.request.params.get('q')).toBe('ali@');
    req.flush({}, { status: 500, statusText: 'Server Error' });
    f.detectChanges();
    expect((f.nativeElement as HTMLElement).querySelector('[role=alert]')?.textContent).toContain('500');
  });

  it('loads push data lazily when the admin switches tabs', () => {
    signIn(['AI_READ', 'USERS_READ']);
    const f = create();
    http.expectOne(r => r.url === COSTS).flush([]);
    http.expectNone(r => r.url === PUSH);
    f.componentInstance.openTab('push');
    http.expectOne(r => r.url === PUSH).flush([push('u1')]);
    f.detectChanges();
    expect(text(f)).toContain('u1@x.uz');
    f.componentInstance.openTab('ai');
    http.expectNone(r => r.url === COSTS);
  });
});
