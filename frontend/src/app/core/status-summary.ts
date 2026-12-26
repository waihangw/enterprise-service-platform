import { signal } from '@angular/core';
import { Status } from './models';

export interface StatusCount {
  status: Status;
  label: string;
  count: number;
}

/** Live counts published by the board and shown in the top bar. */
export const statusSummary = signal<StatusCount[]>([]);
