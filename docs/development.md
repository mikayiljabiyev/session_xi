# Running Session XI

Use JDK 25, Maven 3.9 and Node 24.15 or later with npm. Start these commands from the repository root in separate terminals.

## Java API

```sh
cd backend
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java -Dexec.mainClass=WebServer
```

The default listener is `127.0.0.1:7070`. Set `XI_HOST` and `PORT` to override it. The health endpoint is `/api/health`.

SQLite creates `sessions.sqlite` in the API working directory. Use `XI_DB` to select a different file. Keep the database outside the web root. It holds coach accounts, seven-day logins and session documents. Run one API process per database. Back up the database before moving it.

## Vue app

```sh
cd frontend
npm ci
npm run dev
```

Open the local Vite URL. The dev server proxies `/api` to the Java server. The previous JSON file stays untouched. Importing creates a new private session with fresh drill IDs. Legacy files have no verified authorship.

## Verification

```sh
mvn -f backend/pom.xml verify
cd frontend
npm test
npx eslint .
npx oxlint .
npm run build
```

GitHub Actions runs these checks on pushes and pull requests. Frontend tests include Node tests and Vue component tests using a simulated browser and IndexedDB. The HTTP test binds an ephemeral loopback port. Tests use temporary databases.

## Offline testing

Use the production build for the service worker. Run `npm run build` and `npm run preview` in `frontend`. Open the displayed URL and keep using the same origin. Close older tabs after rebuilding so the updated worker can activate. The worker caches only the public app files and PDF resources. API responses bypass the cache.

Drafts use an account-specific key obtained after login. Offline packs use a separate local passphrase. Both use AES-GCM with a fresh IV for each write. Clearing browser storage removes device copies, including unsynced changes. Synced drafts can be recovered from the same API after login. The server holds the draft key and ciphertext. Protect database backups accordingly. Concurrent edits are checked by draft version and the device edit is preserved separately on conflict. Offline packs cannot receive remote revocations, and downloaded PDFs are unencrypted.

## Data and upgrades

Run `python3 backend/backup.py backend/sessions.sqlite /path/to/new-backup.sqlite` from the repository root. Use a private location outside the repository and a new filename each time. The script uses the SQLite backup API, strips login records and recovery codes from the snapshot and verifies database integrity. Protect the file as sensitive data. For restoration, stop the server and set `XI_DB` to a working copy of the backup. See the [hosting and recovery guide](release.md) for scheduled snapshots, retention and the local HTTPS rehearsal.

Upgrading expires the old plaintext login records. Existing plans and accounts stay in place. New login tokens are stored as digests, expire after seven days and idle out after one day. Account throttling and audit events are process-local. Collect the API logs and enforce traffic limits at the proxy. Weekly Dependabot checks are configured for Maven and npm when the repository is hosted on GitHub with Dependabot enabled.

The API accepts requests up to 1,500,000 bytes and stored plans up to 900 KB. Each account can keep 500 active plans, 500 library drills, 40 synced drafts and 30 teams. Each team supports up to 150 players and 500 practices within an 800,000-character record. The API adds tables and the recycle bin flag on startup. History starts with the first change after upgrade and keeps 30 earlier documents per plan. Removed plans persist until purged. Purging a plan also deletes its history and leaves team attendance intact. Each plan supports 60 drills with 20 steps per diagram and 200 markers per step.

## Sharing beyond localhost

Serve the built frontend and proxy `/api` under one HTTPS origin. Set `XI_ORIGIN` to that exact origin, such as `https://training.example.org` without a trailing slash. This enables secure cookies, strict origin checks, HTTPS enforcement and HSTS on the API. Keep the backend on loopback or an isolated proxy network. Block direct access to the API port. Configure the TLS proxy to overwrite X-Forwarded-Proto, redirect HTTP, and set HSTS, frame protections and the content security policy from `frontend/vite.config.js` on static responses. Keep `sw.js` revalidatable.

Share links use the visitor's origin. A localhost link only works on that computer. The Vite preview server is for testing. Before opening registration to the public, review rate limits, disk usage, recovery procedures and abuse controls for your hosting environment.
