import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Customer, HistoryEntry, Priority, ServiceRequest, Status, Vehicle } from './models';

@Injectable({ providedIn: 'root' })
export class Api {
  private readonly http = inject(HttpClient);

  customers() {
    return this.http.get<Customer[]>('/api/customers');
  }

  createCustomer(body: { name: string; email: string }) {
    return this.http.post<Customer>('/api/customers', body);
  }

  vehicles() {
    return this.http.get<Vehicle[]>('/api/vehicles');
  }

  createVehicle(body: Omit<Vehicle, 'id' | 'customerName'>) {
    return this.http.post<Vehicle>('/api/vehicles', body);
  }

  requests() {
    return this.http.get<ServiceRequest[]>('/api/service-requests');
  }

  createRequest(body: {
    vehicleId: number;
    mileage: number;
    priority: Priority;
    title: string;
    description: string;
  }) {
    return this.http.post<ServiceRequest>('/api/service-requests', body);
  }

  changeStatus(id: number, status: Status, note: string) {
    return this.http.patch<ServiceRequest>(`/api/service-requests/${id}/status`, { status, note });
  }

  history(id: number) {
    return this.http.get<HistoryEntry[]>(`/api/service-requests/${id}/history`);
  }
}

export function errorMessage(error: { status?: number; error?: any }): string {
  const fields: { field: string; message: string }[] | undefined = error.error?.fieldErrors;
  if (fields?.length) {
    return fields.map((f) => `${f.field}: ${f.message}`).join(', ');
  }
  return error.error?.message ?? error.error?.detail ?? `Request failed (${error.status ?? 'network'})`;
}
