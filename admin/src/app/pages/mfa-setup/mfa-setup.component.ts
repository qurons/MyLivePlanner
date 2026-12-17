import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { AdminApiService, MfaSetup } from '../../core/admin-api.service';
import { apiErrorMessage } from '../../core/api-error';

/** TOTP enrollment. Every admin action stays locked until this is done. */
@Component({
  selector: 'app-mfa-setup',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="wrap">
      <div class="ufq-card box">
        <h2>Ikki bosqichli tasdiqlashni yoqing</h2>
        <p class="subtitle">
          Admin panelga kirish uchun parol yetarli emas. Telefoningizdagi autentifikator ilovasiga
          (Google Authenticator, Microsoft Authenticator, 1Password va boshqalar) kalit qoʻshing.
        </p>
        @if (setup(); as s) {
          <ol class="steps">
            <li>Ilovada «Kalitni qoʻlda kiritish» ni tanlang va quyidagi kalitni kiriting
              (yoki telefonda <a [href]="s.otpauthUri">shu havolani</a> oching):
              <div class="secret">{{ grouped(s.secret) }}</div>
            </li>
            <li>Ilova koʻrsatgan 6 xonali kodni kiriting:</li>
          </ol>
          <form (ngSubmit)="enable()">
            <input class="input" name="code" inputmode="numeric" autocomplete="one-time-code" maxlength="6" [(ngModel)]="code" />
            <button class="btn btn--accent submit" type="submit" [disabled]="busy()">Tasdiqlash</button>
          </form>
        } @else {
          <button class="btn btn--accent" (click)="start()" [disabled]="busy()">Kalit yaratish</button>
        }
        @if (error()) {
          <div class="error-box" role="alert">{{ error() }}</div>
        }
        <button class="btn link" (click)="signOut()">Chiqish</button>
      </div>
    </div>
  `,
  styles: [`
    .wrap { min-height: 100vh; display: flex; align-items: center; justify-content: center; padding: 16px; }
    .box { width: 100%; max-width: 480px; }
    h2 { margin: 0 0 8px; }
    .steps { padding-left: 18px; font-size: 14px; line-height: 1.5; }
    .secret { font-family: monospace; font-size: 16px; letter-spacing: 1px; margin: 8px 0; padding: 10px; border-radius: 10px; background: var(--mlp-paper); word-break: break-all; user-select: all; }
    .submit { margin-top: 12px; width: 100%; }
    .link { margin-top: 16px; }
  `]
})
export class MfaSetupComponent {
  private readonly api = inject(AdminApiService);
  private readonly router = inject(Router);

  readonly setup = signal<MfaSetup | null>(null);
  readonly code = signal('');
  readonly error = signal('');
  readonly busy = signal(false);

  grouped(secret: string) {
    return secret.replace(/(.{4})/g, '$1 ').trim();
  }

  start() {
    this.error.set('');
    this.busy.set(true);
    this.api.setupMfa().subscribe({
      next: s => { this.busy.set(false); this.setup.set(s); },
      error: err => { this.busy.set(false); this.error.set(apiErrorMessage(err)); }
    });
  }

  enable() {
    this.error.set('');
    this.busy.set(true);
    this.api.enableMfa(this.code().trim()).subscribe({
      next: () => { this.busy.set(false); this.router.navigate(['/dashboard']); },
      error: err => { this.busy.set(false); this.error.set(apiErrorMessage(err)); }
    });
  }

  signOut() {
    this.api.logout().subscribe(() => this.router.navigate(['/login']));
  }
}
