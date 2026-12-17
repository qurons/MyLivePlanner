import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AdminApiService } from '../../core/admin-api.service';

@Component({
  selector: 'app-operations',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="page-head">
      <div>
        <h1>Tizim va Xavfsizlik</h1>
        <p class="subtitle">Feature flag'lar va admin amallari audit logi</p>
      </div>
    </div>

    <div class="grid-2">
      <div class="ufq-card">
        <h3>Feature flag'lar</h3>
        <div class="flag-list">
          @for (f of api.featureFlags(); track f.flagKey) {
            <div class="flag-row">
              <div>
                <strong>{{ f.flagKey }}</strong>
                <div class="muted">{{ f.description }}</div>
              </div>
              <button class="toggle-btn" [class.on]="f.enabled" (click)="api.toggleFeatureFlag(f.flagKey, !f.enabled).subscribe()">
                {{ f.enabled ? 'Yoqilgan' : 'Oʻchirilgan' }}
              </button>
            </div>
          }
        </div>
      </div>

      <div class="ufq-card">
        <h3>Soʻnggi audit loglar</h3>
        <table class="data-table">
          <thead>
            <tr><th>Amal</th><th>Obyekt</th><th>Sabab</th><th>Vaqt</th></tr>
          </thead>
          <tbody>
            @for (log of api.auditLogs(); track log.id) {
              <tr>
                <td><span class="ufq-badge ufq-badge--neutral">{{ log.action }}</span></td>
                <td>{{ log.entityId }}</td>
                <td>{{ log.reason }}</td>
                <td class="muted">{{ log.createdAt }}</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </div>
  `,
  styles: [`
    .page-head { margin-bottom: 16px; }
    h1 { margin: 0; font-size: 24px; }
    .subtitle { margin: 4px 0 0; color: var(--mlp-ink-2); font-size: 13px; }
    .grid-2 { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; }
    .flag-list { display: flex; flex-direction: column; gap: 10px; }
    .flag-row { display: flex; justify-content: space-between; align-items: center; padding: 10px 0; border-bottom: 1px solid var(--mlp-line); }
    .muted { font-size: 12px; color: var(--mlp-ink-2); }
    .toggle-btn { border: 1px solid var(--mlp-line); background: var(--mlp-paper); color: var(--mlp-ink); border-radius: 999px; padding: 6px 14px; font-weight: 600; cursor: pointer; }
    .toggle-btn.on { background: var(--mlp-teal); color: #fff; border-color: var(--mlp-teal); }
    .data-table { width: 100%; border-collapse: collapse; font-size: 13px; }
    .data-table th, .data-table td { text-align: left; padding: 8px 6px; border-bottom: 1px solid var(--mlp-line); }
    @media (max-width: 1180px) { .grid-2 { grid-template-columns: 1fr; } }
  `]
})
export class OperationsComponent {
  readonly api = inject(AdminApiService);
}
