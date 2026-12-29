# Release checks and hosting

These files prepare a single Linux host with systemd, Java 25, Python 3 and Caddy 2. The local rehearsal runs on macOS or Linux without installing services, changing system trust or publishing a site.

## Reproduce the checks

From the repository root with Maven 3.9 and Node 24.15 or newer in the Node 24 series, run the following in a clean checkout.

```sh
mvn -B -ntp -f backend/pom.xml verify dependency:copy-dependencies -DincludeScope=runtime
python3 -m unittest discover -s backend -p test_backup.py
cd frontend
npm ci
npx --no-install oxlint .
npx --no-install eslint .
npm test
npm run build
npx --no-install playwright install chromium
npm run test:e2e
cd ..
python3 deploy/check_https.py
```

The browser suite uses the production bundle, a disposable database and loopback ports 4188 and 7088. Set XI_CHROME=chrome to use an installed Chrome in place of downloading Chromium. The two profiles cover 1366 × 860 desktop and 375 × 812 mobile touch emulation. They exercise registration, diagram placement and movement, undo, redo, fullscreen, draft sync, version restore, playback, timer, PDF generation, guest sharing and unpublishing, attendance, recycle bin recovery, offline reload, unlock and lock. Physical devices and Safari still need field testing.

The last command requires Caddy on PATH. It starts a temporary private certificate authority and listens on loopback ports 8443 and 7099. It checks the frontend, worker, proxy headers, cookie attributes, a live snapshot, restored team data, old login rejection and fresh sign-in. It removes the test folder on exit. Public DNS, certificate issuance and the systemd timer are outside this rehearsal.

## Hosting plan

Use a dedicated host. Keep the app, database and backups outside the public directory. Never publish a development database, test reports or certificate keys.

1. Build on the target platform. Install the built frontend/dist, backend/target/classes, backend/target/dependency and backend/backup.py under /opt/session-xi with those relative paths. Keep files read-only to service accounts. Create a system user called session-xi with no interactive login. Confirm /usr/bin/java runs Java 25.
2. Install the three session-xi unit files from deploy into /etc/systemd/system. The API uses /var/lib/session-xi/sessions.sqlite. Start with an empty database or a verified working copy as described below.
3. Set a single line such as `XI_ORIGIN=https://training.example.org` in /etc/session-xi.env using the actual public hostname and no trailing slash. Use the same environment file for both services. For a dedicated Caddy installation, place deploy/Caddyfile at /etc/caddy/Caddyfile and deploy/caddy.conf at /etc/systemd/system/caddy.service.d/session-xi.conf. Validate the Caddyfile with XI_ORIGIN set. Keep 7070 on loopback. Point DNS to the host and allow incoming HTTP and HTTPS for [Caddy automatic HTTPS](https://caddyserver.com/docs/automatic-https).
4. After provisioning, run `systemctl daemon-reload`, then `systemctl enable --now session-xi.service session-xi-backup.timer`. Restart Caddy to read its new environment. Check /api/health over HTTPS and verify HTTP redirects. Verify no other service exposes the database or API directly.
5. Run `systemctl start session-xi-backup.service` and check its journal and the destination directory. Verify the next run with `systemctl list-timers session-xi-backup.timer`. Monitor service failures, available space and snapshot age. The timer runs daily at 03:00 UTC, catches up after downtime and keeps the latest 14 successful scheduled snapshots. Manual snapshots with other names are left alone.

## Backup and recovery

The snapshot uses the [SQLite online backup API](https://www.sqlite.org/backup.html). It checks integrity and references before publishing a private file. Filesystem hard links are required within the destination directory. The backup service writes to /var/lib/session-xi-backups. Use encrypted storage and maintain an independently protected off-host copy. A second directory on the same disk cannot cover loss of the host.

For recovery, stop the API and timer. Preserve the current database and sidecars together. Copy the chosen snapshot to an empty working directory, set ownership to session-xi and file mode 0600, and start the API against the working copy. Avoid reusing old SQLite WAL or journal files. Check data and account access before switching traffic back. Re-enable the timer and take a fresh snapshot. Restored password hashes and sharing settings reflect the snapshot date. Review published links, password changes and deleted data before reopening. Old device sessions and recovery codes are removed from snapshots. Coaches must sign in and generate fresh recovery codes.

## Security and privacy review

- Login cookies identify the account. The browser sends the coach it last loaded so the API can reject stale requests after account changes in another tab. Permissions remain based on the authenticated account. The proxy test verifies Secure, HttpOnly and SameSite cookie attributes and no-store on API responses. See [OWASP session management guidance](https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html).
- Roster and attendance records stay separate from published plans. Names typed into public drill notes or diagrams remain visible. Copies, PDFs and offline packs already distributed cannot be recalled. Remove local packs on shared devices. PDFs are unencrypted.
- The server stores the account draft key. Database access can reveal private drafts, team details and session content. Limit access to the database, backups and logs. Audit logs contain coach usernames. Choose retention periods for logs and removed plans. Recycle bin items remain until purged.
- The backend uses a single SQLite store and in-process login throttling. A proxy can make many clients share one rate limit. Review registration policy, edge traffic controls and capacity before public use. No public deployment, external backup destination or monitoring service was enabled by the rehearsal.
- The review covered code, application tests, frontend production dependency advisories and local restore behavior. It is not an independent security certification. Recheck dependencies and test restoration regularly.
