import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AdminAccount, AdminApiService, AdminRoleInfo } from '../../core/admin-api.service';
import { apiErrorMessage } from '../../core/api-error';

@Component({
  selector: 'app-admins',
  standalone: true,
  imports: [DatePipe, FormsModule],
  template: `
    <div class="page-head">
      <div>
        <h1>Adminlar</h1>
        <p class="subtitle">Admin hisoblari, rollar va ikki bosqichli tasdiqlash</p>
      </div>
      <button class="btn" (click)="load()">Yangilash</button>
    </div>
    @if (error()) { <div class="error-box" role="alert">{{ error() }}</div> }
    @if (notice()) { <div class="ufq-card" role="status">{{ notice() }}</div> }

    <div class="ufq-card">
      <h3 style="margin-top: 0">Yangi admin</h3>
      <form class="admin-form" (ngSubmit)="create()">
        <label>Email <input name="email" type="email" required [(ngModel)]="form.email" /></label>
        <label>Ism <input name="fullName" [(ngModel)]="form.fullName" /></label>
        <label>Rol
          <select name="role" [(ngModel)]="form.role">
            @for (r of roles(); track r.code) { <option [value]="r.code">{{ r.name }}</option> }
          </select>
        </label>
        <label>Vaqtinchalik parol (12+ belgi)
          <input name="password" type="password" minlength="12" required autocomplete="new-password" [(ngModel)]="form.password" />
        </label>
        <button class="btn btn--teal" type="submit" [disabled]="busy()">Qoʻshish</button>
      </form>
      <p class="muted">Parolni yangi adminga xavfsiz yoʻl bilan bering. Birinchi kirishda u autentifikator ilovasini ulaydi.</p>
    </div>

    <div class="ufq-card">
      <table class="data-table">
        <thead><tr><th>Admin</th><th>Rol</th><th>Holat</th><th>2FA</th><th>Qoʻshilgan</th><th></th></tr></thead>
        <tbody>
          @for (a of admins(); track a.id) {
            <tr>
              <td><strong>{{ a.fullName }}</strong><div class="muted">{{ a.email }}</div></td>
              <td>
                @if (isSelf(a)) { {{ a.role }} } @else {
                  <select [value]="a.role" (change)="changeRole(a, $any($event.target).value)" [disabled]="busy()">
                    @for (r of roles(); track r.code) { <option [value]="r.code">{{ r.name }}</option> }
                  </select>
                }
              </td>
              <td><span class="ufq-badge" [class.ufq-badge--neutral]="!a.active">{{ a.active ? 'Faol' : 'Oʻchirilgan' }}</span></td>
              <td>{{ a.mfaEnabled ? 'Yoqilgan' : 'Yoʻq' }}</td>
              <td class="muted">{{ a.createdAt | date: 'yyyy-MM-dd' }}</td>
              <td class="actions">
                @if (!isSelf(a)) {
                  <button class="btn" (click)="toggleActive(a)" [disabled]="busy()">{{ a.active ? 'Oʻchirish' : 'Yoqish' }}</button>
                  @if (a.mfaEnabled) { <button class="btn" (click)="resetMfa(a)" [disabled]="busy()">2FA'ni tiklash</button> }
                } @else { <span class="muted">Siz</span> }
              </td>
            </tr>
          } @empty {
            <tr><td colspan="6" class="empty">Admin yoʻq</td></tr>
          }
        </tbody>
      </table>
    </div>
  `,
  styles: [`
    .admin-form { display: grid; grid-template-columns: repeat(auto-fit, minmax(180px, 1fr)); gap: 12px; align-items: end; }
    .admin-form label { display: flex; flex-direction: column; gap: 4px; font-size: 13px; }
    .actions { display: flex; gap: 8px; flex-wrap: wrap; }
  `]
})
export class AdminsComponent implements OnInit {
  private readonly api = inject(AdminApiService);
  readonly admins = signal<AdminAccount[]>([]);
  readonly roles = signal<AdminRoleInfo[]>([]);
  readonly error = signal<string | null>(null);
  readonly notice = signal<string | null>(null);
  readonly busy = signal(false);
  form = { email: '', fullName: '', role: 'SUPPORT', password: '' };

  ngOnInit() {
    this.load();
  }

  load() {
    this.error.set(null);
    this.api.adminRoles().subscribe({ next: r => this.roles.set(r), error: e => this.error.set(apiErrorMessage(e)) });
    this.api.admins().subscribe({ next: a => this.admins.set(a), error: e => this.error.set(apiErrorMessage(e)) });
  }

  isSelf(a: AdminAccount) {
    return a.id === this.api.session()?.id;
  }

  create() {
    this.run(this.api.createAdmin(this.form), a => {
      this.notice.set(`${a.email} qoʻshildi`);
      this.form = { email: '', fullName: '', role: 'SUPPORT', password: '' };
    });
  }

  changeRole(a: AdminAccount, role: string) {
    this.run(this.api.updateAdmin(a.id, { role }), () => this.notice.set(`${a.email}: rol ${role}`));
  }

  toggleActive(a: AdminAccount) {
    if (a.active && !confirm(`${a.email} hisobini oʻchirasizmi? Uning sessiyasi darhol tugaydi.`)) return;
    this.run(this.api.updateAdmin(a.id, { active: !a.active }), () => this.notice.set(`${a.email}: holat oʻzgardi`));
  }

  resetMfa(a: AdminAccount) {
    if (!confirm(`${a.email} uchun 2FA tiklansinmi? Keyingi kirishda u yangi kalit ulaydi.`)) return;
    this.run(this.api.resetAdminMfa(a.id), () => this.notice.set(`${a.email}: 2FA tiklandi`));
  }

  private run<T>(obs: import('rxjs').Observable<T>, done: (v: T) => void) {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    obs.subscribe({
      next: v => { this.busy.set(false); done(v); this.load(); },
      error: e => { this.busy.set(false); this.error.set(apiErrorMessage(e)); this.load(); }
    });
  }
}
