# Battleship (Hundir la Flota) — API & Web App

Implementación del clásico juego de mesa **Battleship (Hundir la Flota)** contra la CPU, construida con **Spring Boot 3**, **Java 21**, **PostgreSQL**, **MongoDB**, **JWT** y un frontend modular en **Vanilla JS (ES6 Modules)**.

---

## Características principales

- **Autenticación y seguridad**: registro e inicio de sesión con `BCrypt`, tokens **JWT** stateless, control de propiedad por partida (prevención de IDOR) y CORS centralizado.
- **Lógica de juego en servidor**: validación y normalización completa de la flota (`CARRIER(5)`, `BATTLESHIP(4)`, `CRUISER(3)`, `SUBMARINE(3)`, `DESTROYER(2)`), coordenadas tipadas (`Coordinate`) e IA con estrategia de búsqueda/caza y línea por barco.
- **Tablero enemigo protegido**: DTOs de respuesta (`record` de Java 21) que ocultan las celdas de barcos enemigos no hundidos hasta que se hunden o finaliza la partida.
- **Persistencia híbrida**:
  - **PostgreSQL** (`JPA`): jugadores, credenciales y estadísticas (`gamesPlayed`, `gamesWon`) para el ranking Top 10.
  - **MongoDB**: estado completo de las partidas (`Game`, `Board`, `Ship`).
- **Errores y documentación**: `GlobalExceptionHandler` con códigos HTTP reales (`400`, `401`, `403`, `404`, `409`, `500`), formato `ErrorResponse` y documentación interactiva **OpenAPI 3 / Swagger UI**.
- **Frontend modular**: HTML5, CSS3 modular (`base`, `layout`, `board`, `components`, `modals`) y módulos ES6 (`api.js`, `state.js`, `setup.js`, `ui.js`, `audio.js`, `main.js`).

---

## Requisitos

- **Java 21** (JDK)
- **Docker** y **Docker Compose** (recomendado para levantar PostgreSQL 16 + MongoDB 7)
- Alternativa sin Docker: instancias locales o en la nube de **PostgreSQL 16** y **MongoDB 7**
- Navegador moderno con soporte para ES6 Modules

---

## Configuración (variables de entorno)

El proyecto no incluye credenciales en el código. Copia `.env.example` a `.env` (ignorado por Git) y rellena tus valores:

| Variable | Descripción | Ejemplo |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | Perfil de Spring (`dev` o `prod`) | `dev` |
| `PORT` | Puerto HTTP del servidor | `8080` |
| `DB_URL` | URL JDBC de PostgreSQL | `jdbc:postgresql://localhost:5432/battleship_db` |
| `DB_USERNAME` | Usuario de PostgreSQL | `postgres` |
| `DB_PASSWORD` | Contraseña de PostgreSQL | `change_me_local_password` |
| `MONGODB_URI` | URI de conexión a MongoDB | `mongodb://localhost:27017/battleship_game` |
| `JWT_SECRET` | Clave secreta JWT en Base64 (mín. 256 bits) | `openssl rand -base64 32` |
| `JWT_EXPIRATION_MS` | Expiración del token en ms | `86400000` |
| `CORS_ALLOWED_ORIGINS` | Orígenes CORS permitidos (opcional, separados por coma) | `http://localhost:8080` |

> En producción (`SPRING_PROFILES_ACTIVE=prod`), `ddl-auto` se establece en `validate`, se desactiva `show-sql` y se ocultan stacktraces y mensajes internos en las respuestas de error.

---

## Ejecución local

### Opción A — Todo con Docker Compose (recomendado)

```powershell
Copy-Item .env.example .env
# Edita .env con tus valores y un JWT_SECRET generado
docker compose up -d --build
```

### Opción B — Solo bases de datos en Docker + app con Maven

```powershell
docker compose up -d battleship_postgres battleship_mongo

Get-Content .env | Where-Object { $_ -and $_ -notmatch '^\s*#' } | ForEach-Object {
    $k, $v = $_ -split '=', 2
    Set-Item -Path "Env:$k" -Value $v.Trim()
}

.\mvnw.cmd spring-boot:run
```

Una vez iniciado el servidor:
- **Juego**: http://localhost:8080
- **Swagger UI**: http://localhost:8080/swagger-ui/index.html

---

## Endpoints de la API (`/api/v1`)

| Método | Ruta | Autenticación | Descripción |
|---|---|---|---|
| `POST` | `/api/v1/auth/register` | Pública | Registra un jugador y devuelve JWT (`201 Created`) |
| `POST` | `/api/v1/auth/login` | Pública | Inicia sesión y devuelve JWT (`200 OK`) |
| `GET` | `/api/v1/games/ranking` | Pública | Ranking Top 10 de jugadores por victorias |
| `POST` | `/api/v1/games/new` | Bearer JWT | Crea una nueva partida en estado `SETUP` (`201 Created`) |
| `GET` | `/api/v1/games/{gameId}` | Bearer JWT | Obtiene el estado de una partida propia |
| `POST` | `/api/v1/games/{gameId}/start-battle` | Bearer JWT | Valida la flota (5 barcos) e inicia la batalla |
| `POST` | `/api/v1/games/{gameId}/fire` | Bearer JWT | Realiza un disparo en `{ "coordinate": "A1" }` |
| `POST` | `/api/v1/games/{gameId}/cpu-turn` | Bearer JWT | Ejecuta el turno de la CPU |

---

## Tests

Con MongoDB disponible en `localhost:27017` (por ejemplo `docker compose up -d battleship_mongo`):

```powershell
.\mvnw.cmd test
```

En GitHub Actions (`.github/workflows/ci.yml`), cada `push` y `pull_request` hacia `main` levanta un servicio `mongo:7` y ejecuta `./mvnw -B test` automáticamente.
