import { Component, OnInit, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { AdminApiService, DashboardMetrics } from '../../core/admin-api.service';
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
  `
})
export class DashboardComponent implements OnInit {
  private readonly api = inject(AdminApiService);
  readonly m = signal<DashboardMetrics | null>(null);
  readonly error = signal('');

  ngOnInit() { this.load(); }

  load() {
    this.error.set('');
    this.api.dashboardMetrics().subscribe({
      next: m => this.m.set(m),
      error: err => this.error.set(apiErrorMessage(err))
    });
  }
}
