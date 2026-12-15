# 🎴 Lotería Educativa Multijugador (Real-Time)

[![Backend CI](https://img.shields.io/badge/Backend_CI-Passing-brightgreen?style=flat-square&logo=githubactions)](./.github/workflows/backend-ci.yml)
[![Client CI](https://img.shields.io/badge/libGDX_Client-Passing-brightgreen?style=flat-square&logo=githubactions)](./.github/workflows/client-ci.yml)
[![Java](https://img.shields.io/badge/Java-21-orange?style=flat-square&logo=openjdk)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.x-6DB33F?style=flat-square&logo=springboot)](https://spring.io/projects/spring-boot)
[![libGDX](https://img.shields.io/badge/libGDX-Android-E74A45?style=flat-square)](https://libgdx.com/)

Juego multijugador en tiempo real para Android inspirado en la lotería mexicana, diseñado con una arquitectura **Server-Authoritative** y contenido educativo **Data-Driven**.

Un anfitrión crea una sala, selecciona una temática de 54 cartas (Matemáticas, Química o Inglés), configura el ritmo de canto (3–5 segundos) y comparte un código único para competir entre **2 y 4 jugadores**. Cada jugador recibe una matriz única de **4x4** respuestas; el servidor canta las preguntas, valida cada jugada en tiempo real y determina al ganador al completar **4 en línea** (horizontal, vertical o diagonal).

> 📹 **Demo en vivo:** `[Insertar aquí GIF o video corto de 2 emuladores jugando en tiempo real]`

---

## 🏛️ Arquitectura y Decisiones de Ingeniería

El proyecto evita el antipatrón común de confiar en el cliente. Toda la lógica crítica (barajado, canto temporizado, validación de celdas y detección de victoria) reside en el servidor bajo una **Arquitectura Hexagonal (Ports & Adapters)**.

### Principios Clave
* **Server-Authoritative & Concurrencia:** Cada sala protege sus transiciones de estado con un bloqueo dedicado (`ReentrantLock`), eliminando *race conditions* cuando dos jugadores reclaman una línea ganadora en el mismo milisegundo.
* **Motor de Turnos No Bloqueante:** Un `TaskScheduler` independiente por sala emite cartas cada 3–5 segundos sin bloquear los hilos de red del broker STOMP, cancelándose automáticamente al finalizar la partida o desconectarse los jugadores.
* **Diseño Data-Driven:** Las temáticas están desacopladas del código fuente en archivos JSON validados por esquema (`/datasets`), permitiendo añadir nuevas materias sin recompilar el backend.
* **Thread-Safety en Cliente (libGDX):** Los eventos entrantes de WebSocket se procesan en un hilo de red secundario y se despachan al hilo de renderizado OpenGL exclusivamente mediante `Gdx.app.postRunnable()`.

### Documentación Técnica
* **Diagramas de Sistema (Mermaid):**
  * [Modelo C4 — Contenedores](./docs/diagrams/c4-containers.mmd)
  * [Máquina de Estados de la Sala](./docs/diagrams/room-state-machine.mmd)
  * [Diagrama de Secuencia — Ciclo de una Carta](./docs/diagrams/card-cycle-sequence.mmd)
* **Architecture Decision Records (ADRs):**
  * [ADR-001: WebSocket con STOMP sobre WebSocket puro](./docs/adr/001-websocket-stomp.md)
  * [ADR-002: Repositorio en memoria preparado para Redis](./docs/adr/002-in-memory-state-repository.md)
  * [ADR-003: Scheduler no bloqueante por sala](./docs/adr/003-non-blocking-dealer-scheduler.md)
  * [ADR-004: Mazos educativos Data-Driven en JSON](./docs/adr/004-data-driven-decks.md)
* **Contratos API:** [Especificación de canales y payloads STOMP](./docs/api/websocket-contracts.md)

---

## 🤖 AI-Assisted Engineering Workflow

Este proyecto fue desarrollado aplicando un flujo de trabajo moderno donde el **desarrollador Senior gobierna la arquitectura, los contratos y la calidad**, mientras los agentes de IA (**Antigravity** y **Jules**) actúan como aceleradores de implementación bajo especificaciones estrictas.

| Dimensión | Responsabilidad Senior (Humano) | Delegación a Agentes (Antigravity / Jules) |
| :--- | :--- | :--- |
| **Arquitectura y Contratos** | Diseño hexagonal, máquina de estados, contratos STOMP, ADRs y estrategia de concurrencia (`ReentrantLock`). | Generación de DTOs inmutables (`record`), mappers y clases base a partir de los contratos aprobados. |
| **Lógica Core** | Definición del algoritmo de validación 4x4, prevención de *memory leaks* en schedulers y *code review* línea por línea. | Implementación de casos de uso y generación de suites de tests unitarios (casos borde, empates, desconexiones). |
| **Datasets Educativos** | Diseño del `deck.schema.json` y reglas de unicidad para evitar respuestas ambiguas. | Generación y validación de los 3 mazos completos de 54 cartas (Matemáticas, Química, Inglés). |
| **Frontend (libGDX)** | Arquitectura de pantallas (`Screen`), desacoplamiento de red y sincronización con el hilo OpenGL. | Maquetación de tablas responsivas en Scene2D, animaciones de feedback (*shake* / resaltado) y boilerplate UI. |

> **Regla del repositorio:** Ningún código generado por agentes llega a `main` sin pasar por revisión manual de arquitectura, pruebas automatizadas en CI y validación de contratos.

---

## 🛠️ Stack Tecnológico

| Capa | Tecnologías |
| :--- | :--- |
| **Backend** | Java 21, Spring Boot 3, Spring WebSocket (STOMP), Gradle (Kotlin DSL) |
| **Cliente Móvil** | Android, Kotlin, libGDX, Scene2D, OkHttp (STOMP 1.2), Gradle |
| **Datos (Data-Driven)** | JSON + JSON Schema (54 cartas por temática) |
| **Testing & QA** | JUnit 5, Mockito, Spring Boot Test (`WebSocketStompClient` E2E) |
| **DevOps & Docs** | Docker, Docker Compose, GitHub Actions (CI), Mermaid.js, Conventional Commits |

---

## 📂 Estructura del Monorepo

```text
loteria-educativa/
├── backend/         # Spring Boot 3 (Arquitectura Hexagonal: domain / application / infrastructure)
├── client/          # Aplicación Android con libGDX (core + android launcher)
├── datasets/        # Mazos JSON de 54 cartas + deck.schema.json
├── docs/            # ADRs, diagramas Mermaid, contratos WebSocket y wireframes UX
└── .github/         # Pipelines de integración continua (CI)

🚀 Cómo Ejecutar Localmente
Prerrequisitos
Docker & Docker Compose (recomendado para el backend) o JDK 21.

Android Studio (para compilar y ejecutar el cliente libGDX en emulador o dispositivo físico).

1. Levantar el Backend
Bash
docker-compose up --build
El servidor WebSocket quedará escuchando en ws://localhost:8080/ws.

(Alternativa sin Docker):

Bash
cd backend
./gradlew bootRun
2. Ejecutar el Cliente Android (libGDX)
Abre la carpeta /client en Android Studio.

Configura la URL del servidor en client/core/src/main/java/com/loteria/client/network/NetworkConfig.java (usa 10.0.2.2:8080 si pruebas desde el emulador de Android).

Ejecuta el módulo android en 2 o más emuladores para probar el modo multijugador en tiempo real.

🧪 Estrategia de Testing
Bash
# Ejecutar tests unitarios (dominio 4x4, generador de tableros) e integración WebSocket
cd backend
./gradlew test
Cobertura crítica incluida:

Validación de las 10 combinaciones ganadoras en matriz 4x4 (4 filas, 4 columnas, 2 diagonales) y rechazo de falsos positivos.

Generación de tableros únicos sin duplicados dentro del mazo de 54 cartas.

Tests de integración E2E simulando múltiples clientes STOMP conectándose a una sala, recibiendo cartas y validando jugadas concurrentes.

🗺️ Roadmap
[x] Arquitectura Hexagonal, ADRs y Diagramas C4/Secuencia

[x] Contratos WebSocket y Esquema Data-Driven (54 cartas)

[x] Motor de salas multijugador y Scheduler no bloqueante

[x] Cliente Android libGDX con tablero interactivo 4x4

[ ] Persistencia distribuida con Redis Pub/Sub para escalado horizontal

👤 Autor
Ing. carlos Moises Toruño — Senior Software Engineer

LinkedIn: www.linkedin.com/in/carlosmoisestoruno · Portafolio


<ElicitationsGroup message="Para cerrar la fase de diseño (Epic 1) y dejar todo listo para programar con tus agentes:">
  <Elicitation label="Diseñar los contratos WebSocket y el JSON Schema de 54 cartas" query="Diseña el documento websocket-contracts.md con todos los canales STOMP y payloads JSON, más el archivo deck.schema.json para las 54 cartas."/>
  <Elicitation label="Redactar los 4 ADRs en Markdown para /docs/adr" query="Redacta los 4 Architecture Decision Records (ADRs) en formato Markdown listos para guardar en /docs/adr."/>
  <Elicitation label="Crear el primer prompt técnico para delegar LOT-03 a tus agentes" query="Redacta un prompt técnico de nivel Senior para delegar la tarea LOT-03 (generación de los 3 datasets JSON de 54 cartas sin respuestas ambiguas) a Antigravity o Jules."/>
</ElicitationsGroup>