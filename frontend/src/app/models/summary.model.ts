/**
 * Summary Model representation.
 */
export interface Summary {
  id: number;
  meetingId: number;
  summaryText: string;
  keyDecisions: string;
  actionItems: string;
  risks: string;
  nextSteps: string;
  generatedAt: string;
}
