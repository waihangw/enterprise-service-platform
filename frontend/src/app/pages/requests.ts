import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, DestroyRef, effect, ElementRef, inject, OnInit, signal, viewChild } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Api, errorMessage } from '../core/api';
import { Auth } from '../core/auth';
import { statusSummary } from '../core/status-summary';
import { Customer, HistoryEntry, NEXT_STATUSES, Priority, ServiceRequest, Status, Vehicle } from '../core/models';

@Component({
  selector: 'app-requests',
  imports: [ReactiveFormsModule, DatePipe, DecimalPipe],
  templateUrl: './requests.html',
  host: { '(document:keydown.escape)': 'close()' },
})
export class Requests implements OnInit {
  private readonly api = inject(Api);
  private readonly fb = inject(FormBuilder).nonNullable;
  readonly auth = inject(Auth);
  readonly next = NEXT_STATUSES;

  readonly requests = signal<ServiceRequest[]>([]);
  readonly customers = signal<Customer[]>([]);
  readonly vehicles = signal<Vehicle[]>([]);
  readonly selected = signal<ServiceRequest | null>(null);
  readonly history = signal<HistoryEntry[]>([]);
  readonly error = signal('');
  readonly loading = signal(false);
  readonly notice = signal('');
  readonly dragged = signal<ServiceRequest | null>(null);

  readonly columns: { status: Status; label: string }[] = [
    { status: 'BOOKED', label: 'Booked' },
    { status: 'IN_WORKSHOP', label: 'In workshop' },
    { status: 'READY', label: 'Ready for collection' },
    { status: 'COLLECTED', label: 'Collected' },
  ];
  readonly search = this.fb.control('');
  private readonly query = toSignal(this.search.valueChanges, { initialValue: '' });
  readonly board = computed(() => {
    const q = this.query().trim().toLowerCase();
    const matches = this.requests().filter((r) =>
      `#${r.id} ${r.plateNumber ?? ''} ${r.title} ${r.customerName}`.toLowerCase().includes(q),
    );
    // Urgent jobs sit at the top of their column.
    const rank = { URGENT: 0, NORMAL: 1, LOW: 2 };
    return this.columns.map((c) => ({
      ...c,
      items: matches
        .filter((r) => r.status === c.status)
        .sort((a, b) => rank[a.priority] - rank[b.priority] || a.id - b.id),
    }));
  });

  private readonly requestDialog = viewChild<ElementRef<HTMLDialogElement>>('requestDialog');
  private readonly vehicleDialog = viewChild<ElementRef<HTMLDialogElement>>('vehicleDialog');
  private readonly customerDialog = viewChild<ElementRef<HTMLDialogElement>>('customerDialog');

  readonly customerForm = this.fb.group({
    name: ['', [Validators.required, Validators.maxLength(120)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(180)]],
  });

  readonly vehicleForm = this.fb.group({
    customerId: [0, Validators.min(1)],
    plateNumber: ['', [Validators.required, Validators.maxLength(16), Validators.pattern('[A-Za-z0-9 ]+')]],
    make: ['', [Validators.required, Validators.maxLength(60)]],
    model: ['', [Validators.required, Validators.maxLength(60)]],
    year: [new Date().getFullYear(), [Validators.required, Validators.min(1900), Validators.max(2100)]],
  });

  readonly requestForm = this.fb.group({
    vehicleId: [0, Validators.min(1)],
    mileage: [0, [Validators.required, Validators.min(0), Validators.max(2_000_000)]],
    priority: this.fb.control<Priority>('NORMAL'),
    title: ['', [Validators.required, Validators.maxLength(160)]],
    description: ['', [Validators.required, Validators.maxLength(2000)]],
  });

  readonly note = this.fb.control('', Validators.maxLength(500));

  constructor() {
    // Counts cover all requests, not just those matching the search box.
    effect(() => {
      const all = this.requests();
      statusSummary.set(
        this.auth.isStaff()
          ? this.columns.map((c) => ({ ...c, count: all.filter((r) => r.status === c.status).length }))
          : [],
      );
    });
    inject(DestroyRef).onDestroy(() => statusSummary.set([]));
  }

  ngOnInit() {
    if (this.auth.isStaff()) {
      this.load();
    }
  }

  label(status: Status) {
    return this.columns.find((c) => c.status === status)!.label;
  }

  open(dialog: 'request' | 'vehicle' | 'customer') {
    this.error.set('');
    const ref = { request: this.requestDialog, vehicle: this.vehicleDialog, customer: this.customerDialog }[dialog]();
    ref?.nativeElement.showModal();
  }

  close() {
    this.selected.set(null);
  }

  canDrop(status: Status) {
    const request = this.dragged();
    return !!request && this.next[request.status].includes(status);
  }

  dragStart(event: DragEvent, request: ServiceRequest) {
    // Firefox only starts a drag when some data is attached.
    event.dataTransfer?.setData('text/plain', String(request.id));
    this.dragged.set(request);
  }

  drop(event: DragEvent, status: Status) {
    event.preventDefault();
    const request = this.dragged();
    if (request && this.canDrop(status)) {
      this.move(request, status);
    }
    this.dragged.set(null);
  }

  load() {
    this.loading.set(true);
    this.api.requests().subscribe({
      next: (r) => {
        this.requests.set(r);
        this.loading.set(false);
      },
      error: (e) => {
        this.loading.set(false);
        this.fail(e);
      },
    });
    this.api.vehicles().subscribe({ next: (v) => this.vehicles.set(v), error: (e) => this.fail(e) });
    this.api.customers().subscribe({ next: (c) => this.customers.set(c), error: (e) => this.fail(e) });
  }

  addCustomer() {
    this.error.set('');
    this.api.createCustomer(this.customerForm.getRawValue()).subscribe({
      next: (customer) => {
        this.customers.update((all) => [...all, customer]);
        this.vehicleForm.patchValue({ customerId: customer.id });
        this.customerForm.reset();
        this.customerDialog()?.nativeElement.close();
        this.notice.set(`Added ${customer.name}`);
      },
      error: (e) => this.fail(e),
    });
  }

  addVehicle() {
    this.error.set('');
    this.api.createVehicle(this.vehicleForm.getRawValue()).subscribe({
      next: (vehicle) => {
        this.vehicles.update((all) => [...all, vehicle]);
        this.requestForm.patchValue({ vehicleId: vehicle.id });
        this.vehicleForm.reset();
        this.vehicleDialog()?.nativeElement.close();
        this.notice.set(`Added ${vehicle.plateNumber}`);
      },
      error: (e) => this.fail(e),
    });
  }

  addRequest() {
    this.error.set('');
    this.api.createRequest(this.requestForm.getRawValue()).subscribe({
      next: () => {
        this.requestForm.reset();
        this.requestDialog()?.nativeElement.close();
        this.notice.set('Job card created');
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
    // Collected is final in the backend, so confirm before a button press or a drop commits it.
    if (status === 'COLLECTED' && !confirm(`Mark job #${request.id} as collected? This cannot be undone.`)) {
      return;
    }
    this.error.set('');
    // The note belongs to the request open in the panel, not to a dragged card.
    const note = this.selected()?.id === request.id ? this.note.value : '';
    this.api.changeStatus(request.id, status, note).subscribe({
      next: (updated) => {
        this.requests.update((all) => all.map((r) => (r.id === updated.id ? updated : r)));
        this.notice.set(`#${updated.id} moved to ${this.label(updated.status)}`);
        if (this.selected()?.id === updated.id) {
          this.selected.set(updated);
          this.note.reset();
          this.loadHistory(updated.id);
        }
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
