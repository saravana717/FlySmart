# FlySmart — Airline Reservation System

**FlySmart** is a full-stack airline reservation platform built with **Java 21**, **Spring Boot 3**, **Spring Security + JWT**, **Spring Data JPA / Hibernate**, **MySQL**, and **React + Vite**.

It demonstrates clean layered architecture, stateless JWT authentication with role-based access control (`USER` and `ADMIN`), concurrent-safe ticket reservations using JPA optimistic locking, immutable fare snapshots (`pricePerSeat`), unique PNR generation, and a responsive modern booking UI.

---

## Architecture Overview

```text
React + Vite SPA (http://localhost:5173)
   │  Axios + JWT Bearer Interceptor (/api/v1/*)
   ▼
Spring Security 6 Filter Chain (Stateless)
   │  JwtAuthenticationFilter -> UserDetailsServiceImpl -> Role Guards
   ▼
REST Controllers (@RestController + @Valid + @RestControllerAdvice)
   │  AuthController · FlightController · BookingController · AdminFlightController
   ▼
Service Layer (Constructor Injection + @Transactional + Optimistic Lock Retry)
   │  AuthServiceImpl · FlightServiceImpl · BookingServiceImpl · BookingTransactionalService
   ▼
Spring Data JPA Repositories
   │  UserRepository · FlightRepository · BookingRepository
   ▼
MySQL 8 Database (users, flights, bookings, passengers)
```

### Key Architectural Highlights
- **Constructor Injection Everywhere**: All Spring components declare `private final` dependencies injected via constructors—zero `@Autowired` field injection.
- **Stateless JWT Security & Secret Hygiene**: Passwords are hashed with BCrypt; JWT secrets and database credentials are loaded exclusively from environment variables or a gitignored `.env` file (`spring.config.import: optional:file:.env[.properties],optional:file:../.env[.properties]`).
- **Role Safety**: Public registration (`POST /api/v1/auth/register`) always assigns `Role.USER` regardless of client payload. Administrative flight endpoints (`/api/v1/admin/**`) require `Role.ADMIN`.
- **Concurrency & Seat Integrity**: `Flight` uses `@Version` optimistic locking. `BookingServiceImpl` retries transient `ObjectOptimisticLockingFailureException` conflicts across fresh transactions (`BookingTransactionalService`) and rejects overselling with `409 Conflict`.
- **Fare Snapshot & Safe Deletion**: `Booking.pricePerSeat` preserves the ticket price at booking time even if flight fares change later. Duplicate cancellations are blocked (`409 Conflict`) to prevent double seat restoration, and flights referenced by active or historical bookings cannot be hard-deleted.

---

## Core Features

### Traveler Features
- User registration and sign-in with client & server validation
- Search scheduled flights by origin, destination, departure date, and passenger count with pagination and sorting (`departureTime`, `price`, `availableSeats`)
- **Interactive Cabin Seat Map**: Pick specific cabin seats (`1A`–`F`) on a visual aircraft grid with real-time occupied seat indicators, or auto-assign seats
- Multi-passenger booking (`1–9` travelers per booking) with live fare summary and instant unique 8-character PNR generation (`FS` + 6 characters, e.g. `FS8K4M2P`)
- **Downloadable PDF Boarding Pass**: Generate and download a formatted FlySmart e-ticket PDF (`OpenPDF`) for confirmed bookings
- Booking history with status filters (`ALL`, `CONFIRMED`, `CANCELLED`), PNR lookup, and self-service cancellation with atomic seat & seat-map restoration

### Admin Features
- Protected `/admin` dashboard restricted to `ADMIN` accounts
- **Revenue & Occupancy Analytics**: Live KPIs for confirmed revenue, booking counts, seat occupancy %, and top-performing routes
- View all flights (including `SCHEDULED`, `CANCELLED`, and `COMPLETED`) with pagination
- Create new flights, update schedules/fares/seat capacity (recalculating `availableSeats` safely without dropping below booked seats), and cancel flights
- Safe flight deletion preventing removal when confirmed or historical bookings exist

---

## Technology Stack

