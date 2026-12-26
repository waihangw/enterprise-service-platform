import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { errorMessage } from '../core/api';
import { Auth } from '../core/auth';

@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule],
  template: `
    <div class="signin">
      <section class="intro">
        <h2>Every request, from open to closed.</h2>
        <ol>
          <li data-status="OPEN">Open</li>
          <li data-status="IN_PROGRESS">In progress</li>
          <li data-status="RESOLVED">Resolved</li>
          <li data-status="CLOSED">Closed</li>
        </ol>
      </section>
      <form [formGroup]="form" (ngSubmit)="submit()">
        <h2>Sign in</h2>
        <label>Email <input type="email" formControlName="email" autocomplete="username" /></label>
        <label>
          Password
          <input type="password" formControlName="password" autocomplete="current-password" />
        </label>
        @if (error()) {
          <p class="error" role="alert">{{ error() }}</p>
        }
        <button type="submit" [disabled]="form.invalid || busy()">
          {{ busy() ? 'Signing in' : 'Sign in' }}
        </button>
      </form>
    </div>
  `,
})
export class Login {
  private readonly auth = inject(Auth);
  private readonly router = inject(Router);
  readonly form = inject(FormBuilder).nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });
  readonly error = signal('');
  readonly busy = signal(false);

  submit() {
    const { email, password } = this.form.getRawValue();
    this.busy.set(true);
    this.error.set('');
    this.auth.login(email, password).subscribe({
      next: () => this.router.navigateByUrl('/requests'),
      error: (e) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }
}
