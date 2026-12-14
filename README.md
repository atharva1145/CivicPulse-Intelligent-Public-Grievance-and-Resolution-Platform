# CivicPulse — Intelligent Public Grievance & Resolution Platform

A full-stack civic grievance intake, deduplication, automated routing, SLA escalation, field-resolution, and municipal analytics platform built with **Spring Boot 4**, **React + TypeScript + Tailwind CSS**, **OpenStreetMap (Leaflet + Nominatim)**, and **Open311 GeoReport v2** API compatibility.

## Implemented Modules

- **Citizen Registration & Identity Verification** (`/api/auth/*`): Citizen sign-up with Aadhaar/National ID format validation, masked ID storage, simulated 6-digit OTP verification, and stateless HMAC-SHA256 JWT authentication across `CITIZEN`, `FIELD_WORKER`, `OFFICER`, and `ADMIN` roles.
- **Complaint Submission with Photo, GPS & OSM Geocoding** (`/api/complaints`, `/api/geocoding/*`): Click-to-pin OpenStreetMap location picker, browser GPS support, OSM Nominatim search & reverse geocoding (with resilient local ward fallback), and multipart photo evidence upload.
- **Geographic & Semantic Duplicate Detection** (`/api/complaints/check-duplicates`): Haversine spatial proximity check within 150m combined with normalized token Jaccard + character-trigram cosine similarity. Citizens can co-sign/link to an active master grievance instead of spawning duplicate department dispatches.
- **Automatic Department & Officer Assignment** (`AssignmentService`): Category-to-department mapping combined with ward matching and least-loaded balancing across duty officers and field workers.
- **SLA Engine & Multi-Tier Escalation** (`/api/sla/*`): Category + severity SLA policies, background scheduled monitor (`@Scheduled`), `ON_TRACK -> AT_RISK (75%) -> BREACHED (100%)` tracking, and automated L1 -> L2 -> L3 escalation alerts.
- **Field-Worker Task & Resolution Evidence** (`/api/complaints/{id}/start`, `/resolve`): SLA-sorted task queue, on-site GPS check-in, completion photo evidence upload, and citizen 1–5 star rating with reopen capability.
- **Notification & Message Queue Stream** (`/api/notifications`): Asynchronous event bus recording assignment, field dispatch, SLA warning, escalation, and resolution notifications (`civicpulse.complaints.*`, `civicpulse.sla.*`, `civicpulse.field.*`).
- **Analytics Dashboard & Open311 v2 API** (`/api/analytics/summary`, `/api/open311/v2/*`): Department Performance Leaderboard (weighted score of SLA compliance, resolution rate, and citizen ratings) plus Open311 `services.json` and `requests.json` endpoints.

## Running Locally (Zero-Dependency Dev Profile)

### 1. Start the Spring Boot Backend (`http://localhost:8085`)
```powershell
cd backend
.\mvnw.cmd spring-boot:run
```
*(Uses embedded H2 in PostgreSQL compatibility mode, in-memory cache, and async event bus with pre-seeded demo wards, users, and complaints.)*

### 2. Start the React Frontend (`http://localhost:5173`)
```powershell
cd frontend
npm.cmd run dev
```

### Demo Accounts (Password: `Civic@123`)
- **Citizen (Verified):** `ananya.sharma@citizen.in`
- **Field Worker (PWD):** `vikram.field@civicpulse.gov`
- **Department Officer (PWD):** `officer.pwd@civicpulse.gov`
- **Municipal Commissioner (Admin):** `commissioner@civicpulse.gov`

## Running Production Stack with PostgreSQL, Redis & RabbitMQ
```powershell
docker compose up --build
```
