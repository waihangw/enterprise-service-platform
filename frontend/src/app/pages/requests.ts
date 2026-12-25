import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Api, errorMessage } from '../core/api';
import { Auth } from '../core/auth';
import { Customer, HistoryEntry, NEXT_STATUSES, ServiceRequest, Status } from '../core/models';

@Component({
  selector: 'app-requests',
  imports: [ReactiveFormsModule, DatePipe],
  templateUrl: './requests.html',
})
export class Requests implements OnInit {
  private readonly api = inject(Api);
  private readonly fb = inject(FormBuilder).nonNullable;
  readonly auth = inject(Auth);
  readonly next = NEXT_STATUSES;

  readonly requests = signal<ServiceRequest[]>([]);
  readonly customers = signal<Customer[]>([]);
  readonly selected = signal<ServiceRequest | null>(null);
  readonly history = signal<HistoryEntry[]>([]);
  readonly error = signal('');

  readonly customerForm = this.fb.group({
    name: ['', [Validators.required, Validators.maxLength(120)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(180)]],
  });

  readonly requestForm = this.fb.group({
    customerId: [0, Validators.min(1)],
    title: ['', [Validators.required, Validators.maxLength(160)]],
    description: ['', [Validators.required, Validators.maxLength(2000)]],
  });

  readonly note = this.fb.control('', Validators.maxLength(500));

  ngOnInit() {
    if (this.auth.isStaff()) {
      this.load();
    }
  }

  load() {
    this.api.requests().subscribe({ next: (r) => this.requests.set(r), error: (e) => this.fail(e) });
    this.api.customers().subscribe({ next: (c) => this.customers.set(c), error: (e) => this.fail(e) });
  }

  addCustomer() {
    this.error.set('');
    this.api.createCustomer(this.customerForm.getRawValue()).subscribe({
      next: (customer) => {
        this.customers.update((all) => [...all, customer]);
        this.requestForm.patchValue({ customerId: customer.id });
        this.customerForm.reset();
      },
      error: (e) => this.fail(e),
    });
  }

  addRequest() {
    this.error.set('');
    this.api.createRequest(this.requestForm.getRawValue()).subscribe({
      next: () => {
        this.requestForm.reset();
        this.load();
      },
      error: (e) => this.fail(e),
    });
  }

  select(request: ServiceRequest) {
    this.selected.set(request);
    this.history.set([]);
    this.note.reset();
    this.loadHistory(request.id);
  }

  move(request: ServiceRequest, status: Status) {
    this.error.set('');
    this.api.changeStatus(request.id, status, this.note.value).subscribe({
      next: (updated) => {
        this.requests.update((all) => all.map((r) => (r.id === updated.id ? updated : r)));
        this.selected.set(updated);
        this.note.reset();
        this.loadHistory(updated.id);
      },
      error: (e) => {
        this.fail(e);
        this.load();
      },
    });
  }

  private loadHistory(id: number) {
    this.api.history(id).subscribe({
      next: (entries) => {
        // Ignore a late response for a request that is no longer selected.
        if (this.selected()?.id === id) {
          this.history.set(entries);
        }
      },
      error: (e) => this.fail(e),
    });
  }

  private fail(error: { status?: number; error?: unknown }) {
    this.error.set(errorMessage(error));
  }
}