| Layer | Technologies |
| :--- | :--- |
| **Backend** | Java 21, Spring Boot 3.4.1, Spring Web, Spring Security 6, Spring Data JPA, Hibernate 6, Bean Validation, `jjwt` 0.12.6, OpenPDF 2.0.3, Maven |
| **Database** | MySQL 8 (Runtime), H2 `MODE=MySQL` (Automated Tests) |
| **Frontend** | React 18, Vite 6, React Router 6, Axios, Lucide Icons, Custom CSS Design System |
| **Testing** | JUnit 5, Spring Boot Test, MockMvc, Mockito, Vitest, React Testing Library |

---

## Project Structure

```text
flightBook/
├── .env.example
├── .gitignore
├── README.md
├── backend/
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/flysmart/
│       │   ├── controller/     # AuthController, FlightController, BookingController, AdminFlightController
│       │   ├── dto/            # Java record DTOs (auth, flight, booking, common)
│       │   ├── entity/         # User, Flight, Booking, Passenger & status enums
│       │   ├── exception/      # GlobalExceptionHandler (@RestControllerAdvice) & domain exceptions
│       │   ├── repository/     # JPA repositories with pagination & EntityGraphs
│       │   ├── security/       # SecurityConfig, JwtService, JwtAuthenticationFilter, UserDetailsServiceImpl
│       │   ├── service/        # Service interfaces & implementations
│       │   └── util/           # PnrGenerator
│       ├── main/resources/application.yml
│       └── test/               # Unit & MockMvc integration tests
└── frontend/
    ├── package.json
    ├── vite.config.js
    └── src/
        ├── api/                # axiosInstance + authApi, flightApi, bookingApi, adminFlightApi
        ├── components/         # Navbar, Footer, FlightSearchForm, FlightCard, PnrTicketCard
        ├── context/            # AuthContext (JWT session hydration & auth actions)
        ├── pages/              # HomePage, SearchFlightsPage, BookFlightPage, MyBookingsPage, BookingDetailPage, LoginPage, RegisterPage, AccountPage, AdminDashboardPage
        ├── routes/             # ProtectedRoute, AdminRoute, GuestOnlyRoute
        ├── styles/             # theme.css & index.css
        ├── test/               # Vitest + React Testing Library flow tests
        └── utils/              # errorUtils, formatters, tokenStorage
```

---

## Database Setup (MySQL)

1. Ensure MySQL 8 is running locally on port `3306`.
2. Copy `.env.example` to `.env` in the repository root and configure your own values (never commit `.env`):

```env
DB_URL=jdbc:mysql://localhost:3306/flysmart_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
DB_USERNAME=<your_mysql_username>
DB_PASSWORD=<your_mysql_password>
JWT_SECRET=<base64_encoded_256_bit_secret>
JWT_EXPIRATION_MS=86400000
CORS_ALLOWED_ORIGINS=http://localhost:5173,http://localhost:4173
```

Generate a strong Base64 256-bit+ `JWT_SECRET` using PowerShell or OpenSSL:

```powershell
# PowerShell
[Convert]::ToBase64String((1..32 | ForEach-Object { Get-Random -Maximum 256 }))
```

```bash
# OpenSSL
openssl rand -base64 32
```

Hibernate automatically creates/updates the `users`, `flights`, `bookings`, and `passengers` tables on backend startup (`spring.jpa.hibernate.ddl-auto=update`).

### Promoting an Admin Account
Public registration always assigns `USER`. To grant `ADMIN` privileges to a registered account for accessing `/admin`:

```sql
USE flysmart_db;
UPDATE users SET role = 'ADMIN' WHERE email = 'admin-user@example.com';
```

---

## Running Locally

### 1. Start the Backend (Spring Boot)

```bash
cd backend
mvn spring-boot:run
```

The API starts at `http://localhost:8080`.

### 2. Start the Frontend (React + Vite)

```bash
cd frontend
npm install
npm run dev
```

The UI starts at `http://localhost:5173` and proxies `/api` requests to `http://localhost:8080`.

### 3. Production Build (Frontend)

```bash
cd frontend
npm run build
```

---

## REST API Endpoints (`/api/v1`)

