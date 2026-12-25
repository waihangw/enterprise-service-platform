import { Component, inject } from '@angular/core';
import { Router, RouterOutlet } from '@angular/router';
import { Auth } from './core/auth';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet],
  template: `
    <header>
      <h1>Enterprise Service Platform</h1>
      @if (auth.token()) {
        <span>{{ auth.role() }} <button type="button" (click)="logout()">Sign out</button></span>
      }
    </header>
    <main><router-outlet /></main>
  `,
})
export class App {
  readonly auth = inject(Auth);
  private readonly router = inject(Router);

  logout() {
    this.auth.logout();
    this.router.navigateByUrl('/login');
  }
}
