import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { AdminApiService } from './core/admin-api.service';

describe('Admin App & Service', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideHttpClient(), provideRouter([])]
    }).compileComponents();
  });

  it('should create the admin shell', () => {
    const fixture = TestBed.createComponent(App);
    const app = fixture.componentInstance;
    expect(app).toBeTruthy();
  });

  it('should update user status and record audit log on block', () => {
    const api = TestBed.inject(AdminApiService);
    const initialLogs = api.auditLogs().length;
    api.toggleUserBlock('u_8f21a', true, 'Test block').subscribe();
    const updated = api.users().find(u => u.id === 'u_8f21a');
    expect(updated?.status).toBe('BLOCKED');
    expect(api.auditLogs().length).toBe(initialLogs + 1);
  });

  it('should toggle authentication session state cleanly', () => {
    const api = TestBed.inject(AdminApiService);
    api.setSessionToken('jwt-demo-token');
    expect(api.isAuthenticated()).toBe(true);
    api.logout();
    expect(api.isAuthenticated()).toBe(false);
  });
});
