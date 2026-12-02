# ADR-002: Gestión de estado de salas en memoria con puerto preparado para Redis

* **Estado:** Aceptado
* **Fecha:** 2026-12-02
* **Contexto:** Persistencia del estado efímero de partidas activas (`GameRoom`, jugadores, tableros 4x4 y cartas cantadas).

## Contexto
El estado de una partida de lotería es altamente volátil (dura pocos minutos) y requiere lecturas y escrituras en milisegundos. Introducir una base de datos relacional (PostgreSQL) añade latencia innecesaria y complejidad de mapeo ORM para datos efímeros. Por otro lado, exigir Redis desde el día 1 complica el despliegue local para demostraciones de portafolio.

## Decisión
Implementar el almacenamiento de salas mediante un `ConcurrentHashMap<String, GameRoom>` en memoria, encapsulado detrás de un puerto de dominio (`RoomRepository`) siguiendo **Arquitectura Hexagonal**.

## Consecuencias
* **Positivas:** Latencia de acceso sub-milisegundo, cero dependencias externas para ejecutar el proyecto localmente o en CI, y tests de integración extremadamente rápidos.
* **Negativas:** El estado de las partidas activas se pierde si el servidor se reinicia, y el backend queda limitado a una sola instancia (sin escalado horizontal directo).
* **Mitigación:** Al depender únicamente de la interfaz `RoomRepository` en la capa de dominio, migrar a **Redis** (con *TTL* por sala y Pub/Sub) en una fase posterior solo requiere escribir un nuevo adaptador en `infrastructure/persistence` sin tocar la lógica del juego.