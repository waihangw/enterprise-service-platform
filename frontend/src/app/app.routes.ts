import { Routes } from '@angular/router';
import { signedIn } from './core/auth';
import { Login } from './pages/login';
import { Requests } from './pages/requests';

export const routes: Routes = [
  { path: 'login', component: Login },
  { path: 'requests', component: Requests, canActivate: [signedIn] },
  { path: '**', redirectTo: 'requests' },
];
