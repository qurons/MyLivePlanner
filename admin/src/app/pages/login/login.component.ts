import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { AdminApiService } from '../../core/admin-api.service';
import { apiErrorCode, apiErrorMessage } from '../../core/api-error';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="login-wrap">
      <form class="ufq-card login-box" (ngSubmit)="submit()">
        <h2>Admin kirish</h2>
        <label class="label" for="email">Email</label>
        <input id="email" class="input" type="email" name="email" autocomplete="username" [(ngModel)]="email" required />
        <label class="label" for="password">Parol</label>
        <input id="password" class="input" type="password" name="password" autocomplete="current-password" [(ngModel)]="password" required />
        @if (needCode()) {
          <label class="label" for="code">Autentifikator ilovasidagi 6 xonali kod</label>
          <input id="code" class="input" name="code" inputmode="numeric" autocomplete="one-time-code" maxlength="6" [(ngModel)]="code" />
        }
        @if (error()) {
          <div class="error-box" role="alert">{{ error() }}</div>
        }
        <button class="btn btn--accent submit" type="submit" [disabled]="busy()">{{ busy() ? 'Tekshirilmoqda…' : 'Kirish' }}</button>
      </form>
    </div>
  `,
  styles: [`
    .login-wrap { min-height: 100vh; display: flex; align-items: center; justify-content: center; padding: 16px; }
    .login-box { width: 100%; max-width: 380px; }
    h2 { margin: 0 0 8px; }
    .submit { width: 100%; margin-top: 16px; }
  `]
})
export class LoginComponent {
  private readonly api = inject(AdminApiService);
  private readonly router = inject(Router);

  readonly email = signal('');
  readonly password = signal('');
  readonly code = signal('');
  readonly needCode = signal(false);
  readonly error = signal('');
  readonly busy = signal(false);

  submit() {
    this.error.set('');
    this.busy.set(true);
    this.api.login(this.email().trim(), this.password(), this.needCode() ? this.code().trim() : undefined).subscribe({
      next: p => {
        this.busy.set(false);
        this.router.navigate([p.mfaPassed ? '/dashboard' : '/mfa']);
      },
      error: err => {
        this.busy.set(false);
        if (apiErrorCode(err) === 'MFA_REQUIRED') {
          this.needCode.set(true);
          this.error.set('');
          return;
        }
        this.error.set(apiErrorMessage(err));
      }
    });
  }
}
