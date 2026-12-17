import { Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { NgxEchartsDirective } from 'ngx-echarts';
import type { EChartsOption } from 'echarts';
import { AdminApiService, AiPromptItem } from '../../core/admin-api.service';

@Component({
  selector: 'app-ai-management',
  standalone: true,
  imports: [CommonModule, FormsModule, NgxEchartsDirective],
  template: `
    <div class="page-head">
      <div>
        <h1>AI boshqaruvi</h1>
        <p class="subtitle">Modellar, promptlar, limitlar va xarajat · Spring AI 2.x</p>
      </div>
      <span class="ufq-badge ufq-badge--teal">Golden set: 196 / 200 oʻtdi</span>
    </div>

    <div class="grid-2">
      <div class="ufq-card">
        <div class="card-head">
          <h3>Noyabr AI byudjeti</h3>
          <span class="ufq-badge ufq-badge--gold">64% · \$1 284 / \$2 000</span>
        </div>
        <div class="bar-track">
          <div class="bar-fill" style="width: 64%"></div>
        </div>
        <p class="subtitle" style="margin-top: 10px">
          Prognoz oy oxiriga: <strong>\$1 790</strong> · 80% da ogohlantirish · 100% da yengil modelga oʻtish
        </p>
      </div>

      <div class="ufq-card">
        <div class="card-head"><h3>Kunlik xarajat · USD (Sonnet 5.5 vs Haiku 5.5)</h3></div>
        <div echarts [options]="costChartOptions" class="chart-box"></div>
      </div>
    </div>

    <div class="grid-2">
      <div class="ufq-card">
        <div class="card-head"><h3>Prompt versiyalari va A/B test</h3></div>
        <div class="prompt-list">
          @for (p of api.prompts(); track p.id) {
            <div class="prompt-item" [class.active]="selectedPrompt().id === p.id" (click)="selectPrompt(p)">
              <div>
                <strong>{{ p.promptKey }}</strong>
                <span class="muted"> · v{{ p.version }} · {{ p.model }}</span>
              </div>
              <span class="ufq-badge ufq-badge--sun">{{ p.trafficPct }}%</span>
            </div>
          }
        </div>
      </div>

      <div class="ufq-card">
        <div class="card-head">
          <h3>System prompt tahriri · {{ selectedPrompt().promptKey }}</h3>
        </div>
        <textarea class="input" rows="5" [(ngModel)]="draftText"></textarea>
        <div class="actions">
          <button class="btn-sun" (click)="savePrompt()">Yangi versiya sifatida saqlash</button>
        </div>
      </div>
    </div>

    <div class="ufq-card">
      <div class="card-head"><h3>Model routing jadvali</h3></div>
      <table class="data-table">
        <thead>
          <tr><th>Funksiya</th><th>Asosiy model</th><th>Zaxira</th><th>p95</th><th>JSON valid</th><th>Qabul</th></tr>
        </thead>
        <tbody>
          @for (r of routing; track r.feature) {
            <tr>
              <td><strong>{{ r.feature }}</strong></td>
              <td>{{ r.primary }}</td>
              <td>{{ r.fallback }}</td>
              <td>{{ r.p95 }}</td>
              <td>{{ r.jsonValid }}</td>
              <td><span class="ufq-badge ufq-badge--teal">{{ r.acceptRate }}</span></td>
            </tr>
          }
        </tbody>
      </table>
    </div>
  `,
  styles: [`
    .page-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 16px; }
    h1 { margin: 0; font-size: 24px; }
    .subtitle { margin: 4px 0 0; color: var(--mlp-ink-2); font-size: 13px; }
    .grid-2 { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; margin-bottom: 16px; }
    .card-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
    .card-head h3 { margin: 0; font-size: 15px; }
    .bar-track { height: 10px; background: var(--mlp-line); border-radius: 999px; overflow: hidden; }
    .bar-fill { height: 100%; background: var(--mlp-sun); border-radius: 999px; }
    .chart-box { height: 190px; width: 100%; }
    .prompt-list { display: flex; flex-direction: column; gap: 8px; }
    .prompt-item { display: flex; justify-content: space-between; align-items: center; padding: 10px 12px; border: 1px solid var(--mlp-line); border-radius: 12px; cursor: pointer; }
    .prompt-item.active { border-color: var(--mlp-sun); background: rgba(232, 100, 60, 0.06); }
    .muted { color: var(--mlp-ink-2); font-size: 12px; }
    .input { width: 100%; padding: 10px 12px; border-radius: 12px; border: 1px solid var(--mlp-line); background: var(--mlp-paper); color: var(--mlp-ink); font-size: 13px; }
    .actions { margin-top: 10px; display: flex; justify-content: flex-end; }
    .btn-sun { border: none; border-radius: 999px; padding: 10px 18px; background: var(--mlp-sun); color: #fff; font-weight: 600; cursor: pointer; }
    .data-table { width: 100%; border-collapse: collapse; font-size: 13px; }
    .data-table th, .data-table td { text-align: left; padding: 10px 8px; border-bottom: 1px solid var(--mlp-line); }
    @media (max-width: 1180px) { .grid-2 { grid-template-columns: 1fr; } }
  `]
})
export class AiManagementComponent {
  readonly api = inject(AdminApiService);
  readonly selectedPrompt = signal<AiPromptItem>(this.api.prompts()[0]);
  readonly draftText = signal(this.api.prompts()[0].text);

  readonly routing = [
    { feature: 'AI murabbiy chat', primary: 'claude-sonnet-5-5', fallback: 'OpenAI', p95: '6,8 s', jsonValid: '—', acceptRate: '71%' },
    { feature: 'Maqsad dekompozitsiyasi', primary: 'claude-sonnet-5-5', fallback: 'Gemini', p95: '9,1 s', jsonValid: '99,4%', acceptRate: '68%' },
    { feature: 'Tabiiy til parseri', primary: 'claude-haiku-5-5', fallback: 'OpenAI', p95: '1,4 s', jsonValid: '99,7%', acceptRate: '84%' },
    { feature: 'Haftalik reja', primary: 'claude-sonnet-5-5', fallback: 'OpenAI', p95: '7,4 s', jsonValid: '99,1%', acceptRate: '64%' }
  ];

  readonly costChartOptions: EChartsOption = {
    tooltip: { trigger: 'axis' },
    legend: { data: ['Sonnet 5.5', 'Haiku 5.5'] },
    grid: { left: 38, right: 12, top: 28, bottom: 24 },
    xAxis: { type: 'category', data: ['1-noy', '8-noy', '15-noy', '23-noy'] },
    yAxis: { type: 'value' },
    series: [
      { name: 'Sonnet 5.5', type: 'bar', stack: 'cost', data: [34, 41, 44, 46], itemStyle: { color: '#12263A' } },
      { name: 'Haiku 5.5', type: 'bar', stack: 'cost', data: [10, 12, 14, 15], itemStyle: { color: '#E8643C' } }
    ]
  };

  selectPrompt(p: AiPromptItem) {
    this.selectedPrompt.set(p);
    this.draftText.set(p.text);
  }

  savePrompt() {
    const curr = this.selectedPrompt();
    this.api.savePromptVersion(curr.promptKey, this.draftText(), curr.model).subscribe();
  }
}
