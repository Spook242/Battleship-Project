# Copilot Instructions for Battleship API

## Project overview

- This is a Spring Boot 3 REST and WebSocket application for a player-versus-CPU Battleship game.
- The backend uses Java 21 and Maven. The frontend is in `src/main/resources/static/` and uses ES6 modules, HTML5, CSS, and the Fetch API; it is not a Node.js application.
- The repository includes Docker Compose support for the application, PostgreSQL/MySQL configuration, and MongoDB.
- Game state is stored in MongoDB through Spring Data MongoDB. Player and authentication data is stored in the JPA database through Spring Data JPA.
- The root entry point is `src/main/java/cat/itacademy/battleship_api/BattleshipApiApplication.java`.

## Architecture and boundaries

- Keep package and responsibility boundaries clear:
  - `controller/`: HTTP endpoints, request/response shape, validation annotations, and OpenAPI metadata.
  - `dto/`: API request and response models.
  - `service/`: game rules, turn logic, winner calculation, ranking, AI behavior, and board operations.
  - `model/`: domain entities and MongoDB/JPA documents.
  - `repository/`: Spring Data repository interfaces only.
  - `exception/`: domain exceptions and global HTTP error handling.
  - `security/`: JWT and Spring Security configuration.
  - `config/`: application-level HTTP, WebSocket, and OpenAPI configuration.
- Put game-state mutations in `GameService` or an existing domain service, not in controllers or repositories.
- Keep MongoDB-specific game persistence separate from JPA player persistence.
- Preserve the public API routes and JSON field names unless the task explicitly requests a breaking API change.
- Update Swagger/OpenAPI annotations and frontend API calls together when endpoints change.
- Keep WebSocket behavior aligned with `config/WebSocketConfig.java` and `controller/WebSocketController.java`.

## Build and run

- Use Java 21 and the Maven wrapper:
  - Run tests: `./mvnw test` on Unix-like shells or `mvnw.cmd test` on Windows.
  - Build: `./mvnw package` or `mvnw.cmd package`.
  - Run locally: `./mvnw spring-boot:run` or `mvnw.cmd spring-boot:run`.
- The default application port is `8080`.
- Required environment variables are documented in `.env.example`. Do not commit real secrets or put credentials directly in source files.
- Use Spring profiles intentionally:
  - `dev` enables SQL logging and DDL update behavior.
  - `prod` disables SQL logging, uses `validate`, disables open-in-view, and hides error details.
- When changing persistence or configuration, verify both `application.properties`, `application-dev.properties`, and `application-prod.properties`.
- Docker Compose requires the environment variables declared in `compose.yaml`; do not invent or hard-code service URLs or credentials.

## Backend conventions

- Follow the existing package naming: `cat.itacademy.battleship_api`.
- Prefer constructor injection with Lombok `@RequiredArgsConstructor`, as used by controllers and services.
- Use Lombok builders and existing model annotations when they match the surrounding code.
- Use Jakarta Validation on DTO fields and `@Valid` on controller request bodies.
- Use domain exceptions for expected game/action failures and extend centralized handling in `GlobalExceptionHandler` rather than inventing ad hoc response bodies.
- Keep controller methods small and return `ResponseEntity` consistently.
- Preserve game-state enums and status transitions:
  - `SETUP` -> `PLAYING` -> `FINISHED`
  - Player and CPU turns use `PlayerTurn`.
- Validate:
  - Exactly five valid player ships for battle setup.
  - The game is in the correct status and turn before moves.
  - Coordinates and ship data before they reach board mutation logic.
- Keep winner and ranking logic in services; do not duplicate it in controllers or frontend code.
- When modifying JWT or security behavior, update `SecurityConfig`, `JwtAuthenticationFilter`, `JwtService`, and tests together.
- Public endpoints are `/game/new`, `/game/ranking`, `/api/auth/**`, static assets, Swagger, and related permitted resources. Protected `/game/**` endpoints require JWT authentication.

## Frontend conventions

- Treat `src/main/resources/static/js/` as the frontend module boundary:
  - `api.js`: backend HTTP calls.
  - `state.js`: local/session state.
  - `ui.js`: DOM rendering.
  - `audio.js`: sounds and music.
  - `setUp.js`: ship placement interactions.
  - `main.js`: orchestration and event flow.
- Keep modules focused and use ES6 imports/exports.
- Keep API base URLs and Fetch request shape consistent with `api.js`.
- Include JWT Bearer headers for protected game operations.
- Preserve existing DOM IDs and CSS module structure unless a task explicitly changes the UI contract.
- Avoid introducing a frontend framework or package manager; this project serves vanilla modules directly from Spring.
- Update the matching CSS module in `src/main/resources/static/css/` instead of placing broad inline styles.

## Testing conventions

- Place backend tests under `src/test/java/cat/itacademy/battleship_api/` and mirror the main package.
- Use JUnit 5 and Mockito for unit tests.
- Use `@ExtendWith(MockitoExtension.class)` plus `@Mock`/`@InjectMocks` for service unit tests.
- Use `@WebMvcTest` and `MockMvc` for controller HTTP contract tests; disable security filters only when the test is not testing security.
- Integration tests may use H2; test configuration is in `src/test/resources/application.properties`.
- Add focused tests for changed game rules, turn transitions, validation, endpoint contracts, and exception behavior.
- After backend changes, run the smallest relevant test class first, then the full Maven test suite when practical.
- Do not weaken existing assertions or replace integration coverage with mocks unless the test is intentionally unit-level.

## Change workflow

- Inspect neighboring code and existing tests before implementing a change.
- Make surgical changes; preserve behavior outside the request.
- Keep the API, service, model, frontend, and tests synchronized for cross-layer features.
- Update directly relevant README or Swagger documentation when setup, endpoints, configuration, or behavior changes.
- Do not add dependencies or plugins unless they are necessary and justified.
- Do not edit generated or build output under `target/`.
- Preserve unrelated working-tree changes; the repository can contain in-progress configuration changes.
- Never commit `.env`, credentials, database dumps, or real JWT secrets.
