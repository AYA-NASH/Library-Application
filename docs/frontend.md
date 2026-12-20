# Frontend Guide

The frontend is built with React and follows a modular structure. Data fetching and caching are handled via React Query, and forms are managed using react-hook-form.

**Contents:** [Project Structure](#project-structure) · [Data Flow](#data-flow) · [State Management](#state-management) · [Routing & Access](#routing--access) · [Key UI Features](#key-ui-features) · [Core Architecture & Patterns](#core-architecture--patterns) . [Configuration](#configuration)

## Project Structure

```
src/
├── api/
│   ├── client.ts          # Axios instance: auth header, 401 → refresh → retry
│   ├── queryClient.ts     # React Query defaults (retry policy)
│   ├── services/          # Raw HTTP calls per domain (books, loans, payment, reader, ...)
│   └── hooks/             # React Query hooks wrapping the services
├── Auth/                  # Route guards: RequireAuth (optional role), GuestOnly
├── Layouts/               # Pages: Home, Search, BookCheckout, Shelf, Payment, Messages,
│                          #        PDFReader, Auth, AdminDashboard (+ Utils)
├── components/
│   ├── ui/                # shadcn/ui primitives
│   ├── dashboard-components/  # Admin charts, data tables, forms, modals
│   └── ThemeToggle.tsx    # Light/dark mode (saved in localStorage)
├── constants/             # Table columns, form schemas, dashboard configs
├── hooks/                 # useDebounce, useInfiniteScroll, useDashboardTable, ...
├── errors/                # ApiError + parseApiError
├── models/                # TypeScript contracts matching backend DTOs
├── store/useAuthStore.ts  # Zustand auth store
└── Routes.tsx             # Router config
```

## Data Flow

The application follows a strict data flow pattern:\
`Component` -> `Custom Hook (React Query)` -> `API Client (Axios)` -> `Backend API`

- All API communication is handled inside `/hooks` to keep components clean.
- Hooks handle caching, loading and error states, and cache invalidation after changes.

## State Management

Used a **hybrid state management strategy**:

1.  **Server State (React Query)**: Used for all data fetching, caching, and synchronization with the backend. It handles loading states, retries, and data staleness.
2.  **Global UI State (Zustand)**: Used for Authentication ( Access token, decoded user and role ) as a Global State.
3.  **Local UI state**: React `useState` hooks for UI-only concerns (modals, inputs).

This ensures that components don't contain data-fetching logic, making them cleanes, easier to test, and maintain.

## Routing & Access

### Strategy

All routes are defined in one place, [`Routes.tsx`](../frontend/src/Routes.tsx), using React Router's `createBrowserRouter`:

- **Two layout trees:**
  - `AppLayout` (navbar and footer) wraps the public and reader pages.
  - `DashboardLayout` (sidebar) wraps the admin area.
- **Guards as layout routes:** `RequireAuth` and `GuestOnly` are pathless parent routes that render an `<Outlet />`. Pages placed under them are protected automatically, so no page needs its own auth check.
  - `RequireAuth role="ADMIN"` also checks the role and sends non-admins to `/`.
  - `GuestOnly` sends signed-in users away from `/login` and `/signup`.
- **No early redirects on reload:** guards show a spinner while the silent refresh is running (`isCheckingAuth`), so a page reload doesn't kick a logged-in user to `/login`.
- **Return after login:** the original page is kept, either in router `state.from` (from guards) or `?redirect=` (when a session expires). The user goes back there after logging in.
- **Errors and 404:** an `ErrorBoundary` at the root shows `GlobalErrorFallback` if rendering fails, and a catch-all `*` route shows `NotFoundPage`.

### Route Map

| Access     | Routes                                                                                               |
| ---------- | ---------------------------------------------------------------------------------------------------- |
| Public     | `/`, `/search`, `/checkout/:bookId`                                                                  |
| Guest only | `/login`, `/signup`                                                                                  |
| Signed in  | `/shelf`, `/fees`, `/messages`, `/reader/:bookId`, `/reader/:bookId/preview`, `/reader/:bookId/read` |
| Admin only | `/admin-dashboard` (main, `books`, `categories`, `messages`)                                         |

## Key UI Features

### Catalog & Book Page

- Search by title, filter by category, paginated results.
- The book page combines physical checkout, digital access (preview or full read), and the review area.
- Reviews load with infinite scroll.

### Shelf & Payments

- Current loans show due-date status and renew/return actions. History is on a separate tab.
- `/fees` uses **Stripe Elements** to pay outstanding late fees.
- A fallback screen appears if Stripe isn't configured.

### PDF Reader (`react-pdf` / `pdfjs-dist`)

- **Preview mode:** limited to the first 5 pages (`PREVIEW_MAX_PAGES`).
- **Full mode:** keyboard navigation and a toolbar. The current page is saved to the backend so the next session resumes there.
- Books from external sources open through their external link instead.

### Admin Dashboard

- **Charts (Recharts):** summary cards, activity area chart, category trends, top books, and inventory health.
- **Live activity feed:** streamed over **SSE** using `@microsoft/fetch-event-source`, which allows sending the JWT header.
- **Data tables (TanStack Table):** shared through `useDashboardTable`, with sorting, filtering, column toggles, bulk actions, and pagination.
- **Books:**
  - Create, edit, and delete books, with a details view.
  - Stock is adjusted in a dedicated inventory dialog.
  - The form takes a cover image, a PDF, and a list of categories.
- **Categories:**
  - Summary cards and a searchable, sortable grid.
  - Create and edit in a modal. Deletion asks for confirmation first.
- **Support messages:**
  - Open tickets are listed in a paginated queue.
  - Admins reply on each ticket card. The user's messages page shows the answer, and the ticket is removed from the open queue.

## Core Architecture & Patterns

### Authentication Flow

- **Login:** email/password or Google (`@react-oauth/google`). The backend returns an access token and sets an HttpOnly refresh cookie.
- **Access token:** kept in memory (Zustand) and attached as `Authorization: Bearer ...`.
- **Silent refresh:**
  - The app refreshes the token proactively before it expires.
  - On a `401`, the Axios interceptor refreshes once and retries the request.
  - Parallel requests share one refresh call.
- **Session expired:** auth state and the query cache are cleared, a toast is shown, and the user is sent to login.

### Form Handling

Every form uses **react-hook-form + Zod** (`zodResolver`) with **shadcn/ui** inputs.

- **Schema-first:**
  - Each form defines a Zod schema whose TypeScript type is inferred via `z.infer`, keeping validation rules and types in sync.
  - Examples: signup validates matching password confirmation (`refine`), and the book schema validates image/PDF file types and sizes.
- **Shared field components** (`components/dashboard-components/form-fields/`):
  - Includes `FormInputField`, `FormTextareaField`, `FormStepperField`, `FormMultiSelectField`, `FormImageUploadField`, and `FormPdfUploadField`.
  - Each connects via `useFormContext` + `useController` and renders shadcn's `Field` / `FieldLabel` / `FieldError`, ensuring labels, required markers, `aria-invalid`, and error messages behave consistently everywhere.
- **Multi-section forms:** Large forms (such as the book form) wrap their sections in `FormProvider` to avoid prop-drilling `control`.
- **Smaller forms:** Login, signup, the category modal, and new support messages call `useForm` directly with `useController` / `Controller`.
- **File uploads:** `buildBookFormData` serializes form values into `multipart/form-data`, including removal flags for existing covers or PDFs when editing.
- **Server errors:** Normalized through `parseApiError` and shown as a toast or inline under the form.

### Error Handling

- **`parseApiError.ts`:** turns every Axios or server error into a single `ApiError` shape that the whole app uses.
- **Toasts:** `sonner` shows success and failure feedback for actions.
- **Inline errors:** `QueryErrorAlert` / `ApiErrorDisplay` show failed queries inside the page.
- **Crash protection:** an `ErrorBoundary` wraps the app and shows `GlobalErrorFallback` if rendering fails.
- **Retries:** React Query retries only on **5xx or network** errors, never on 4xx.

### Styling

- **Tailwind CSS v4** utility classes, with design tokens (CSS variables) in `index.css`.
- **shadcn/ui** components (built on Base UI) in `components/ui/`, styled with `class-variance-authority`, `tailwind-merge`, and `clsx`.
- **Icons:** `lucide-react`.
- **Light and dark themes:** `ThemeToggle` switches the `dark` class on the root element and saves the choice in `localStorage`.

## Configuration

The Required secrets, and variables are defined into `.env` file,  
See `.env.example` for required keys (API URL, Stripe, Google Auth).

\- **Local dev:** `npm run dev` reads `.env`.

\- **Docker:** values are read from `.env.production` **when the image is built** (Vite inlines them), so rebuild the image after changing them.

\- **Nginx:** serves the built app and proxies `/api` to the backend container.
