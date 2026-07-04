import { Routes } from '@angular/router';
import { LoginComponent } from './login/login.component';
import { PolizasComponent } from './polizas/polizas.component';
import { authGuard } from './core/auth.guard';

export const routes: Routes = [
  { path: 'login', component: LoginComponent },
  { path: 'panel', component: PolizasComponent, canActivate: [authGuard] },
  { path: '', pathMatch: 'full', redirectTo: 'panel' },
  { path: '**', redirectTo: 'panel' },
];
