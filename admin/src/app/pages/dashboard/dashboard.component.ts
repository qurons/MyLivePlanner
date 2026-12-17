import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { NgxEchartsDirective } from 'ngx-echarts';
import type { EChartsOption } from 'echarts';
import { AdminApiService } from '../../core/admin-api.service';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CommonModule, NgxEchartsDirective],
  template: `
    <div class="page-head">
      <div>
        <h1>Dashboard</h1>
        <p class="subtitle">Mahsulot, obuna va AI koʻrsatkichlari · 23-noyabr 2026</p>
      </div>
      <span class="ufq-badge ufq-badge--sun">Oxirgi 30 kun</span>
    </div>

    <div class="kpi-grid">
      <div class="ufq-card kpi">
        <div class="kpi-label">DAU</div>
        <div class="kpi-val">{{ dau() }}</div>
        <div class="kpi-delta pos">+6,2% oyiga</div>
      </div>
      <div class="ufq-card kpi">
        <div class="kpi-label">MAU</div>
        <div class="kpi-val">{{ mau() }}</div>
        <div class="kpi-delta pos">+11,4% oyiga</div>
      </div>
      <div class="ufq-card kpi">
        <div class="kpi-label">Premium obunachilar</div>
        <div class="kpi-val">{{ premiumCount() }}</div>
        <div class="kpi-delta">{{ conversion() }} konversiya</div>
      </div>
      <div class="ufq-card kpi">
        <div class="kpi-label">MRR</div>
        <div class="kpi-val">{{ mrrLabel() }}</div>
        <div class="kpi-delta pos">+8,1% oyiga</div>
      </div>
      <div class="ufq-card kpi">
        <div class="kpi-label">AI xarajati · noyabr</div>
        <div class="kpi-val">\${{ aiCost() }}</div>
        <div class="kpi-delta warn">byudjetning {{ aiBudgetPct() }}%</div>
      </div>
    </div>

    <div class="grid-2">
      <div class="ufq-card">
        <div class="card-head">
          <h3>Kunlik faol foydalanuvchilar · 30 kun</h3>
          <span class="ufq-badge ufq-badge--teal">+14,5%</span>
        </div>
        <div echarts [options]="dauChartOptions" class="chart-box"></div>
      </div>

      <div class="ufq-card">
        <div class="card-head">
          <h3>Onboarding funnel · noyabr</h3>
        </div>
        <div class="funnel-list">
          @for (step of funnel; track step.label) {
            <div class="funnel-row">
              <div class="funnel-meta">
                <span>{{ step.label }}</span>
                <strong>{{ step.count }} ({{ step.pct }}%)</strong>
              </div>
              <div class="bar-track">
                <div class="bar-fill" [style.width.%]="step.pct"></div>
              </div>
            </div>
          }
        </div>
      </div>
    </div>

    <div class="grid-2">
      <div class="ufq-card">
        <div class="card-head"><h3>Retention kogortalari</h3></div>
        <table class="data-table">
          <thead>
            <tr><th>Kogorta</th><th>D1</th><th>D7</th><th>D14</th><th>D30</th></tr>
          </thead>
          <tbody>
            @for (row of cohorts; track row.week) {
              <tr>
                <td>{{ row.week }}</td>
                <td><span class="coh-pill">{{ row.d1 }}</span></td>
                <td><span class="coh-pill">{{ row.d7 }}</span></td>
                <td><span class="coh-pill">{{ row.d14 }}</span></td>
                <td><span class="coh-pill">{{ row.d30 }}</span></td>
              </tr>
            }
          </tbody>
        </table>
      </div>

      <div class="ufq-card">
        <div class="card-head"><h3>AI soʻrovlar · funksiya boʻyicha</h3></div>
        <div class="funnel-list">
          @for (item of aiBreakdown; track item.name) {
            <div class="funnel-row">
              <div class="funnel-meta">
                <span>{{ item.name }}</span>
                <strong>{{ item.pct }}%</strong>
              </div>
              <div class="bar-track">
                <div class="bar-fill bar-fill--sun" [style.width.%]="item.pct"></div>
              </div>
            </div>
          }
        </div>
      </div>
    </div>
  `,
  styles: [`
    .page-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 18px; }
    h1 { margin: 0; font-size: 24px; }
    .subtitle { margin: 4px 0 0; color: var(--mlp-ink-2); font-size: 13px; }
    .kpi-grid { display: grid; grid-template-columns: repeat(5, minmax(0, 1fr)); gap: 14px; margin-bottom: 16px; }
    .kpi-label { font-size: 12px; color: var(--mlp-ink-2); }
    .kpi-val { font-size: 22px; font-weight: 700; margin: 6px 0 4px; }
    .kpi-delta { font-size: 12px; color: var(--mlp-ink-2); }
    .kpi-delta.pos { color: var(--mlp-teal); font-weight: 600; }
    .kpi-delta.warn { color: var(--mlp-sun-dark); font-weight: 600; }
    .grid-2 { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; margin-bottom: 16px; }
    .card-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
    .card-head h3 { margin: 0; font-size: 15px; }
    .chart-box { height: 240px; width: 100%; }
    .funnel-list { display: flex; flex-direction: column; gap: 12px; }
    .funnel-meta { display: flex; justify-content: space-between; font-size: 13px; margin-bottom: 4px; }
    .bar-track { height: 8px; background: var(--mlp-line); border-radius: 999px; overflow: hidden; }
    .bar-fill { height: 100%; background: var(--mlp-teal); border-radius: 999px; }
    .bar-fill--sun { background: var(--mlp-sun); }
    .data-table { width: 100%; border-collapse: collapse; font-size: 13px; }
    .data-table th, .data-table td { text-align: left; padding: 8px 6px; border-bottom: 1px solid var(--mlp-line); }
    .coh-pill { padding: 2px 8px; border-radius: 6px; background: rgba(31, 122, 107, 0.12); color: var(--mlp-teal); font-weight: 600; }
    @media (max-width: 1180px) { .kpi-grid { grid-template-columns: repeat(2, 1fr); } .grid-2 { grid-template-columns: 1fr; } }
  `]
})
export class DashboardComponent implements OnInit {
  private readonly api = inject(AdminApiService);

