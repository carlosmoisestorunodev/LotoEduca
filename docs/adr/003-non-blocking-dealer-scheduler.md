# ADR-003: Motor cantador no bloqueante por sala y control de concurrencia

* **Estado:** Aceptado
* **Fecha:** 2026-12-02
* **Contexto:** Emisión automática de cartas cada 3–5 segundos y validación simultánea de jugadas.

## Contexto
Cada sala activa debe cantar una carta nueva según su intervalo configurado (3–5s) de forma independiente. Además, en un juego multijugador en tiempo real existe una condición de carrera crítica: dos jugadores pueden completar 4 en línea en el mismo milisegundo, o un jugador puede enviar una jugada justo mientras el servidor está cantando la siguiente carta o cerrando la sala.

## Decisión
1. Utilizar un `TaskScheduler` (respaldado por `ThreadPoolTaskScheduler`) para programar una tarea periódica (`ScheduledFuture<?>`) independiente por cada sala activa, guardando su referencia para cancelarla inmediatamente al terminar la partida o desconectarse todos los jugadores.
2. Proteger todas las mutaciones de estado de una sala (cantar carta, marcar celda, verificar victoria, desconexión) con un **`ReentrantLock` dedicado por instancia de `GameRoom`**.

## Consecuencias
* **Positivas:** Cero bloqueo de los hilos del broker WebSocket, aislamiento total entre salas (una sala lenta o saturada no afecta a las demás) y garantía estricta de un único ganador en caso de empates al milisegundo.
* **Negativas:** Si ocurre una excepción no controlada al finalizar una sala y no se cancela el `ScheduledFuture<?>`, se produciría un *memory leak* de tareas huérfanas.
* **Mitigación:** Encapsular la cancelación del scheduler en un bloque `try/finally` dentro del cierre de partida y en el listener de `SessionDisconnectEvent`, cubierto con tests unitarios específicos.