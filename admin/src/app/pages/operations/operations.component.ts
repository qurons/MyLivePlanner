import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { AdminApiService, AuditLogItem, FeatureFlagItem } from '../../core/admin-api.service';
import { apiErrorMessage } from '../../core/api-error';

@Component({
  selector: 'app-operations',
  standalone: true,
  imports: [DatePipe],
  template: `
    <div class="page-head">
      <div>
        <h1>Tizim va Xavfsizlik</h1>
        <p class="subtitle">Feature flag'lar va admin amallari audit logi</p>
      </div>
      <button class="btn" (click)="load()">Yangilash</button>
    </div>
    @if (error()) { <div class="error-box" role="alert">{{ error() }}</div> }
    <div class="grid-2">
      <div class="ufq-card">
        <h3 style="margin-top: 0">Feature flag'lar</h3>
        @for (f of flags(); track f.flagKey) {
          <div class="flag-row">
            <div><strong>{{ f.flagKey }}</strong><div class="muted">{{ f.description }}</div></div>
            <button class="btn" [class.btn--teal]="f.enabled" (click)="toggle(f)" [disabled]="busyKey() === f.flagKey">
              {{ f.enabled ? 'Yoqilgan' : 'Oʻchirilgan' }}
            </button>
          </div>
        } @empty {
          <div class="empty">Flag yoʻq</div>
        }
      </div>
      <div class="ufq-card">
        <h3 style="margin-top: 0">Soʻnggi audit loglar</h3>
        <table class="data-table">
          <thead><tr><th>Amal</th><th>Obyekt</th><th>Sabab</th><th>IP</th><th>Vaqt</th></tr></thead>
          <tbody>
            @for (log of logs(); track log.id) {
              <tr>
                <td><span class="ufq-badge ufq-badge--neutral">{{ log.action }}</span></td>
                <td class="muted">{{ log.entity }} {{ log.entityId }}</td>
                <td>{{ log.reason }}</td>
                <td class="muted">{{ log.ipAddress }}</td>
                <td class="muted">{{ log.createdAt | date: 'yyyy-MM-dd HH:mm' }}</td>
              </tr>
            } @empty {
              <tr><td colspan="5" class="empty">Yozuv yoʻq</td></tr>
            }
          </tbody>
        </table>
      </div>
    </div>
  `,
  styles: [`
    .flag-row { display: flex; justify-content: space-between; align-items: center; gap: 12px; padding: 10px 0; border-bottom: 1px solid var(--mlp-line); }
  `]
})
export class OperationsComponent implements OnInit {
  private readonly api = inject(AdminApiService);
  readonly flags = signal<FeatureFlagItem[]>([]);
  readonly logs = signal<AuditLogItem[]>([]);
  readonly error = signal('');
  readonly busyKey = signal<string | null>(null);

  ngOnInit() { this.load(); }

  load() {
    this.error.set('');
    this.api.featureFlags().subscribe({ next: f => this.flags.set(f), error: err => this.error.set(apiErrorMessage(err)) });
    this.api.auditLogs().subscribe({ next: l => this.logs.set(l), error: err => this.error.set(apiErrorMessage(err)) });
  }

  toggle(f: FeatureFlagItem) {
    this.error.set('');
    this.busyKey.set(f.flagKey);
    const enabled = !f.enabled;
    this.api.saveFeatureFlag({ ...f, enabled, rolloutPct: enabled ? Math.max(f.rolloutPct, 100) : 0 }).subscribe({
      next: () => { this.busyKey.set(null); this.load(); },
      error: err => { this.busyKey.set(null); this.error.set(apiErrorMessage(err)); }
    });
  }
}
