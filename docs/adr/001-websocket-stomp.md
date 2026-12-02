# ADR-001: Uso de WebSocket con STOMP sobre WebSocket puro

* **Estado:** Aceptado
* **Fecha:** 2026-12-02
* **Contexto:** Comunicación en tiempo real entre Backend (Spring Boot) y Cliente (Android / libGDX).

## Contexto
El juego requiere comunicación bidireccional de baja latencia para gestionar salas de 2 a 4 jugadores: broadcasts de cartas cantadas cada 3–5 segundos, recepción de jugadas (`MARK_CELL`) y notificaciones privadas de error cuando un jugador marca una celda inválida.

Usar WebSocket puro (`TextWebSocketHandler`) obliga a diseñar, mantener y testear un protocolo propio de enrutamiento de mensajes, manejo de suscripciones por sala y gestión manual de sesiones por usuario.

## Decisión
Adoptar **Spring WebSocket con el subprotocolo STOMP** (Simple Text Oriented Messaging Protocol).
* Los eventos públicos de sala se publicarán en `/topic/room/{roomCode}`.
* Los comandos del cliente entrarán por `/app/room/{roomCode}/{action}`.
* Los errores de validación y la entrega inicial del tablero privado 4x4 se enviarán por colas privadas de usuario (`/user/queue/errors` y `/user/queue/board`).

## Consecuencias
* **Positivas:** Enrutamiento declarativo con `@MessageMapping`, soporte nativo para mensajes privados por sesión, integración directa con `WebSocketStompClient` para tests E2E y camino directo para escalar a un broker externo (RabbitMQ / ActiveMQ) si fuera necesario.
* **Negativas:** Ligero *overhead* en el tamaño de las tramas por los headers STOMP y necesidad de usar un cliente STOMP compatible en Android/libGDX.
* **Mitigación:** El volumen de mensajes por sala es bajo (1 carta cada 3–5s + pocos clics), por lo que el *overhead* de STOMP es despreciable frente al ahorro en complejidad de código.