# GDGC website: landing page + dashboard

Spring Boot 4 + PostgreSQL (Neon) + Cloudinary. The two pages are served by Spring itself from `src/main/resources/static`.

| Page | URL | Who |
|---|---|---|
| Landing page | `/` (index.html) | Everyone, no login. Loads `GET /public/site` |
| Dashboard | `/dashboard.html` | Admin, department heads, members (login) |

## Database (PostgreSQL on Neon)

The app talks to PostgreSQL through Spring Data JPA. You only give it three things:

| Setting | What it is |
|---|---|
| `DB_URL` | The connection string from the Neon dashboard (**Connect**). Paste it as it is: `postgresql://user:pass@ep-xxxx-pooler.region.aws.neon.tech/neondb?sslmode=require`. `jdbc:postgresql://...` also works. |
| `DB_USERNAME` | Optional if the user is already inside `DB_URL`. When set, it wins. |
| `DB_PASSWORD` | Optional if the password is already inside `DB_URL`. When set, it wins. |

Set them as environment variables (Render, Railway, Fly, Docker...) or copy `.env.example` to `.env` next to where you start the app.
**Never commit `.env`** (it is in `.gitignore`).

The tables are created automatically on every start from `src/main/resources/db/schema.sql` (it only creates what is missing, so
it is safe to run repeatedly). You can also run it yourself: `psql "$DB_URL" -f src/main/resources/db/schema.sql`.
Set `DB_DDL_AUTO=validate` once to make Hibernate double-check that the entities match the tables.

Neon notes: the first request after the database was idle can take a few seconds (Neon wakes the compute); the pool waits up to 30 s.
Both the normal and the `-pooler` host work.

## Run it

1. Set `DB_URL` (and `DB_USERNAME`, `DB_PASSWORD` if they are not inside the URL), plus the Cloudinary keys (see `.env.example`).
2. Start the app: `mvn spring-boot:run`. If the database has no admin, one is created (username `admin`).
   Set `APP_ADMIN_PASSWORD`, or read the random password printed once in the console.
3. Open `http://localhost:8080/dashboard.html`, sign in, create departments, add members.
4. Check every endpoint against your Neon database: `python3 scripts/smoke_test.py --admin admin --password '...' --db-url "$DB_URL"`
   (see the top of `scripts/smoke_test.py` for `--uploads` and `--email-settings`).

## What changed from MongoDB

- Entities are JPA entities, repositories are `JpaRepository`. Ids are UUID strings (the dashboard and website already treat ids as strings).
- Lists and maps that sat inside one Mongo document have their own tables: `user_roles`, `user_social_links`, `meeting_departments`,
  `email_log_errors`, `site_link_items`.
- Real foreign keys: deleting a department removes its tasks and posts and un-assigns its members; deleting a member removes their
  roles, links and tasks; deleting a task removes its proof files rows. Duplicate usernames, department names (any case) and
  registrations (same event + email / roll number) are also blocked by the database itself.
- `ImgMetaData` is now a normal class (JPA needs that) with the same accessor names.
- Lists are sorted oldest-first on purpose (PostgreSQL has no "natural order" like MongoDB).

## What each role can do

- **Admin**: everything. Add members (photo, tag, social links), create departments, assign heads, add members to departments, assign tasks, see all progress, upload event images.
- **Department head** (set by an admin under Departments): sees only their own department: members, tasks, progress. Can assign and delete tasks for their members only.
- **Member**: sees and updates only their own tasks and profile.

These rules are enforced on the server (`AccessService`, `TaskService`, `Security`), not just hidden in the UI.

## Image upload flow (Cloudinary + PostgreSQL)

`file -> Cloudinary -> secure_url + public_id -> saved in PostgreSQL`
- Member photo: stored on the `users` row (`profileImage`, `profileImagePublicId`) and in `image_metadata`.
- Event/banner images: stored in `image_metadata` (`stored_name` = URL, `publicId`).
- Replacing or deleting removes the old file from Cloudinary too. If the database fails after an upload, the Cloudinary file is removed.

## Main endpoints

Public: `GET /public/site`, `/public/departments`, `/public/team`, `/public/events`, `GET /images/{id}`

