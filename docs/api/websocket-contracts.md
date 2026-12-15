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

### Abandonar Sala / Partida (Forfeit)
* **Destino:** `/app/room/{roomCode}/leave`
* **Comportamiento:** Remueve al jugador de la sala sin cerrar su conexión WebSocket STOMP (liberando su sesión para crear/unirse a otra sala). Si la sala estaba en `PLAYING`, registra al jugador en el historial con `outcome: "ABANDONED"` y:
  * Si queda 1 jugador: finaliza la partida (`GAME_OVER` con `reason: "OPPONENT_ABANDONED"`, ganador el último jugador activo y `standings` completo).
  * Si quedan 2 o más jugadores: la partida continúa y se publica `ROOM_STATE_UPDATED` (migrando el host si corresponde).
```json
{}
```

---

## 2. Eventos de Fin de Partida y Errores Relevantes

### `GAME_OVER` (`/topic/room/{roomCode}`)
* **`reason`:** `WINNER_FOUND`, `DECK_EXHAUSTED`, `INSUFFICIENT_PLAYERS` o `OPPONENT_ABANDONED`.
* **`standings`:** Historial completo de la ronda combinando jugadores activos (`WINNER`, `LOST`) y jugadores que abandonaron (`ABANDONED`).
```json
{
  "type": "GAME_OVER",
  "timestamp": "2026-12-15T17:30:00Z",
  "payload": {
    "reason": "OPPONENT_ABANDONED",
    "winnerId": "p-1",
    "winnerName": "Carlos",
    "winningLine": [],
    "standings": [
      { "playerId": "p-1", "playerName": "Carlos", "markedCount": 2, "outcome": "WINNER" },
      { "playerId": "p-2", "playerName": "Ana", "markedCount": 1, "outcome": "ABANDONED" }
    ]
  }
}
```

### `ERROR` (`/user/queue/errors`)
* **`GAME_IN_PROGRESS`:** Devuelto al intentar unirse (`/app/room/{roomCode}/join`) a una sala que se encuentra en estado `PLAYING` o `COUNTDOWN` (`"La partida está en curso. Espera a que termine para unirte nuevamente."`).
