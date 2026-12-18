import { Component, OnInit, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { AdminApiService, DashboardMetrics, ProductMetrics } from '../../core/admin-api.service';
import { apiErrorMessage } from '../../core/api-error';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [DecimalPipe],
  template: `
    <div class="page-head">
      <div>
        <h1>Dashboard</h1>
        <p class="subtitle">Serverdan olingan joriy koʻrsatkichlar</p>
      </div>
      <button class="btn" (click)="load()">Yangilash</button>
    </div>
    @if (error()) { <div class="error-box" role="alert">{{ error() }}</div> }
    @if (m(); as m) {
      <div class="kpi-grid">
        <div class="ufq-card"><div class="kpi-label">Faol foydalanuvchilar</div><div class="kpi-val">{{ m.activeUsers | number }}</div></div>
        <div class="ufq-card"><div class="kpi-label">Premium obunachilar</div><div class="kpi-val">{{ m.premiumSubscribers | number }}</div></div>
        <div class="ufq-card"><div class="kpi-label">MRR</div><div class="kpi-val">{{ m.mrrUzs | number: '1.0-0' }}</div></div>
        <div class="ufq-card"><div class="kpi-label">AI soʻrovlari · shu oy</div><div class="kpi-val">{{ m.aiRequestsMonth | number }}</div></div>
        <div class="ufq-card">
          <div class="kpi-label">AI xarajati · shu oy</div>
          <div class="kpi-val">\${{ m.aiCostUsdMonth | number: '1.2-2' }}</div>
          <div class="muted">byudjet \${{ m.aiBudgetUsd | number: '1.0-0' }}</div>
        </div>
      </div>
    } @else if (!error()) {
      <div class="empty">Yuklanmoqda…</div>
    }
    @if (p(); as p) {
      <h2>Mahsulot koʻrsatkichlari</h2>
      <p class="subtitle">Faqat agregat sonlar: vazifa, maqsad, qayd yoki pul mazmuni yigʻilmaydi</p>
      <div class="kpi-grid">
        <div class="ufq-card"><div class="kpi-label">DAU / WAU / MAU</div><div class="kpi-val">{{ p.product.dau | number }} / {{ p.product.wau | number }} / {{ p.product.mau | number }}</div></div>
        <div class="ufq-card">
          <div class="kpi-label">Aktivatsiya · 30 kun</div>
          <div class="kpi-val">{{ rate(p.product.activationRate) }}</div>
          <div class="muted">{{ p.product.signups30d | number }} ta yangi foydalanuvchi</div>
        </div>
        <div class="ufq-card"><div class="kpi-label">Retention D1 / D7 / D30</div><div class="kpi-val">{{ rate(p.product.retentionD1) }} / {{ rate(p.product.retentionD7) }} / {{ rate(p.product.retentionD30) }}</div></div>
        <div class="ufq-card">
          <div class="kpi-label">Bajarilgan vazifalar · 7 kun</div>
          <div class="kpi-val">{{ p.product.tasksCompleted7d | number }}</div>
          <div class="muted">WAU boshiga {{ p.product.tasksCompletedPerWau ?? '—' }}</div>
        </div>
        <div class="ufq-card"><div class="kpi-label">AI soʻrov · MAU boshiga</div><div class="kpi-val">{{ p.aiRequestsPerMau ?? '—' }}</div></div>
      </div>
    }
  `
})
export class DashboardComponent implements OnInit {
  private readonly api = inject(AdminApiService);
  readonly m = signal<DashboardMetrics | null>(null);
  readonly p = signal<ProductMetrics | null>(null);
  readonly error = signal('');

  rate(v: number | null): string {
    return v === null ? '—' : Math.round(v * 100) + '%';
  }

  ngOnInit() { this.load(); }

  load() {
    this.error.set('');
    this.api.dashboardMetrics().subscribe({
      next: m => this.m.set(m),
      error: err => this.error.set(apiErrorMessage(err))
    });
    this.api.productMetrics().subscribe({ next: p => this.p.set(p), error: () => this.p.set(null) });
  }
}
