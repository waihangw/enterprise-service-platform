export type Status = 'BOOKED' | 'IN_WORKSHOP' | 'READY' | 'COLLECTED';
export type Role = 'USER' | 'SUPPORT' | 'ADMIN';

/** Mirrors the lifecycle rules in the backend's ServiceRequestStatus, which stays authoritative. */
export const NEXT_STATUSES: Record<Status, Status[]> = {
  BOOKED: ['IN_WORKSHOP'],
  IN_WORKSHOP: ['READY'],
  READY: ['IN_WORKSHOP', 'COLLECTED'],
  COLLECTED: [],
};

export interface Customer {
  id: number;
  name: string;
  email: string;
}

export type Priority = 'LOW' | 'NORMAL' | 'URGENT';

export interface Vehicle {
  id: number;
  customerId: number;
  customerName: string;
  plateNumber: string;
  make: string;
  model: string;
  year: number;
}

export interface ServiceRequest {
  id: number;
  customerId: number;
  customerName: string;
  /** Vehicle fields are null on job cards created before vehicles were recorded. */
  vehicleId: number | null;
  plateNumber: string | null;
  vehicleName: string | null;
  mileage: number | null;
  priority: Priority;
  title: string;
  description: string;
  status: Status;
  createdAt: string;
}

export interface HistoryEntry {
  id: number;
  previousStatus: Status | null;
  newStatus: Status;
  note: string | null;
  changedAt: string;
}
