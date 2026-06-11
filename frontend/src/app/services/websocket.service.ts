import { Injectable, OnDestroy } from '@angular/core';
import { Observable, Subject, BehaviorSubject } from 'rxjs';
import { Client, Message } from '@stomp/stompjs';
import { TranscriptLine } from '../models/transcript-line.model';
import { environment } from '../../environments/environment';
import SockJS from 'sockjs-client';

/**
 * WebSocket Service.
 * 
 * Handles real-time client-server communication using the STOMP protocol
 * on top of a SockJS transport wrapper.
 * 
 * Architectural decisions:
 * - STOMP is used over raw WebSockets because it supports logical routing endpoints
 *   (topics/subscriptions) natively on the broker.
 * - SockJS is used to handle situations where WebSockets are blocked by proxies or
 *   restrictive firewalls, falling back to HTTP long polling.
 * - Auto-reconnection is enabled by default to survive transient network issues.
 */
@Injectable({
  providedIn: 'root'
})
export class WebSocketService implements OnDestroy {
  private client: Client | null = null;
  private connectionStatus$ = new BehaviorSubject<boolean>(false);
  private messageSubject$ = new Subject<TranscriptLine>();

  constructor() {}

  /**
   * Status observable indicating connection state.
   */
  get connectionStatus(): Observable<boolean> {
    return this.connectionStatus$.asObservable();
  }

  /**
   * Connect to the WebSocket broker and subscribe to the transcription topic.
   * 
   * @param meetingId The meeting channel to listen to.
   * @returns Observable emitting new transcript lines.
   */
  connect(meetingId: string): Observable<TranscriptLine> {
    if (this.client && this.client.connected) {
      return this.messageSubject$.asObservable();
    }

    // Instantiating the STOMP Client
    this.client = new Client({
      // SockJS transport fallback wrapper factory
      webSocketFactory: () => new SockJS(environment.wsUrl),
      reconnectDelay: 5000, // Reconnect automatically every 5 seconds on connection drop
      debug: (str) => {
        console.debug('[STOMP Debug] ' + str);
      },
      onConnect: (frame) => {
        console.log('[WebSocketService] Connected to broker: ' + frame);
        this.connectionStatus$.next(true);

        // Subscribe to the meeting-specific topic channel
        const topic = `/topic/transcript/${meetingId}`;
        console.log(`[WebSocketService] Subscribing to topic: ${topic}`);
        
        this.client?.subscribe(topic, (message: Message) => {
          try {
            const parsedData: TranscriptLine = JSON.parse(message.body);
            this.messageSubject$.next(parsedData);
          } catch (e) {
            console.error('[WebSocketService] Failed to parse message body', e);
          }
        });
      },
      onDisconnect: () => {
        console.warn('[WebSocketService] Disconnected from broker.');
        this.connectionStatus$.next(false);
      },
      onStompError: (frame) => {
        console.error('[WebSocketService] STOMP Protocol Error: ', frame.headers['message']);
        console.error('[WebSocketService] Detail: ', frame.body);
        this.connectionStatus$.next(false);
      },
      onWebSocketClose: () => {
        console.warn('[WebSocketService] Underlying WebSocket connection closed.');
        this.connectionStatus$.next(false);
      }
    });

    console.log('[WebSocketService] Initializing connection to ' + environment.wsUrl);
    this.client.activate();

    return this.messageSubject$.asObservable();
  }

  /**
   * Terminate connection to the WebSocket broker.
   */
  disconnect(): void {
    if (this.client) {
      console.log('[WebSocketService] Deactivating client connection...');
      this.client.deactivate();
      this.connectionStatus$.next(false);
    }
  }

  ngOnDestroy(): void {
    this.disconnect();
  }
}
