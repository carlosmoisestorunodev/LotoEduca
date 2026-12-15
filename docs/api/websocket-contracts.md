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
* **`intervalSeconds`:** Valores permitidos: `3`, `5` o `10` segundos (valor por defecto: `5`).
```json
{
  "playerName": "Carlos",
  "deckId": "math-multiplication",
  "intervalSeconds": 5
}
```

### Unirse a Sala
* **Destino:** `/app/room/{roomCode}/join`
```json
{
  "playerName": "Ana"
}
```

### Actualizar Configuración (Solo Anfitrión)
* **Destino:** `/app/room/{roomCode}/config`
* **`intervalSeconds`:** Valores permitidos: `3`, `5` o `10` segundos (valor por defecto: `5`).
```json
{
  "deckId": "chemistry-elements",
  "intervalSeconds": 10
}
```

### Iniciar Partida (Solo Anfitrión, mínimo 2 jugadores)
* **Destino:** `/app/room/{roomCode}/start`
```json
{}
```

### Marcar Celda
* **Destino:** `/app/room/{roomCode}/mark`
```json
{
  "cellIndex": 5
}
```

### Solicitar Revancha / Volver al Lobby
* **Destino:** `/app/room/{roomCode}/rematch`
* **Comportamiento:** Reinicia una sala en estado `FINISHED` de vuelta a `WAITING_FOR_PLAYERS` (limpiando el mazo barajado, las cartas cantadas, los tableros y `markedCount = 0` de cada jugador) y publica `ROOM_STATE_UPDATED` en `/topic/room/{roomCode}`. Es idempotente si la sala ya se encuentra en `WAITING_FOR_PLAYERS`.
```json
{}
```
