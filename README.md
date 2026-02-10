# DocNest

**DocNest** is a full-stack native Android document management, PDF annotation, and cloud file-processing platform built with **Kotlin**, **XML layouts**, **ViewBinding**, **MVVM**, **Retrofit**, **WorkManager**, and **Material Design 3**, backed by a **Node.js / Express** API server.

## Core Features

- **Authentication & Security**:
  - Email/Password login and registration with OTP email verification.
  - Native Google Sign-In via Android Credential Manager (`POST /api/v1/users/google-mobile`).
  - JWT access & refresh token rotation with encrypted local token storage (`EncryptedSharedPreferences`).
- **Dashboard & Analytics**:
  - Storage usage progress bar, quota tracking, and file category breakdown (`PDF`, `IMAGE`, `DOCUMENT`, `MEDIA`, `OTHER`).
  - Recent files and upload/processing activity history.
- **File & Folder Management**:
  - Android Storage Access Framework (SAF) file picker and document saver.
  - Hierarchical folders, category filters, real-time search, starring, renaming, and deletion.
- **Background Transfers & Job Tracking**:
  - `WorkManager` workers (`FileUploadWorker`, `FileDownloadWorker`, `PdfJobPollWorker`) with foreground notifications and live progress bars.
  - Supports AWS S3 presigned URLs (with automatic local storage fallback) and Cloudinary media uploads.
- **Native PDF Viewer & Annotations**:
  - Built on Android `PdfRenderer` with zoom/pan and page navigation.
  - Freehand ink pen, highlight strokes, text note annotations, undo, and flattened PDF export via `PdfDocument`.
- **Image & Media Processing**:
  - On-device rotation, grayscale filtering, resizing, and JPEG export.
  - Cloud image transformations powered by Cloudinary (`/api/v1/media/upload`, `/api/v1/media/transform`).
- **Cloud PDF Tools**:
  - Merge, Compress, Split, Text Watermark, Rotate, Protect, Unlock, and Images-to-PDF queued via BullMQ & Redis.
- **Sharing & Organization RBAC**:
  - Per-file sharing (`VIEW`, `EDIT`, `ADMIN`) and toggleable public links.
  - Team organizations with role-based access control (`OWNER`, `ADMIN`, `EDITOR`, `VIEWER`).

## Tech Stack

### Android (`app/`)
- **Language & UI**: Kotlin, XML Layouts, ViewBinding, Material Components 3, Navigation Component
- **Architecture**: MVVM (`ViewModel`, `LiveData`, `Repository`)
- **Networking**: Retrofit 2, OkHttp 4, Gson
- **Background Work**: WorkManager (`CoroutineWorker`)
- **Auth & Security**: Android Credential Manager, Google ID Token, `EncryptedSharedPreferences`
- **Media & PDF**: `PdfRenderer`, `PdfDocument`, `Bitmap` / `ColorMatrix`, Coil

### Backend (`backend/`)
- **Runtime**: Node.js & Express 5
- **Database & Queue**: MongoDB (Mongoose), Redis & BullMQ
- **Storage**: AWS S3 (`@aws-sdk/client-s3`), Cloudinary, local fallback storage
- **Auth**: JWT (`jsonwebtoken`), `bcrypt`, `google-auth-library`, Passport.js

## Project Structure

```text
DocNest/
├── app/                  # Native Android application (Kotlin + XML)
├── backend/              # Node.js / Express REST API & BullMQ worker
├── gradle/               # Gradle wrapper
├── build.gradle.kts      # Root Gradle configuration
└── settings.gradle.kts
```

## Getting Started

### 1. Backend Setup
```bash
cd backend
cp .env.example .env
# Configure MONGODB_URI, ACCESS_TOKEN_SECRET, REFRESH_TOKEN_SECRET,
# Redis settings, and optional AWS S3 / Cloudinary / Google OAuth keys.
npm install
npm run dev:server
```
To run background PDF processing jobs:
```bash
npm run dev:worker
```

### 2. Android App Setup
1. Open the `DocNest` root folder in **Android Studio** or build from CLI:
   ```bash
   ./gradlew assembleDebug
   ```
2. (Optional) Set `GOOGLE_WEB_CLIENT_ID` in `app/build.gradle.kts` to enable Google Sign-In.
3. On the Android Emulator, the app defaults to `http://10.0.2.2:8080/`. You can change this anytime using the **Server URL** button on the login or profile screen.
