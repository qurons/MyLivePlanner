import { Component, computed, inject } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { filter, map } from 'rxjs';
import { AdminApiService } from './core/admin-api.service';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './app.html',
  styleUrl: './app.scss'
})
export class App {
  readonly api = inject(AdminApiService);
  private readonly router = inject(Router);

  private readonly url = toSignal(
    this.router.events.pipe(filter(e => e instanceof NavigationEnd), map(e => (e as NavigationEnd).urlAfterRedirects)),
    { initialValue: '' }
  );

  /** The sidebar shell is only for a signed-in, TOTP-verified admin. */
  readonly showShell = computed(() => {
    const s = this.api.session();
    const u = this.url();
    return !!s && s.mfaPassed && !u.startsWith('/login') && !u.startsWith('/mfa');
  });

  readonly initials = computed(() => {
    const s = this.api.session();
    const name = s?.fullName || s?.email || '';
    return name.split(/[\s@.]+/).filter(Boolean).slice(0, 2).map(p => p[0]?.toUpperCase()).join('');
  });

  private readonly allNavItems = [
    { label: 'Dashboard', route: '/dashboard', permission: 'DASHBOARD_READ' },
    { label: 'Foydalanuvchilar', route: '/users', permission: 'USERS_READ' },
    { label: 'Obunalar', route: '/billing', permission: 'BILLING_READ' },
    { label: 'AI boshqaruvi', route: '/ai', permission: 'AI_READ' },
    { label: 'Murojaatlar', route: '/content', permission: 'TICKETS_READ' },
    { label: 'Tizim va Xavfsizlik', route: '/operations', permission: 'FLAGS_READ' },
    { label: 'Adminlar', route: '/admins', permission: 'ADMINS_MANAGE' }
  ];

  /** Only the sections the admin's role may open. */
  readonly navItems = computed(() => {
    this.api.session();
    return this.allNavItems.filter(i => this.api.can(i.permission));
  });

  toggleTheme() {
    const next = !this.api.darkMode();
    this.api.darkMode.set(next);
    document.documentElement.setAttribute('data-theme', next ? 'dark' : 'light');
  }

  signOut() {
    this.api.logout().subscribe(() => this.router.navigate(['/login']));
  }
}
