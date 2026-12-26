import { HttpClient, HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, tap, throwError } from 'rxjs';
import { Role } from './models';

interface Session {
  accessToken: string;
  role: Role;
}

const KEY = 'esp.session';

@Injectable({ providedIn: 'root' })
export class Auth {
  private readonly http = inject(HttpClient);
  private readonly session = signal<Session | null>(restore());

  readonly token = computed(() => this.session()?.accessToken ?? null);
  readonly role = computed(() => this.session()?.role ?? null);
  readonly isStaff = computed(() => this.role() === 'SUPPORT' || this.role() === 'ADMIN');

  login(email: string, password: string) {
    return this.http.post<Session>('/api/auth/token', { email, password }).pipe(
      tap(({ accessToken, role }) => {
        this.session.set({ accessToken, role });
        sessionStorage.setItem(KEY, JSON.stringify({ accessToken, role }));
      }),
    );
  }

  logout() {
    this.session.set(null);
    sessionStorage.removeItem(KEY);
  }
}

function restore(): Session | null {
  try {
    return JSON.parse(sessionStorage.getItem(KEY) ?? 'null');
  } catch {
    return null;
  }
}

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(Auth);
  const router = inject(Router);
  const token = auth.token();
  const isAuthCall = request.url.startsWith('/api/auth/');

  const outgoing =
    token && !isAuthCall
      ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
      : request;

  return next(outgoing).pipe(
    catchError((error: HttpErrorResponse) => {
      // Tokens last 30 minutes; send the user back to sign in when one expires.
      if (error.status === 401 && !isAuthCall) {
        auth.logout();
        router.navigateByUrl('/login');
      }
      return throwError(() => error);
    }),
  );
};

export const signedIn: CanActivateFn = () =>
  inject(Auth).token() ? true : inject(Router).parseUrl('/login');
