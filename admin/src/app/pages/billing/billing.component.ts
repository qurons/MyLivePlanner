import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { AdminApiService, SubscriptionSummary } from '../../core/admin-api.service';
import { apiErrorMessage } from '../../core/api-error';

@Component({
  selector: 'app-billing',
  standalone: true,
  imports: [DatePipe],
  template: `
    <div class="page-head">
      <div>
        <h1>Obunalar</h1>
        <p class="subtitle">Soʻnggi obunalar (Google Play tomonidan tasdiqlangan)</p>
      </div>
      <button class="btn" (click)="load()">Yangilash</button>
    </div>
    @if (error()) { <div class="error-box" role="alert">{{ error() }}</div> }
    <div class="ufq-card">
      <table class="data-table">
        <thead><tr><th>Foydalanuvchi</th><th>Provayder</th><th>Holat</th><th>Davr tugashi</th></tr></thead>
        <tbody>
          @for (s of subs(); track s.id) {
            <tr>
              <td class="muted">{{ s.userId }}</td>
              <td>{{ s.provider }}</td>
              <td><span class="ufq-badge" [class.ufq-badge--teal]="s.status === 'ACTIVE'" [class.ufq-badge--neutral]="s.status !== 'ACTIVE'">{{ s.status }}</span></td>
              <td class="muted">{{ s.currentPeriodEnd ? (s.currentPeriodEnd | date: 'yyyy-MM-dd HH:mm') : '—' }}</td>
            </tr>
          } @empty {
            <tr><td colspan="4" class="empty">{{ loaded() ? 'Hozircha obuna yoʻq' : 'Yuklanmoqda…' }}</td></tr>
          }
        </tbody>
      </table>
    </div>
  `
})
export class BillingComponent implements OnInit {
  private readonly api = inject(AdminApiService);
  readonly subs = signal<SubscriptionSummary[]>([]);
  readonly loaded = signal(false);
  readonly error = signal('');

  ngOnInit() { this.load(); }

  load() {
    this.error.set('');
    this.api.subscriptions().subscribe({
      next: s => { this.subs.set(s); this.loaded.set(true); },
      error: err => { this.loaded.set(true); this.error.set(apiErrorMessage(err)); }
    });
  }
}
