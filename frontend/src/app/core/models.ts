export type Status = 'OPEN' | 'IN_PROGRESS' | 'RESOLVED' | 'CLOSED';
export type Role = 'USER' | 'SUPPORT' | 'ADMIN';

/** Mirrors the lifecycle rules in the backend's ServiceRequestStatus, which stays authoritative. */
export const NEXT_STATUSES: Record<Status, Status[]> = {
  OPEN: ['IN_PROGRESS'],
  IN_PROGRESS: ['RESOLVED'],
  RESOLVED: ['IN_PROGRESS', 'CLOSED'],
  CLOSED: [],
};

export interface Customer {
  id: number;
  name: string;
  email: string;
}

export interface ServiceRequest {
  id: number;
  customerId: number;
  customerName: string;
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