  readonly dau = signal('12 480');
  readonly mau = signal('48 900');
  readonly premiumCount = signal('2 310');
  readonly conversion = signal('4,7%');
  readonly mrrLabel = signal('66,9 mln soʻm');
  readonly aiCost = signal('1 284');
  readonly aiBudgetPct = signal('64');

  readonly funnel = [
    { label: 'Ilovani oʻrnatdi', count: '10 000', pct: 100 },
    { label: 'Onboardingni tugatdi', count: '7 300', pct: 73 },
    { label: 'Birinchi maqsad', count: '6 100', pct: 61 },
    { label: 'Birinchi haftalik reja', count: '4 400', pct: 44 },
    { label: 'Premium', count: '470', pct: 4.7 }
  ];

  readonly cohorts = [
    { week: '40-hafta', d1: '62%', d7: '41%', d14: '33%', d30: '24%' },
    { week: '41-hafta', d1: '64%', d7: '43%', d14: '34%', d30: '25%' },
    { week: '42-hafta', d1: '61%', d7: '40%', d14: '32%', d30: '23%' },
    { week: '43-hafta', d1: '66%', d7: '45%', d14: '36%', d30: '—' },
    { week: '44-hafta', d1: '68%', d7: '47%', d14: '—', d30: '—' }
  ];

  readonly aiBreakdown = [
    { name: 'AI murabbiy chat', pct: 41 },
    { name: 'Tabiiy til parseri', pct: 27 },
    { name: 'Haftalik reja', pct: 12 },
    { name: 'Maqsad dekompozitsiyasi', pct: 9 },
    { name: 'Kunlik maslahat', pct: 7 }
  ];

  readonly dauChartOptions: EChartsOption = {
    tooltip: { trigger: 'axis' },
    grid: { left: 42, right: 16, top: 18, bottom: 26 },
    xAxis: { type: 'category', data: ['24-okt', '31-okt', '7-noy', '14-noy', '21-noy', '23-noy'] },
    yAxis: { type: 'value', min: 9500 },
    series: [{
      type: 'line',
      smooth: true,
      data: [10200, 10850, 11100, 11640, 12150, 12480],
      lineStyle: { color: '#1F7A6B', width: 3 },
      itemStyle: { color: '#1F7A6B' },
      areaStyle: { color: 'rgba(31, 122, 107, 0.14)' }
    }]
  };

  ngOnInit(): void {
    this.api.loadDashboardMetrics().subscribe(m => {
      if (m) {
        this.api.backendConnected.set(true);
        if (m.activeUsers > 0) this.dau.set(String(m.activeUsers));
        if (m.premiumSubscribers > 0) this.premiumCount.set(String(m.premiumSubscribers));
      }
    });
  }
}
