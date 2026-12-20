# Full-Stack Library Application

[![Spring Boot](https://img.shields.io/badge/Spring--Boot-3.x-green.svg)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-18.x-blue.svg)](https://reactjs.org/)
[![TypeScript](https://img.shields.io/badge/TypeScript-5.x-blue.svg)](https://www.typescriptlang.org/)
[![Docker](https://img.shields.io/badge/Docker-Enabled-blue.svg)](https://www.docker.com/)

A full-stack library management application built with React and Spring Boot, focusing on clean architecture, maintainability, and production-oriented practices.

## Table of Contents

- [Overview](#overview)
- [Tech Stack](#tech-stack)
- [App Structure](#app-structure)
- [Features](#features)
- [Getting Started](#getting-started)
- [Environment Configuration](#environment-configuration)
- [Video Walkthroughs](#video-walkthroughs)
- [Future Improvements](#future-improvements--features)

## Overview

This full-stack library management platform where readers can browse and borrow books, preview digital content, manage their personal shelves, and interact via reviews and messaging. Administrators manage the catalog and track activity on a live dashboard.

The system is built on a layered backend and a modular frontend, featuring secure authentication (JWT, OAuth 2.0) and reliable integrations with Stripe and Cloudinary.

### Tech Stack

- **Frontend**: React, TypeScript, Vite, TanStack Query & Table, Zustand, Tailwind CSS + shadcn/ui, Recharts, react-pdf.
- **Backend**:
  \
  Spring Boot 3, Spring Security (JWT), Spring Data JPA, MapStruct, Liquibase, Resilience4j (Retry/Circuit Breaker), springdoc-openapi.
- **Integrations**: Google Identity (OAuth), Stripe, Cloudinary.
- **Infrastructure**: Docker & Docker Compose, MySQL, Nginx.

## App Structure

Technical guides are provided for both frontend and backend to explain architecture and data flow:

- [**Frontend Technical Guide**](./docs/frontend.md): Detailed look at React patterns, state management, routing, and the normalized error-handling system.

- [**Backend Technical Guide**](./docs/backend.md): Overview of the Spring Boot architecture, security model, resilience patterns, real-time events , and API contracts.

## Features:

#### Core Features

- Browse books with pagination, filtering, and search (title, author, category)
- View detailed book information, ratings, and reviews
- Role-based access control

#### User Functionalities

- **Authentication:** Email/password or Google sign-in with silent background session renewal.
- **Borrowing:** Check out, renew, and return physical copies (7-day loans, max 5 books; overdue items block renewals and new checkouts).
- **Late fees:** $1 per overdue day, paid securely via **Stripe**.
- **Shelf:** Active loans with due-date status, plus full checkout history.
- **Digital reading:** Preview opening pages, or read full books via an external link or the built-in **PDF reader** (with saved reading progress).
- **Reviews:** Star ratings with optional written feedback.
- **Support:** Message administrators and view replies directly in the app.

#### Admin Functionalities

- **Live dashboard:**
  - Key metrics (including active users).
  - Physical vs. digital activity chart, category trends, and top books.
  - Inventory health alerts.
  - Real-time activity feed over **Server-Sent Events**.
- **Books:** sortable and filterable data table to create, edit, and delete books, with stock management, cover image upload, and PDF upload.
- **Categories:** create, edit, and delete categories, with usage summaries.
- **Support queue:** view open tickets and reply.

#### System Capabilities

- Role-based access control (`USER` / `ADMIN`) on both client and server.
- Short-lived JWT access tokens plus rotating HttpOnly refresh-token cookies, with reuse detection and CSRF protection.
- Fault tolerance with **Resilience4j** (retry and circuit breaker) around Stripe and Cloudinary.
- Idempotent payments, so a retry never charges twice.
- Consistent error format across the API, shown clearly in the UI.
- Versioned database schema with **Liquibase**.
- **Demo data seeding** on first startup.
- Interactive API docs with **Swagger / OpenAPI**.

## Getting Started

### Prerequisites

- [Docker Desktop](https://www.docker.com/products/docker-desktop/) installed and running.
- Read the Environment Configuration section to Support System's secrets.

### Quick Start with Docker

The easiest way to run the entire stack (Database, Backend, and Frontend) is via Docker Compose:

1.  **Clone the repository**:

    ```bash
    git clone https://github.com/AYA-NASH/Library-Application.git

    cd Library-Application
    ```

2.  **Launch the stack**:
    ```bash
    docker compose up -d
    ```
3.  **Access the Application**:

- **Frontend**: [http://localhost:3000](http://localhost:3000)
  - **Backend API**: [http://localhost:8080/api](http://localhost:8080/api)
  - **API Documentation (Swagger)**: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)

## Environment Configuration

The application supports external integrations (Google Auth, Stripe, Cloudinary) which require API keys.

### Frontend

Copy the example file and provide your keys:
`cp frontend/.env.example frontend/.env.production`

- `VITE_API_BASE_URL`: URL of the backend (default: http://localhost:8080/api).
- `VITE_GOOGLE_CLIENT_ID`: Your Google OAuth Client ID.
- `VITE_STRIPE_PUBLISHABLE_KEY`: Your Stripe test public key.

> [!IMPORTANT]
> These values are **baked into the bundle when the image is built**. After changing them, rebuild with `docker compose build --no-cache frontend`.

### Backend

Sensitive backend variables also are managed via `.env` file in the root.\
Copy the example file and provide your keys: `cp spring-boot-library/.env.example spring-boot-library/.env`

- `APP_ALLOWED_ORIGINS`: allowed CORS origins (e.g. `http://localhost:3000`)
- `APP_JWT_SECRET`: Base64 string used to sign JWTs.
- `REFRESH_COOKIE_SECURE` / `REFRESH_COOKIE_SAME_SITE` : Refresh-cookie flags
- `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET`: Backend Google OAuth credentials.
- `CLOUDINARY_CLOUD_NAME` / `CLOUDINARY_API_KEY`/ `CLOUDINARY_API_SECRET`: Backend Cloudinary Secrets.
- `STRIPE_KEY_SECRET`: Your Stripe secret key.

> [!IMPORTANT]
> These are loaded when the container starts. After changing them, restart with `docker compose up -d --force-recreate backend`.

### Demo Accounts

The database is seeded automatically on first startup:
| Role | Email | Password | Starting state |
|----------------|---------------------|----------------|--------------------------------------|
| Admin | `admin@example.com` | `admin123` | Full dashboard access |
| Overdue reader | `sarah@demo.com` | `Password123!` | 1 overdue loan, \$12.00 late fee |

## Video Walkthroughs

Short walkthroughs showing user and admin flows in action.

### 1. Guest Experience

Shows how the new users can browse the catalog, view details and reviews, but can't perform any action until they have their accounts, and how they can signup/signin with validated form, or Google Signup/Signin.

https://github.com/user-attachments/assets/44cd4ce2-3334-478c-821e-d7a55a65e64c


### 2. Reader Experience

It walks through the reader's journey from signing in and filtering the catalog to interacting with a specific book—paying overdue fees to restore borrowing privileges, leaving ratings and reviews, and reading digital PDFs via an external link or the built-in reader (with saved progress). Readers can also manage loans and checkout history from the Shelf page, and message admins directly through support.

https://github.com/user-attachments/assets/9494e457-17c8-4f41-accc-0d9e11dd2383


### 3. Admin Dashboard: running the library

It walks through the admin panel, highlighting the **real-time activity feed (SSE)**, **borrowing and genre analytics**, and **inventory alerts**. Admins can also manage **books** (stock, cover images, PDFs) and **categories** with full CRUD operations, and respond to users from the **support queue**.



https://github.com/user-attachments/assets/3af064fe-ccb1-42e9-b5c6-8bd9ccd2428a


## Future Improvements & Features:

- **Enhanced user profiles** – favorites, reading lists, bookmarks, and reading progress tracking.
- **Notifications** – reminders for Admin responses, due dates, overdue books, and new arrivals (email or in-app).
- **Subscription tiers & digital access control** – Role- or tier-based plans controlling access to digital content (e.g., full PDF reading vs. previews, borrowing limits, and premium features).
- **Stricter checkout & physical copy rules** – Verification and eligibility restrictions for borrowing hard copies (e.g., deposit or account verification, location limits, or waitlists/hold queues).
- **Cloud deployment** – Host the app on a cloud server for live deployment.
