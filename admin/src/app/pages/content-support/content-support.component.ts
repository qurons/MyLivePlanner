import { Component, signal } from '@angular/core';
import { CommonModule } from '@angular/common';

@Component({
  selector: 'app-content-support',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="page-head">
      <div>
        <h1>Kontent va Murojaatlar</h1>
        <p class="subtitle">Maqsad shablonlari (3 til) va foydalanuvchi murojaatlari</p>
      </div>
    </div>

    <div class="grid-2">
      <div class="ufq-card">
        <h3>Maqsad shablonlari</h3>
        @for (t of templates(); track t.title) {
          <div class="row-item">
            <div>
              <strong>{{ t.title }}</strong>
              <div class="subtitle">{{ t.area }} · uz / ru / en</div>
            </div>
            <span class="ufq-badge ufq-badge--teal">Faol</span>
          </div>
        }
      </div>

      <div class="ufq-card">
        <h3>Soʻnggi murojaatlar</h3>
        @for (tk of tickets(); track tk.id) {
          <div class="row-item">
            <div>
              <strong>{{ tk.subject }}</strong>
              <div class="subtitle">{{ tk.id }} · {{ tk.user }}</div>
            </div>
            <span class="ufq-badge ufq-badge--sun">{{ tk.status }}</span>
          </div>
        }
      </div>
    </div>
  `,
  styles: [`
    .page-head { margin-bottom: 16px; }
    h1 { margin: 0; font-size: 24px; }
    .subtitle { margin: 4px 0 0; color: var(--mlp-ink-2); font-size: 13px; }
    .grid-2 { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; }
    .row-item { display: flex; justify-content: space-between; align-items: center; padding: 10px 0; border-bottom: 1px solid var(--mlp-line); }
    @media (max-width: 1024px) { .grid-2 { grid-template-columns: 1fr; } }
  `]
})
export class ContentSupportComponent {
  readonly templates = signal([
    { title: 'IELTS 7.5 olish (6 oy)', area: 'Taʼlim va oʻsish' },
    { title: '10 km yugurish', area: 'Salomatlik' },
    { title: '100 mln soʻm jamgʻarma', area: 'Moliya' }
  ]);

  readonly tickets = signal([
    { id: 't_412', subject: 'Google Play obunasi sinxronlanmadi', user: 'u_8f21a', status: 'OPEN' },
    { id: 't_411', subject: 'Oʻzbekcha AI ovozli kiritish qachon chiqadi?', user: 'u_77c02', status: 'ANSWERED' }
  ]);
}
