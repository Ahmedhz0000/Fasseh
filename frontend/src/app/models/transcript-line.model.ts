/**
 * TranscriptLine Interface.
 * 
 * Model representation of a single unit of speech captured by our speech recognition service
 * and forwarded to our WebSocket broker.
 */
export interface TranscriptLine {
  meetingId: string;
  text: string;
  speaker: string;
  timestamp: string;
  language?: string;
  confidence?: number;
  type?: string;
}
