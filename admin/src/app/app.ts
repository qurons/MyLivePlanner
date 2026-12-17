import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AdminApiService } from './core/admin-api.service';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, FormsModule],
  templateUrl: './app.html',
  styleUrl: './app.scss'
})
export class App {
  readonly api = inject(AdminApiService);
  readonly showLogin = signal(false);
  readonly loginEmail = signal('admin@myliveplanner.uz');
  readonly loginPassword = signal('Admin2026!');
  readonly loginError = signal('');

  readonly navItems = [
    { label: 'Dashboard', route: '/dashboard' },
    { label: 'Foydalanuvchilar', route: '/users' },
    { label: 'Obunalar va toʻlovlar', route: '/billing' },
    { label: 'AI boshqaruvi', route: '/ai' },
    { label: 'Kontent va Murojaatlar', route: '/content' },
    { label: 'Tizim va Xavfsizlik', route: '/operations' }
  ];

  toggleTheme() {
    const next = !this.api.darkMode();
    this.api.darkMode.set(next);
    document.documentElement.setAttribute('data-theme', next ? 'dark' : 'light');
  }

  submitLogin() {
    this.loginError.set('');
    this.api.login(this.loginEmail(), this.loginPassword()).subscribe({
      next: res => {
        this.api.setSessionToken(res.accessToken);
        this.showLogin.set(false);
      },
      error: () => {
        this.loginError.set('Backendga ulanib boʻlmadi yoki parol notoʻgʻri');
      }
    });
  }
}
