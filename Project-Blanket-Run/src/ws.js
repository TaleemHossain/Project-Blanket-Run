import { Client } from '@stomp/stompjs';

const WS_URL = import.meta.env.VITE_WS_URL || 'ws://localhost:8080/ws';

export function createStompClient(accessToken, { onMessage, onNotification, onNewRequest, onConnect }) {
  const client = new Client({
    brokerURL: WS_URL,
    connectHeaders: {
      Authorization: `Bearer ${accessToken}`,
    },
    reconnectDelay: 5000,
    onConnect: () => {
      client.subscribe('/user/queue/messages', (frame) => {
        if (onMessage) onMessage(JSON.parse(frame.body));
      });
      client.subscribe('/user/queue/notifications', (frame) => {
        if (onNotification) onNotification(JSON.parse(frame.body));
      });
      client.subscribe('/topic/requests', (frame) => {
        if (onNewRequest) onNewRequest(JSON.parse(frame.body));
      });
      if (onConnect) onConnect();
    },
  });

  client.activate();
  return client;
}
