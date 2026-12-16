# Guía de Despliegue en Producción — LotoEduca (Docker + Google Cloud Run)

Esta guía documenta cómo probar localmente el backend contenerizado, desplegarlo en **Google Cloud Run** con costo mínimo (`min-instances=0`, `max-instances=1`, `--session-affinity`), mapear un subdominio personalizado con TLS automático (`wss://`) y compilar los clientes **Desktop (LWJGL3)** y **Android (APK)**.

---

## 1. Prueba Local con Docker Compose

Desde la **raíz del monorepo** (`LotoEduca/`):

```bash
docker compose up --build
```

Verifica el endpoint de salud HTTP y el arranque de los 3 mazos:

```bash
curl http://localhost:8080/api/health
# Esperado: {"status":"UP"}
```

Para construir únicamente la imagen manualmente desde la raíz:

```bash
docker build -f backend/Dockerfile -t lotoeduca-backend:local .
```

Para detener el contenedor:

```bash
docker compose down
```

---

## 2. Despliegue en Google Cloud Run (`min=0`, `max=1`)

> **Por qué `max-instances=1` y `--session-affinity`:** El estado de salas reside en memoria (`InMemoryRoomRepository`, ver ADR-002). Fijar `max-instances=1` garantiza que todos los jugadores se conecten a la misma instancia, mientras `min-instances=0` mantiene el costo en `$0` cuando nadie está jugando (con arranque en frío ~4–6s manejado automáticamente por el cliente).

### 2.1. Prerrequisitos (una sola vez)

```bash
export PROJECT_ID="tu-proyecto-gcp"
export REGION="us-central1"
export REPO_NAME="lotoeduca"
export IMAGE_URI="${REGION}-docker.pkg.dev/${PROJECT_ID}/${REPO_NAME}/lotoeduca-backend:latest"

gcloud config set project "${PROJECT_ID}"
gcloud services enable run.googleapis.com cloudbuild.googleapis.com artifactregistry.googleapis.com

gcloud artifacts repositories create "${REPO_NAME}" \
  --repository-format=docker \
  --location="${REGION}" \
  --description="LotoEduca container images"
```

### 2.2. Construir y Subir Imagen con Cloud Build

Desde la **raíz del monorepo** (usa [cloudbuild.yaml](../cloudbuild.yaml) y [backend/Dockerfile](../backend/Dockerfile)):

```bash
gcloud builds submit \
  --config cloudbuild.yaml \
  --substitutions="_IMAGE_URI=${IMAGE_URI}" \
  .
```

### 2.3. Desplegar el Servicio en Cloud Run

```bash
gcloud run deploy lotoeduca-backend \
  --image "${IMAGE_URI}" \
  --region "${REGION}" \
  --port 8080 \
  --memory 512Mi \
  --cpu 1 \
  --min-instances 0 \
  --max-instances 1 \
  --session-affinity \
  --timeout 3600 \
  --allow-unauthenticated
```

Verifica que el despliegue responda `{"status":"UP"}`:

```bash
SERVICE_URL=$(gcloud run services describe lotoeduca-backend --region "${REGION}" --format='value(status.url)')
curl "${SERVICE_URL}/api/health"
```

---

## 3. Dominio Personalizado (`wss://lotoeduca.<tu-dominio>/ws`)

### 3.1. Crear el Domain Mapping en Cloud Run

```bash
gcloud beta run domain-mappings create \
  --service lotoeduca-backend \
  --domain lotoeduca.<tu-dominio> \
  --region us-central1
```

Consulta los registros DNS asignados:

```bash
gcloud beta run domain-mappings describe \
  --domain lotoeduca.<tu-dominio> \
  --region us-central1
```

### 3.2. Configurar DNS en Namecheap / Name.com / Cloudflare

En el panel DNS de tu dominio, agrega un registro **CNAME**:

| Tipo | Host / Nombre | Valor / Destino | TTL |
| :--- | :--- | :--- | :--- |
| `CNAME` | `lotoeduca` | `ghs.googlehosted.com.` | Automático / 300 |

> **Nota para Cloudflare:** Deja el proxy en modo **DNS only (nube gris)** durante el aprovisionamiento para que Google Cloud Run emita y renueve el certificado TLS automáticamente sin conflictos de WebSocket.

Espera unos minutos a que el certificado TLS quede activo y valida:

```bash
curl https://lotoeduca.<tu-dominio>/api/health
# Esperado: {"status":"UP"}
```

---

## 4. Compilar Clientes Apuntando a Producción (`wss://`)

### 4.1. APK para Dispositivo Android Físico

Desde `/client`:

```bash
./gradlew :android:assembleDebug -PlotoeducaWsUrl=wss://lotoeduca.<tu-dominio>/ws
```

En Windows PowerShell:

```powershell
.\gradlew.bat :android:assembleDebug -PlotoeducaWsUrl=wss://lotoeduca.<tu-dominio>/ws
```

El APK generado quedará en `client/android/build/outputs/apk/debug/android-debug.apk`. Puedes instalarlo en un teléfono conectado por USB con:

```bash
adb install -r android/build/outputs/apk/debug/android-debug.apk
```

### 4.2. Cliente Desktop (LWJGL3)

Desde `/client`:

```bash
./gradlew :lwjgl3:run -DLOTOEDUCA_WS_URL=wss://lotoeduca.<tu-dominio>/ws
```

En Windows PowerShell:

```powershell
.\gradlew.bat :lwjgl3:run "-DLOTOEDUCA_WS_URL=wss://lotoeduca.<tu-dominio>/ws"
```

*(Sin estos parámetros, el cliente sigue usando automáticamente `ws://10.0.2.2:8080/ws` en Android y `ws://localhost:8080/ws` en Desktop).*
