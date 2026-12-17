import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
  {
    path: 'dashboard',
    loadComponent: () => import('./pages/dashboard/dashboard.component').then(m => m.DashboardComponent)
  },
  {
    path: 'users',
    loadComponent: () => import('./pages/users/users.component').then(m => m.UsersComponent)
  },
  {
    path: 'billing',
    loadComponent: () => import('./pages/billing/billing.component').then(m => m.BillingComponent)
  },
  {
    path: 'ai',
    loadComponent: () => import('./pages/ai-management/ai-management.component').then(m => m.AiManagementComponent)
  },
  {
    path: 'content',
    loadComponent: () => import('./pages/content-support/content-support.component').then(m => m.ContentSupportComponent)
  },
  {
    path: 'operations',
    loadComponent: () => import('./pages/operations/operations.component').then(m => m.OperationsComponent)
  },
  { path: '**', redirectTo: 'dashboard' }
];
