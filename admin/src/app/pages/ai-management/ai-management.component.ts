import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AdminApiService, AiPromptItem, AiUsageSummary } from '../../core/admin-api.service';
import { apiErrorMessage } from '../../core/api-error';

@Component({
  selector: 'app-ai-management',
  standalone: true,
  imports: [FormsModule, DecimalPipe],
  template: `
    <div class="page-head">
      <div>
        <h1>AI boshqaruvi</h1>
        <p class="subtitle">Oylik sarf va prompt versiyalari</p>
      </div>
      <button class="btn" (click)="load()">Yangilash</button>
    </div>
    @if (error()) { <div class="error-box" role="alert">{{ error() }}</div> }

    @if (usage(); as u) {
      <div class="ufq-card" style="margin-bottom: 16px">
        <div class="kpi-label">Shu oy: {{ u.totalRequests | number }} soʻrov · \${{ u.totalCostUsd | number: '1.2-2' }} / \${{ u.monthlyBudgetUsd | number: '1.0-0' }}</div>
        <div class="bar-track"><div class="bar-fill" [style.width.%]="budgetPct()"></div></div>
      </div>
    }

    <div class="grid-2">
      <div class="ufq-card">
        <h3 style="margin-top: 0">Prompt versiyalari</h3>
        <table class="data-table">
          <thead><tr><th>Kalit</th><th>Til</th><th>Versiya</th><th>Model</th><th>Trafik</th><th>Faol</th></tr></thead>
          <tbody>
            @for (p of prompts(); track p.id) {
              <tr class="clickable" (click)="pick(p)">
                <td><strong>{{ p.promptKey }}</strong></td><td>{{ p.locale }}</td><td>v{{ p.version }}</td>
                <td class="muted">{{ p.model }}</td><td>{{ p.trafficPct }}%</td><td>{{ p.active ? 'ha' : 'yoʻq' }}</td>
              </tr>
            } @empty {
              <tr><td colspan="6" class="empty">Prompt yoʻq</td></tr>
            }
          </tbody>
        </table>
      </div>

      <form class="ufq-card" (ngSubmit)="save()">
        <h3 style="margin-top: 0">Yangi versiya</h3>
        <label class="label" for="key">Kalit</label>
        <input id="key" class="input" name="key" [(ngModel)]="key" placeholder="masalan: goal.decompose" />
        <label class="label" for="locale">Til</label>
        <input id="locale" class="input" name="locale" [(ngModel)]="locale" />
        <label class="label" for="model">Model</label>
        <input id="model" class="input" name="model" [(ngModel)]="model" />
        <label class="label" for="traffic">Trafik, %</label>
        <input id="traffic" class="input" name="traffic" type="number" min="0" max="100" [(ngModel)]="traffic" />
        <label class="label" for="text">Matn</label>
        <textarea id="text" class="input" name="text" rows="6" [(ngModel)]="text"></textarea>
        @if (saveError()) { <div class="error-box" role="alert">{{ saveError() }}</div> }
        @if (saveOk()) { <div class="ok-box">{{ saveOk() }}</div> }
        <button class="btn btn--accent" type="submit" style="margin-top: 12px" [disabled]="busy()">Saqlash</button>
      </form>
    </div>
  `,
  styles: [`
    .bar-track { height: 10px; background: var(--mlp-line); border-radius: 999px; overflow: hidden; margin-top: 10px; }
    .bar-fill { height: 100%; background: var(--mlp-sun); }
  `]
})
export class AiManagementComponent implements OnInit {
  private readonly api = inject(AdminApiService);
  readonly usage = signal<AiUsageSummary | null>(null);
  readonly prompts = signal<AiPromptItem[]>([]);
  readonly error = signal('');
  readonly budgetPct = computed(() => {
    const u = this.usage();
    return u && u.monthlyBudgetUsd > 0 ? Math.min(100, (u.totalCostUsd / u.monthlyBudgetUsd) * 100) : 0;
  });

  readonly key = signal('');
  readonly locale = signal('uz-Latn');
  readonly model = signal('');
  readonly traffic = signal(100);
  readonly text = signal('');
  readonly busy = signal(false);
  readonly saveError = signal('');
  readonly saveOk = signal('');

  ngOnInit() { this.load(); }

  load() {
    this.error.set('');
    this.api.aiUsage().subscribe({ next: u => this.usage.set(u), error: err => this.error.set(apiErrorMessage(err)) });
    this.api.aiPrompts().subscribe({ next: p => this.prompts.set(p), error: err => this.error.set(apiErrorMessage(err)) });
  }

  pick(p: AiPromptItem) {
    this.key.set(p.promptKey);
    this.locale.set(p.locale);
    this.model.set(p.model);
    this.traffic.set(p.trafficPct);
  }

  save() {
    this.saveError.set('');
    this.saveOk.set('');
    if (!this.key().trim() || !this.text().trim()) {
      this.saveError.set('Kalit va matnni kiriting.');
      return;
    }
    this.busy.set(true);
    this.api.savePrompt({
      promptKey: this.key().trim(), locale: this.locale().trim(), text: this.text(),
      model: this.model().trim(), trafficPct: Number(this.traffic()), active: true
    }).subscribe({
      next: p => { this.busy.set(false); this.saveOk.set(`v${p.version} saqlandi`); this.text.set(''); this.load(); },
      error: err => { this.busy.set(false); this.saveError.set(apiErrorMessage(err)); }
    });
  }
}
