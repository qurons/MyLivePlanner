import { Component, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AdminApiService, AdminUserMeta } from '../../core/admin-api.service';

@Component({
  selector: 'app-users',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="page-head">
      <div>
        <h1>Foydalanuvchilar</h1>
        <p class="subtitle">48 912 ta roʻyxatdan oʻtgan · Shaxsiy kontent koʻrsatilmaydi (privacy by design)</p>
      </div>
      <button class="btn-outline" (click)="exportCsv()">CSV eksport</button>
    </div>

    <div class="ufq-card toolbar">
      <input class="input" type="text" [(ngModel)]="query" placeholder="Foydalanuvchi, telefon yoki ID qidirish..." />
      <select class="input" [(ngModel)]="planFilter">
        <option value="">Tarif: barchasi</option>
        <option value="PREMIUM">Premium</option>
        <option value="FREE">Free</option>
        <option value="TRIAL">Sinov</option>
      </select>
      <select class="input" [(ngModel)]="statusFilter">
        <option value="">Holat: barchasi</option>
        <option value="ACTIVE">Faol</option>
        <option value="INACTIVE">Faol emas</option>
        <option value="BLOCKED">Bloklangan</option>
      </select>
    </div>

    <div class="users-layout">
      <div class="ufq-card table-wrap">
        <table class="data-table">
          <thead>
            <tr>
              <th>Foydalanuvchi</th>
              <th>Telefon</th>
              <th>Tarif</th>
              <th>Til</th>
              <th>Qurilma</th>
              <th>Oxirgi faollik</th>
              <th>AI limit</th>
              <th>Holat</th>
            </tr>
          </thead>
          <tbody>
            @for (u of filteredUsers(); track u.id) {
              <tr (click)="selectedUser.set(u)" [class.selected]="selectedUser()?.id === u.id">
                <td><strong>{{ u.name }}</strong><div class="muted">{{ u.id }}</div></td>
                <td>{{ u.maskedPhone }}</td>
                <td>
                  <span class="ufq-badge" [class.ufq-badge--sun]="u.plan === 'PREMIUM'" [class.ufq-badge--neutral]="u.plan !== 'PREMIUM'">
                    {{ u.plan }}
                  </span>
                </td>
                <td>{{ u.locale }}</td>
                <td>{{ u.device }}</td>
                <td>{{ u.lastActive }}</td>
                <td>{{ u.aiUsage }}</td>
                <td>
                  <span class="ufq-badge"
                    [class.ufq-badge--teal]="u.status === 'ACTIVE'"
                    [class.ufq-badge--red]="u.status === 'BLOCKED'"
                    [class.ufq-badge--neutral]="u.status === 'INACTIVE'">
                    {{ u.status }}
                  </span>
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>

      @if (selectedUser(); as u) {
        <div class="ufq-card drawer">
          <h3>{{ u.name }}</h3>
          <p class="muted">{{ u.id }} · {{ u.maskedPhone }}</p>
          <div class="meta-row"><span>Tarif:</span><strong>{{ u.plan }}</strong></div>
          <div class="meta-row"><span>Qurilma:</span><strong>{{ u.device }}</strong></div>
          <div class="meta-row"><span>AI sarfi:</span><strong>{{ u.aiUsage }}</strong></div>
          <div class="meta-row"><span>Holat:</span><strong>{{ u.status }}</strong></div>

          <hr />
          <label class="label">Amal sababi (audit log uchun majburiy):</label>
          <textarea class="input" rows="3" [(ngModel)]="actionReason" placeholder="Masalan: Mijoz murojaati #412"></textarea>

          <div class="actions">
            <button class="btn-teal" (click)="grantPremium(u)">30 kun Premium berish</button>
            @if (u.status === 'BLOCKED') {
              <button class="btn-outline" (click)="setBlocked(u, false)">Blokdan chiqarish</button>
            } @else {
              <button class="btn-red" (click)="setBlocked(u, true)">Bloklash</button>
            }
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .page-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 16px; }
    h1 { margin: 0; font-size: 24px; }
    .subtitle { margin: 4px 0 0; color: var(--mlp-ink-2); font-size: 13px; }
    .toolbar { display: grid; grid-template-columns: 2fr 1fr 1fr; gap: 12px; margin-bottom: 16px; }
    .input { width: 100%; padding: 9px 12px; border-radius: 10px; border: 1px solid var(--mlp-line); background: var(--mlp-paper); color: var(--mlp-ink); font-size: 13px; }
    .users-layout { display: grid; grid-template-columns: 1fr 320px; gap: 16px; align-items: start; }
    .data-table { width: 100%; border-collapse: collapse; font-size: 13px; }
    .data-table th, .data-table td { text-align: left; padding: 10px 8px; border-bottom: 1px solid var(--mlp-line); }
    .data-table tbody tr { cursor: pointer; }
    .data-table tbody tr.selected { background: rgba(232, 100, 60, 0.08); }
    .muted { font-size: 12px; color: var(--mlp-ink-2); }
    .drawer h3 { margin: 0 0 4px; }
    .meta-row { display: flex; justify-content: space-between; padding: 6px 0; font-size: 13px; }
    .label { display: block; font-size: 12px; color: var(--mlp-ink-2); margin: 8px 0 6px; }
    .actions { display: flex; flex-direction: column; gap: 8px; margin-top: 12px; }
    .btn-teal, .btn-red, .btn-outline { border-radius: 999px; padding: 10px 14px; font-weight: 600; cursor: pointer; font-size: 13px; }
    .btn-teal { border: none; background: var(--mlp-teal); color: #fff; }
    .btn-red { border: none; background: var(--mlp-red); color: #fff; }
    .btn-outline { border: 1px solid var(--mlp-line); background: var(--mlp-card); color: var(--mlp-ink); }
    @media (max-width: 1180px) { .users-layout { grid-template-columns: 1fr; } .toolbar { grid-template-columns: 1fr; } }
  `]
})
export class UsersComponent {
  private readonly api = inject(AdminApiService);

  readonly query = signal('');
  readonly planFilter = signal('');
  readonly statusFilter = signal('');
  readonly selectedUser = signal<AdminUserMeta | null>(this.api.users()[0]);
  readonly actionReason = signal('');

  readonly filteredUsers = computed(() => {
    const q = this.query().trim().toLowerCase();
    const p = this.planFilter();
    const s = this.statusFilter();
    return this.api.users().filter(u =>
      (!q || u.name.toLowerCase().includes(q) || u.id.toLowerCase().includes(q) || u.maskedPhone.includes(q)) &&
      (!p || u.plan === p) &&
      (!s || u.status === s)
    );
  });

  grantPremium(u: AdminUserMeta) {
    const reason = this.actionReason().trim() || 'Qoʻllab-quvvatlash bonusi';
    this.api.grantPremium(u.id, 30, reason).subscribe();
    this.selectedUser.set({ ...u, plan: 'PREMIUM', aiUsage: '0/200' });
    this.actionReason.set('');
  }

  setBlocked(u: AdminUserMeta, blocked: boolean) {
    const reason = this.actionReason().trim() || (blocked ? 'Qoidabuzarlik' : 'Qayta faollashtirildi');
    this.api.toggleUserBlock(u.id, blocked, reason).subscribe();
    this.selectedUser.set({ ...u, status: blocked ? 'BLOCKED' : 'ACTIVE' });
    this.actionReason.set('');
  }

  exportCsv() {
    const rows = ['id,name,phone,plan,status', ...this.filteredUsers().map(u => `${u.id},${u.name},${u.maskedPhone},${u.plan},${u.status}`)];
    const blob = new Blob([rows.join('\n')], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'users-meta.csv';
    a.click();
    URL.revokeObjectURL(url);
  }
}
