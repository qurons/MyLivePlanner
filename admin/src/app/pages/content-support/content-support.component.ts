import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { AdminApiService, SupportTicketItem } from '../../core/admin-api.service';
import { apiErrorMessage } from '../../core/api-error';

@Component({
  selector: 'app-content-support',
  standalone: true,
  imports: [DatePipe],
  template: `
    <div class="page-head">
      <div>
        <h1>Murojaatlar</h1>
        <p class="subtitle">Foydalanuvchilarning qoʻllab-quvvatlash soʻrovlari</p>
      </div>
      <button class="btn" (click)="load()">Yangilash</button>
    </div>
    @if (error()) { <div class="error-box" role="alert">{{ error() }}</div> }
    <div class="ufq-card">
      <table class="data-table">
        <thead><tr><th>Mavzu</th><th>Xabar</th><th>Holat</th><th>Vaqt</th><th></th></tr></thead>
        <tbody>
          @for (t of tickets(); track t.id) {
            <tr>
              <td><strong>{{ t.subject }}</strong><div class="muted">{{ t.userId }}</div></td>
              <td>{{ t.message }}</td>
              <td><span class="ufq-badge ufq-badge--neutral">{{ t.status }}</span></td>
              <td class="muted">{{ t.createdAt | date: 'yyyy-MM-dd HH:mm' }}</td>
              <td>
                @if (t.status !== 'RESOLVED') {
                  <button class="btn" (click)="setStatus(t, 'RESOLVED')">Hal qilindi</button>
                } @else {
                  <button class="btn" (click)="setStatus(t, 'OPEN')">Qayta ochish</button>
                }
              </td>
            </tr>
          } @empty {
            <tr><td colspan="5" class="empty">{{ loaded() ? 'Murojaat yoʻq' : 'Yuklanmoqda…' }}</td></tr>
          }
        </tbody>
      </table>
    </div>
  `
})
export class ContentSupportComponent implements OnInit {
  private readonly api = inject(AdminApiService);
  readonly tickets = signal<SupportTicketItem[]>([]);
  readonly loaded = signal(false);
  readonly error = signal('');

  ngOnInit() { this.load(); }

  load() {
    this.error.set('');
    this.api.tickets().subscribe({
      next: t => { this.tickets.set(t); this.loaded.set(true); },
      error: err => { this.loaded.set(true); this.error.set(apiErrorMessage(err)); }
    });
  }

  setStatus(t: SupportTicketItem, status: string) {
    this.error.set('');
    this.api.setTicketStatus(t.id, status).subscribe({
      next: () => this.load(),
      error: err => this.error.set(apiErrorMessage(err))
    });
  }
}
