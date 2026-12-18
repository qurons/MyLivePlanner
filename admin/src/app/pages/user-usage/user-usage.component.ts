import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AdminApiService, AiUserCost, PushUserStatus } from '../../core/admin-api.service';
import { apiErrorMessage } from '../../core/api-error';

export type UsageTab = 'ai' | 'push';

/**
 * Per-user AI cost (AI_READ) and push delivery status (USERS_READ). Each tab is shown only to a
 * role with its permission; the server still enforces both. Metadata only, never user content.
 */
@Component({
  selector: 'app-user-usage',
  standalone: true,
  imports: [FormsModule, DatePipe, DecimalPipe],
  templateUrl: './user-usage.component.html',
  styleUrl: './user-usage.component.scss'
})
export class UserUsageComponent implements OnInit {
  private readonly api = inject(AdminApiService);

  readonly periods = [7, 30, 90] as const;
  readonly limit = 50;

  readonly canAi = computed(() => { this.api.session(); return this.api.can('AI_READ'); });
  readonly canPush = computed(() => { this.api.session(); return this.api.can('USERS_READ'); });
  readonly tab = signal<UsageTab>('ai');

  // AI cost per user
  readonly days = signal<number>(30);
  readonly costs = signal<AiUserCost[]>([]);
  readonly costsLoading = signal(false);
  readonly costsLoaded = signal(false);
  readonly costsError = signal('');
  readonly totals = computed(() => this.costs().reduce(
    (t, c) => ({
      requests: t.requests + c.requests,
      tokensIn: t.tokensIn + c.tokensIn,
      tokensOut: t.tokensOut + c.tokensOut,
      costUsd: t.costUsd + Number(c.costUsd),
      failed: t.failed + c.failed
    }),
    { requests: 0, tokensIn: 0, tokensOut: 0, costUsd: 0, failed: 0 }
  ));

  // Push status per user
  readonly query = signal('');
  readonly pushRows = signal<PushUserStatus[]>([]);
  readonly pushLoading = signal(false);
  readonly pushLoaded = signal(false);
  readonly pushError = signal('');

  ngOnInit() {
    if (!this.canAi() && this.canPush()) this.tab.set('push');
    this.openTab(this.tab());
  }

  openTab(t: UsageTab) {
    if (t === 'ai' && !this.canAi()) return;
    if (t === 'push' && !this.canPush()) return;
    this.tab.set(t);
    if (t === 'ai' && !this.costsLoaded() && !this.costsLoading()) this.loadCosts();
    if (t === 'push' && !this.pushLoaded() && !this.pushLoading()) this.loadPush();
  }

  setDays(d: number) {
    this.days.set(d);
    this.loadCosts();
  }

  loadCosts() {
    this.costsError.set('');
    this.costsLoading.set(true);
    this.api.aiUserCosts(this.days(), this.limit).subscribe({
      next: list => { this.costsLoading.set(false); this.costsLoaded.set(true); this.costs.set(list); },
      error: err => { this.costsLoading.set(false); this.costs.set([]); this.costsError.set(apiErrorMessage(err)); }
    });
  }

  loadPush() {
    this.pushError.set('');
    this.pushLoading.set(true);
    this.api.pushUsers(this.query(), this.limit).subscribe({
      next: list => { this.pushLoading.set(false); this.pushLoaded.set(true); this.pushRows.set(list); },
      error: err => { this.pushLoading.set(false); this.pushRows.set([]); this.pushError.set(apiErrorMessage(err)); }
    });
  }

  /** A user who has registered devices but none of them can receive a push. */
  noToken(r: PushUserStatus): boolean {
    return r.devices > 0 && r.devicesWithToken === 0;
  }

  hasFailures(r: PushUserStatus): boolean {
    return r.failedLast7d > 0;
  }
}