Any logged-in user: `GET/PUT /user/me`, `POST/PUT/DELETE /user/profile-image`, `GET /api/overview`, `GET /api/departments`, `GET/POST /api/tasks`, `PUT /api/tasks/{id}/progress`

Head or admin: `GET /api/departments/{id}/members`, `PUT/DELETE /api/tasks/{id}`

Admin: `/admin/members` (multipart `data` + `file`), `/admin/departments`, `PUT /admin/departments/{id}/head`, `POST /images/upload`, `GET /images`, `DELETE /images/{id}`

## Website on another host

The landing page is served by this same server, so no extra setup is needed (CORS is only needed if you host the page elsewhere).

## Before going live

- Use HTTPS. The dashboard sends the password with HTTP Basic on every request.
- Change the admin password.
- This code was written without a compiler available. Run `mvn clean compile` first and fix anything it reports.

## Positions and email (added)

**Positions:** Admin, Head, Co-Head, Lead, Member. Admin sets the role when adding/editing a person
(Head is set from the department). Head, Co-Head and Lead each work in the department they belong to:
see its members, see all its tasks and progress, add members to it and create department posts.
Head and Co-Head can also assign tasks and send email to the department. A **Lead cannot assign or change tasks and cannot send email**
(view only). Ordinary members only see their own work.

**Email:** run once as admin, open Dashboard > Email > "Email account", enter the official GDGC Gmail,
a Google *App Password* (2-Step Verification must be on) and your website address. They are saved in PostgreSQL
(table `email_settings`); the password is encrypted with `app.mail.secret` - set the environment variable `APP_MAIL_SECRET`
(a long random string) before first use. Sent mail is logged in `email_log`.
Templates are plain HTML files in `src/main/resources/email-templates/` (header comment lists the editable fields);
add a file there to add a template. Gmail allows about 500 emails per day.

**Email templates (10):** Welcome, Welcome (classic blue), Verify email (OTP), Reset password, Event invitation, Newsletter,
What's New newsletter, Events newsletter, Member offer, Your own message. Banner images must be public https links.

## Landing page and website links

- `/` serves the public landing page (`static/index.html`). **Core member login** there takes a username and password, checks them against the server and opens `/dashboard.html`.
- The Instagram, LinkedIn, GitHub, WhatsApp, YouTube, X and contact-email links, plus the "Join" and "Register" form links, are stored in PostgreSQL (tables `site_links` / `site_link_items`).
  - `GET /public/links` is public (the landing page reads it). Empty links are hidden.
  - `PUT /admin/links` is admin only. In the dashboard: **Settings -> Website links**.

## Opening the pages (important)

Best: run the app and open **http://localhost:8080/** (landing) and **http://localhost:8080/dashboard.html**. Everything is then same-origin.

If you open the HTML from IntelliJ's preview (port 63342), Live Server (5500) or a file instead, the landing page now looks for the server by itself
(saved address, this address, then `http://localhost:8080`). To force an address, add `?api=http://localhost:8080` once to the landing page URL; it is remembered.
That origin must be listed in `app.cors.allowed-origins`.

The landing page reads `GET /public/site` (public). It no longer calls `GET /images`, which is admin only. `/public/events` returns only `event` and `gallery` records.
Login on the landing page calls `GET /user/me` with HTTP Basic; a 200 with a username means the password is correct and the dashboard opens already signed in.

## Event details and registration (new)

- **Details** on an event card opens a window with the poster, headline, slogan and the full description.
- **Register for this event** in the "Next up" box opens a form: name, email, roll number, branch, year, phone and section (the last two optional).
  Registration closes automatically after the event's last date. One email and one roll number can register once per event.
- Registrations are saved in PostgreSQL (`event_registrations`) and appear in the dashboard under **Registrations** for Admin, Head, Co-Head and Lead.
  They can be searched, filtered by event and exported as CSV. Only the Admin can delete one.
- API: `POST /public/events/{id}/register` (public), `GET /api/registrations`, `GET /api/registrations/export`, `DELETE /api/registrations/{id}` (Admin).

## Team registration (PostgreSQL)

Events can be `individual` or `team` (`image_metadata.registration_type`, `max_team_size`).
Team sign-ups are one row in `event_registrations` (leader details + `team_name`, unique per event)
and one row per member in `event_registration_members`.
`db/schema.sql` creates these tables and upgrades an older database automatically on every start.
