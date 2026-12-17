import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AdminApiService, AdminUserMeta } from '../../core/admin-api.service';
import { apiErrorMessage } from '../../core/api-error';

@Component({
  selector: 'app-users',
  standalone: true,
  imports: [FormsModule, DatePipe],
  template: `
    <div class="page-head">
      <div>
        <h1>Foydalanuvchilar</h1>
        <p class="subtitle">Faqat meta-maʼlumot: shaxsiy kontent koʻrsatilmaydi</p>
      </div>
    </div>

    <form class="ufq-card toolbar" (ngSubmit)="search(0)">
      <input class="input" name="q" [(ngModel)]="query" placeholder="Email, telefon yoki ID" />
      <select class="input" name="plan" [(ngModel)]="plan">
        <option value="">Tarif: barchasi</option>
        <option value="FREE">Free</option>
        <option value="PREMIUM">Premium</option>
      </select>
      <select class="input" name="status" [(ngModel)]="status">
        <option value="">Holat: barchasi</option>
        <option value="ACTIVE">Faol</option>
        <option value="BLOCKED">Bloklangan</option>
      </select>
      <button class="btn btn--accent" type="submit">Qidirish</button>
    </form>

    @if (error()) { <div class="error-box" role="alert">{{ error() }}</div> }

    <div class="users-layout">
      <div class="ufq-card">
        <table class="data-table">
          <thead><tr><th>ID</th><th>Aloqa</th><th>Tarif</th><th>Holat</th><th>Roʻyxatdan oʻtgan</th></tr></thead>
          <tbody>
            @for (u of users(); track u.id) {
              <tr class="clickable" (click)="select(u)" [class.selected]="selected()?.id === u.id">
                <td class="muted">{{ u.id }}</td>
                <td>{{ u.email || u.maskedPhone || '—' }}</td>
                <td>{{ u.plan || 'FREE' }}</td>
                <td><span class="ufq-badge" [class.ufq-badge--red]="u.status === 'BLOCKED'" [class.ufq-badge--teal]="u.status === 'ACTIVE'">{{ u.status }}</span></td>
                <td class="muted">{{ u.createdAt | date: 'yyyy-MM-dd HH:mm' }}</td>
              </tr>
            } @empty {
              <tr><td colspan="5" class="empty">{{ loading() ? 'Yuklanmoqda…' : 'Foydalanuvchi topilmadi' }}</td></tr>
            }
          </tbody>
        </table>
        <div class="pager">
          <button class="btn" (click)="search(page() - 1)" [disabled]="page() === 0">Oldingi</button>
          <span class="muted">Sahifa {{ page() + 1 }}</span>
          <button class="btn" (click)="search(page() + 1)" [disabled]="users().length < pageSize">Keyingi</button>
        </div>
      </div>

      @if (selected(); as u) {
        <div class="ufq-card">
          <h3 style="margin-top: 0">{{ u.email || u.maskedPhone || u.id }}</h3>
          <p class="muted">{{ u.id }}</p>
          <label class="label" for="reason">Sabab (audit log uchun majburiy)</label>
          <textarea id="reason" class="input" rows="3" [(ngModel)]="reason" placeholder="Masalan: mijoz murojaati #412"></textarea>
          @if (actionError()) { <div class="error-box" role="alert">{{ actionError() }}</div> }
          @if (actionOk()) { <div class="ok-box">{{ actionOk() }}</div> }
          <div class="actions">
            <button class="btn btn--teal" (click)="grantPremium(u)" [disabled]="busy()">30 kun Premium berish</button>
            @if (u.status === 'BLOCKED') {
              <button class="btn" (click)="setBlocked(u, false)" [disabled]="busy()">Blokdan chiqarish</button>
            } @else {
              <button class="btn btn--red" (click)="setBlocked(u, true)" [disabled]="busy()">Bloklash</button>
            }
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .toolbar { display: grid; grid-template-columns: 2fr 1fr 1fr auto; gap: 12px; margin-bottom: 16px; }
    .users-layout { display: grid; grid-template-columns: 1fr 320px; gap: 16px; align-items: start; }
    .actions { display: flex; flex-direction: column; gap: 8px; margin-top: 12px; }
    .pager { display: flex; gap: 12px; align-items: center; justify-content: flex-end; margin-top: 12px; }
    @media (max-width: 1180px) { .users-layout, .toolbar { grid-template-columns: 1fr; } }
  `]
})
export class UsersComponent implements OnInit {
  private readonly api = inject(AdminApiService);
  readonly pageSize = 20;

  readonly query = signal('');
  readonly plan = signal('');
  readonly status = signal('');
  readonly page = signal(0);
  readonly users = signal<AdminUserMeta[]>([]);
  readonly loading = signal(false);
  readonly error = signal('');

  readonly selected = signal<AdminUserMeta | null>(null);
  readonly reason = signal('');
  readonly busy = signal(false);
  readonly actionError = signal('');
  readonly actionOk = signal('');

  ngOnInit() { this.search(0); }

  search(page: number) {
    this.error.set('');
    this.loading.set(true);
    this.page.set(Math.max(0, page));
    this.api.users({ q: this.query().trim(), plan: this.plan(), status: this.status(), page: this.page(), size: this.pageSize })
      .subscribe({
        next: list => { this.loading.set(false); this.users.set(list); },
        error: err => { this.loading.set(false); this.error.set(apiErrorMessage(err)); }
      });
  }

  select(u: AdminUserMeta) {
    this.selected.set(u);
    this.actionError.set('');
    this.actionOk.set('');
  }

  grantPremium(u: AdminUserMeta) {
    this.run(this.api.grantPremium(u.id, 30, this.reason().trim()), '30 kunlik Premium berildi');
  }

  setBlocked(u: AdminUserMeta, blocked: boolean) {
    this.run(this.api.setUserBlocked(u.id, blocked, this.reason().trim()), blocked ? 'Foydalanuvchi bloklandi' : 'Blokdan chiqarildi');
  }

  private run(call: ReturnType<AdminApiService['grantPremium']>, okText: string) {
    this.actionError.set('');
    this.actionOk.set('');
    if (!this.reason().trim()) {
      this.actionError.set('Sababni yozing: u audit logga tushadi.');
      return;
    }
    this.busy.set(true);
    call.subscribe({
      next: () => {
        this.busy.set(false);
        this.actionOk.set(okText);
        this.reason.set('');
        this.search(this.page());
        this.selected.set(null);
      },
      error: err => { this.busy.set(false); this.actionError.set(apiErrorMessage(err)); }
    });
  }
}
