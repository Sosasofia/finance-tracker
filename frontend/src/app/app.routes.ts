import { Routes } from '@angular/router';
import { AuthGuard } from './core/auth/auth.guard';
import { MainLayoutComponent } from './layout/main-layout/main-layout.component';

export const routes: Routes = [
  {
    path: '',
    component: MainLayoutComponent,
    canActivate: [AuthGuard],
    children: [
      {
        path: '',
        pathMatch: 'full',
        redirectTo: 'dashboard',
      },
      {
        path: 'dashboard',
        title: 'Dashboard',
        loadComponent: () =>
          import('./features/dashboard/dashboard.component').then((m) => m.DashboardComponent),
      },
      {
        path: 'income',
        title: 'Income',
        loadComponent: () =>
          import('./features/income/income.component').then((m) => m.IncomeComponent),
      },
      {
        path: 'expense',
        title: 'Expense',
        loadComponent: () =>
          import('./features/expense/expense.component').then((m) => m.ExpenseComponent),
      },
      {
        path: 'receipts',
        title: 'Receipts',
        loadComponent: () =>
          import('./features/receipts/receipts.component').then((m) => m.ReceiptsComponent),
      },
      {
        path: 'analytics',
        title: 'Analytics',
        loadComponent: () =>
          import('./features/analytics/analytics.component').then((m) => m.AnalyticsComponent),
      },
      {
        path: 'payment-sources',
        title: 'Payment Sources',
        loadComponent: () =>
          import('./features/credit-cards/credit-cards.component').then(
            (m) => m.CreditCardsComponent
          ),
      },
      {
        path: 'credit-cards',
        redirectTo: 'payment-sources',
        pathMatch: 'full',
      },
      {
        path: 'settings',
        title: 'Settings',
        loadComponent: () =>
          import('./features/settings/settings.component').then((m) => m.SettingsComponent),
      },
    ],
  },
  {
    path: 'login',
    loadComponent: () => import('./features/login/login.component').then((m) => m.LoginComponent),
    canActivate: [AuthGuard],
    data: { requiresAuth: false },
  },
];
