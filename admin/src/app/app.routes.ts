import { Routes } from '@angular/router';
import { adminGuard, mfaGuard, permissionGuard } from './core/auth.guard';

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
      { path: 'dashboard', canActivate: [permissionGuard], data: { permission: 'DASHBOARD_READ' }, loadComponent: () => import('./pages/dashboard/dashboard.component').then(m => m.DashboardComponent) },
      { path: 'users', canActivate: [permissionGuard], data: { permission: 'USERS_READ' }, loadComponent: () => import('./pages/users/users.component').then(m => m.UsersComponent) },
      { path: 'billing', canActivate: [permissionGuard], data: { permission: 'BILLING_READ' }, loadComponent: () => import('./pages/billing/billing.component').then(m => m.BillingComponent) },
      { path: 'ai', canActivate: [permissionGuard], data: { permission: 'AI_READ' }, loadComponent: () => import('./pages/ai-management/ai-management.component').then(m => m.AiManagementComponent) },
      { path: 'usage', canActivate: [permissionGuard], data: { anyPermission: ['AI_READ', 'USERS_READ'] }, loadComponent: () => import('./pages/user-usage/user-usage.component').then(m => m.UserUsageComponent) },
      { path: 'content', canActivate: [permissionGuard], data: { permission: 'TICKETS_READ' }, loadComponent: () => import('./pages/content-support/content-support.component').then(m => m.ContentSupportComponent) },
      { path: 'operations', canActivate: [permissionGuard], data: { permission: 'FLAGS_READ' }, loadComponent: () => import('./pages/operations/operations.component').then(m => m.OperationsComponent) },
      { path: 'admins', canActivate: [permissionGuard], data: { permission: 'ADMINS_MANAGE' }, loadComponent: () => import('./pages/admins/admins.component').then(m => m.AdminsComponent) },
      { path: 'forbidden', loadComponent: () => import('./pages/forbidden/forbidden.component').then(m => m.ForbiddenComponent) }
    ]
  },
  { path: '**', redirectTo: 'dashboard' }
];
