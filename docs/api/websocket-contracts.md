# Contratos de Comunicación WebSocket (STOMP)

* **Endpoint de conexión:** `ws://{host}:8080/ws`
* **Formato de mensajes:** JSON (UTF-8)
* **Prefijos configurados:**
  * Cliente -> Servidor (Comandos): `/app`
  * Servidor -> Sala (Broadcast): `/topic/room/{roomCode}`
  * Servidor -> Jugador (Privado): `/user/queue/{channel}`

---

## 1. Comandos del Cliente (`/app/...`)

### Crear Sala
* **Destino:** `/app/room/create`
```json
{
  "playerName": "Carlos",
  "deckId": "math-multiplication",
  "intervalSeconds": 4
}