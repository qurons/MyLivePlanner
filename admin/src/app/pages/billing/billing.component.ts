import { Component, signal } from '@angular/core';
import { CommonModule } from '@angular/common';

@Component({
  selector: 'app-billing',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="page-head">
      <div>
        <h1>Obunalar va toʻlovlar</h1>
        <p class="subtitle">Tariflar, Google Play Billing, Click, Payme, Uzum va promo-kodlar</p>
      </div>
    </div>

    <div class="grid-3">
      @for (plan of plans; track plan.code) {
        <div class="ufq-card">
          <span class="ufq-badge ufq-badge--sun">{{ plan.code }}</span>
          <h3 style="margin: 10px 0 4px">{{ plan.name }}</h3>
          <div style="font-size: 22px; font-weight: 700">{{ plan.price }}</div>
          <p class="subtitle">{{ plan.note }}</p>
        </div>
      }
    </div>

    <div class="ufq-card" style="margin-top: 16px">
      <h3>Soʻnggi toʻlovlar</h3>
      <table class="data-table">
        <thead>
          <tr><th>ID</th><th>Provayder</th><th>Summa</th><th>Holat</th><th>Vaqt</th></tr>
        </thead>
        <tbody>
          @for (p of payments(); track p.id) {
            <tr>
              <td>{{ p.id }}</td>
              <td>{{ p.provider }}</td>
              <td><strong>{{ p.amount }}</strong></td>
              <td><span class="ufq-badge" [class.ufq-badge--teal]="p.status === 'PAID'" [class.ufq-badge--red]="p.status !== 'PAID'">{{ p.status }}</span></td>
              <td class="subtitle">{{ p.time }}</td>
            </tr>
          }
        </tbody>
      </table>
    </div>
  `,
  styles: [`
    .page-head { margin-bottom: 16px; }
    h1 { margin: 0; font-size: 24px; }
    .subtitle { margin: 4px 0 0; color: var(--mlp-ink-2); font-size: 13px; }
    .grid-3 { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 16px; }
    .data-table { width: 100%; border-collapse: collapse; font-size: 13px; }
    .data-table th, .data-table td { text-align: left; padding: 10px 8px; border-bottom: 1px solid var(--mlp-line); }
    @media (max-width: 1024px) { .grid-3 { grid-template-columns: 1fr; } }
  `]
})
export class BillingComponent {
  readonly plans = [
    { code: 'FREE', name: 'Bepul', price: '0 soʻm', note: '3 maqsad · 5 odat · 10 AI xabar/kun' },
    { code: 'PREMIUM_MONTHLY', name: 'Premium Oylik', price: '29 000 soʻm/oy', note: 'Limitsiz modullar · 200 AI xabar/kun' },
    { code: 'PREMIUM_YEARLY', name: 'Premium Yillik', price: '249 000 soʻm/yil', note: '28% tejash · 7 kunlik bepul sinov' }
  ];

  readonly payments = signal([
    { id: 'pay_901', provider: 'GOOGLE_PLAY', amount: '29 000 soʻm', status: 'PAID', time: 'Bugun 11:05' },
    { id: 'pay_900', provider: 'PAYME', amount: '249 000 soʻm', status: 'PAID', time: 'Bugun 09:50' },
    { id: 'pay_899', provider: 'CLICK', amount: '29 000 soʻm', status: 'FAILED', time: 'Kecha 21:14' }
  ]);
}
