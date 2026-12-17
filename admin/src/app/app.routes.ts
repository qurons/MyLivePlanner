import { Routes } from '@angular/router';
import { adminGuard, mfaGuard } from './core/auth.guard';

export const routes: Routes = [
  { path: 'login', loadComponent: () => import('./pages/login/login.component').then(m => m.LoginComponent) },
  {
    path: 'mfa',
    canActivate: [mfaGuard],
    loadComponent: () => import('./pages/mfa-setup/mfa-setup.component').then(m => m.MfaSetupComponent)
  },
  {
    path: '',
    canActivateChild: [adminGuard],
    children: [
      { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
      { path: 'dashboard', loadComponent: () => import('./pages/dashboard/dashboard.component').then(m => m.DashboardComponent) },
      { path: 'users', loadComponent: () => import('./pages/users/users.component').then(m => m.UsersComponent) },
      { path: 'billing', loadComponent: () => import('./pages/billing/billing.component').then(m => m.BillingComponent) },
      { path: 'ai', loadComponent: () => import('./pages/ai-management/ai-management.component').then(m => m.AiManagementComponent) },
      { path: 'content', loadComponent: () => import('./pages/content-support/content-support.component').then(m => m.ContentSupportComponent) },
      { path: 'operations', loadComponent: () => import('./pages/operations/operations.component').then(m => m.OperationsComponent) }
    ]
  },
  { path: '**', redirectTo: 'dashboard' }
];
