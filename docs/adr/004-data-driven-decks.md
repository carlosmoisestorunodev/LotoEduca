# ADR-004: Mazos educativos Data-Driven en JSON validados por esquema

* **Estado:** Aceptado
* **Fecha:** 2026-12-02
* **Contexto:** Gestión de temáticas educativas de 54 cartas (Matemáticas, Química, Inglés).

## Contexto
Codificar las 54 cartas de cada temática directamente en clases Java o enums acopla el contenido educativo al ciclo de compilación y despliegue del backend. Además, en juegos de asociación pregunta-respuesta existe el riesgo de introducir respuestas ambiguas o duplicadas dentro del mismo mazo (por ejemplo, `2 x 6` y `3 x 4` compartiendo la respuesta `12`).

## Decisión
Almacenar cada temática como un archivo JSON independiente en `/datasets/` (cargado al iniciar el servidor mediante un puerto `DeckProvider`), regido por un contrato estricto en `datasets/schema/deck.schema.json`.
Cada carta contendrá `id`, `question` (lo que canta el servidor) y `answer` (lo que aparece en la matriz 4x4 del jugador).

## Consecuencias
* **Positivas:** Permite agregar nuevas materias (Historia, Geografía, Programación) o corregir preguntas sin recompilar el código Java. Facilita la generación y validación automatizada de datasets mediante agentes de IA.
* **Negativas:** Un error de sintaxis o una respuesta duplicada en un JSON podría romper la carga del servidor en tiempo de ejecución.
* **Mitigación:** El `JsonDeckLoader` validará al arranque (y en el pipeline de CI) que cada archivo cumpla el JSON Schema, contenga exactamente 54 cartas y garantice unicidad estricta en el campo `answer`.