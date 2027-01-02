# Desarrollo y ejecución local

## Requisitos

- **Java JDK 17** *(importante: Gradle 7.4.2 no compila con Java 21)*
- **Node.js 22** (o compatible con `react-scripts`)
- **Opcional:** Google Cloud Firestore (para persistencia entre reinicios; si no se definen variables de entorno, el backend funciona en memoria).

---

## 1. Backend (`backend/`)

```bash
cd backend

# Ejecutar las 34 pruebas JUnit y generar el JAR ejecutable
JAVA_HOME=/ruta/a/jdk-17 ./gradlew test jar

# Artefacto generado:
# backend/build/libs/secret-hitler-online.jar
```

Ejecución local:

```bash
java -jar build/libs/secret-hitler-online.jar
```

Por defecto escucha en el puerto `4040` (o en `PORT` si está definida la variable de entorno). Puedes comprobar salud en `GET /ping` → `OK`.

### Variables de entorno opcionales del backend

| Variable | Uso |
| :--- | :--- |
| `PORT` | Puerto HTTP/WebSocket (por defecto `4040`). |
| `FIRESTORE_PROJECT_ID` | ID del proyecto de GCP para persistencia de salas (15 min). |
| `FIRESTORE_DATABASE_ID` | Nombre de la base Firestore (si se usa una base nombrada). |

---

## 2. Frontend (`frontend/`)

```bash
cd frontend
npm install
npm run devLocal
```

Para compilar el bundle de producción apuntando a tu propio backend:

```bash
CI=false \
REACT_APP_SERVER_ADDRESS=tu-backend.ejemplo.com \
REACT_APP_SERVER_ADDRESS_HTTP=https://tu-backend.ejemplo.com \
REACT_APP_WEBSOCKET_HEADER=wss:// \
npm run build
```

La carpeta `frontend/build/` contiene la SPA lista para servirse con cualquier servidor estático con fallback a `index.html`.

---

## Despliegue en Cloud Run

Las salas activas viven en memoria del servidor, por lo que el backend debe desplegarse con **`--max-instances=1`**.
