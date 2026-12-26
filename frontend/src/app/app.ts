import { Component, inject } from '@angular/core';
import { Router, RouterLink, RouterOutlet } from '@angular/router';
import { Auth } from './core/auth';
import { statusSummary } from './core/status-summary';

@Component({
  selector: 'app-root',
  imports: [RouterLink, RouterOutlet],
  template: `
    <header class="topbar">
      <a class="brand" routerLink="/requests">
        <span class="mark" aria-hidden="true">
          <i data-status="OPEN"></i><i data-status="IN_PROGRESS"></i>
          <i data-status="RESOLVED"></i><i data-status="CLOSED"></i>
        </span>
        <h1>Service<span>Enterprise platform</span></h1>
      </a>

      @if (auth.token()) {
        @if (summary().length) {
          <ul class="pulse" aria-label="Requests by status">
            @for (item of summary(); track item.status) {
              <li [attr.data-status]="item.status">
                <strong>{{ item.count }}</strong> {{ item.label }}
              </li>
            }
          </ul>
        }
        <div class="user">
          <span class="avatar" aria-hidden="true">{{ auth.role()?.charAt(0) }}</span>
          <span class="role">{{ auth.role() === 'ADMIN' ? 'Admin' : auth.role() === 'SUPPORT' ? 'Support' : 'User' }}</span>
          <button type="button" (click)="logout()">Sign out</button>
        </div>
      }

      <div class="flow" aria-hidden="true">
        @for (item of summary(); track item.status) {
          <i [attr.data-status]="item.status" [style.flex-grow]="item.count"></i>
        }
      </div>
    </header>
    <main><router-outlet /></main>
  `,
})
export class App {
  readonly auth = inject(Auth);
  readonly summary = statusSummary;
  private readonly router = inject(Router);

  logout() {
    this.auth.logout();
    this.router.navigateByUrl('/login');
  }
}