| Module | Method & Path | Access | Description |
| :--- | :--- | :--- | :--- |
| **Auth** | `POST /api/v1/auth/register` | Public | Register a new `USER` account and return JWT |
| **Auth** | `POST /api/v1/auth/login` | Public | Authenticate credentials and return JWT |
| **Auth** | `GET /api/v1/auth/me` | Authenticated | Fetch authenticated user's profile |
| **Flights** | `GET /api/v1/flights` | Public | Browse upcoming scheduled flights (optional `source`, `destination`, `maxPrice`, pagination & sorting) |
| **Flights** | `GET /api/v1/flights/summary` | Public | Get total scheduled flights, route count, seats, and min/max/avg fare rates |
| **Flights** | `GET /api/v1/flights/search` | Public | Paginated & sorted search (`source`, `destination`, `date`, `passengers`, `page`, `size`, `sortBy`, `sortDir`) |
| **Flights** | `GET /api/v1/flights/{id}` | Public | Get flight details by ID |
| **Flights** | `GET /api/v1/flights/{id}/seats` | Public | Get cabin seat map & occupied seats for a flight |
| **Bookings** | `POST /api/v1/bookings` | Authenticated | Reserve seats (manual or auto-assigned), preserve `pricePerSeat`, generate PNR |
| **Bookings** | `GET /api/v1/bookings/my` | Authenticated | List current user's bookings (`bookedAt DESC`) |
| **Bookings** | `GET /api/v1/bookings/{pnr}` | Owner / `ADMIN` | Get ticket details by PNR |
| **Bookings** | `GET /api/v1/bookings/{pnr}/notifications` | Owner / `ADMIN` | Fetch Email & WhatsApp notification receipts & previews |
| **Bookings** | `POST /api/v1/bookings/{pnr}/notifications/resend` | Owner / `ADMIN` | Re-dispatch Email & WhatsApp ticket notifications |
| **Bookings** | `GET /api/v1/bookings/{pnr}/ticket.pdf` | Owner / `ADMIN` | Download PDF boarding pass for confirmed bookings |
| **Bookings** | `PATCH /api/v1/bookings/{pnr}/cancel` | Owner / `ADMIN` | Cancel booking and restore seats (idempotency-protected) |
| **Alerts** | `POST /api/v1/watches` | Authenticated | Subscribe to a fare-drop alert or sold-out flight waitlist |
| **Alerts** | `GET /api/v1/watches/my` | Authenticated | View active and triggered fare-drop / waitlist alerts |
| **Alerts** | `DELETE /api/v1/watches/{id}` | Owner / `ADMIN` | Remove a fare-drop or waitlist subscription |
| **Admin** | `GET /api/v1/admin/analytics` | `ADMIN` | Get revenue, booking, occupancy %, and top routes metrics |
| **Admin** | `GET /api/v1/admin/flights` | `ADMIN` | List all flights with pagination & sorting |
| **Admin** | `POST /api/v1/admin/flights` | `ADMIN` | Create a new scheduled flight |
| **Admin** | `PUT /api/v1/admin/flights/{id}` | `ADMIN` | Update flight schedule, fare, seats, or status |
| **Admin** | `DELETE /api/v1/admin/flights/{id}` | `ADMIN` | Delete flight (blocked with `409 Conflict` if bookings exist) |

---

## Running Tests

### Backend (`JUnit 5 + MockMvc + H2`)

```bash
cd backend
mvn clean test
```

### Frontend (`Vitest + React Testing Library`)

```bash
cd frontend
npm test
```

---

## Screenshots

> Add your local captures under `docs/screenshots/` after starting the MySQL-backed app (`npm run dev` + `mvn spring-boot:run`):
> - `docs/screenshots/home-search.png` — FlySmart Home & Flight Search Hero
> - `docs/screenshots/search-results.png` — Paginated & Sortable Flight Results
> - `docs/screenshots/pnr-ticket.png` — Confirmed PNR Boarding Pass & Passenger Seats
> - `docs/screenshots/my-bookings.png` — Booking History & Self-Service Cancellation
> - `docs/screenshots/admin-dashboard.png` — Admin Flight Inventory Dashboard
