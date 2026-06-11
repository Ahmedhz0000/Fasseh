/**
 * Meeting Model representation.
 */
export interface Meeting {
  id: number;
  title: string;
  status: string;
  language: string;
  startedAt: string;
  endedAt?: string;
  createdAt: string;
}
