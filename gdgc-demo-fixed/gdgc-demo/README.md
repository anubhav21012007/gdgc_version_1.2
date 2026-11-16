# GDGC website: landing page + dashboard

Spring Boot 4 + MongoDB + Cloudinary. The two pages are served by Spring itself from `src/main/resources/static`.

| Page | URL | Who |
|---|---|---|
| Landing page | `/` (index.html) | Everyone, no login. Loads `GET /public/site` |
| Dashboard | `/dashboard.html` | Admin, department heads, members (login) |

## Run it

1. Copy the new lines from `src/main/resources/application.properties.example` into your `application.properties`.
2. Start the app. If the database has no admin, one is created (username `admin`).
   Set `GDGC_ADMIN_PASSWORD`, or read the random password printed once in the console.
3. Open `http://localhost:8080/dashboard.html`, sign in, create departments, add members.

## What each role can do

- **Admin**: everything. Add members (photo, tag, social links), create departments, assign heads, add members to departments, assign tasks, see all progress, upload event images.
- **Department head** (set by an admin under Departments): sees only their own department: members, tasks, progress. Can assign and delete tasks for their members only.
- **Member**: sees and updates only their own tasks and profile.

These rules are enforced on the server (`AccessService`, `TaskService`, `Security`), not just hidden in the UI.

## Image upload flow (Cloudinary + MongoDB)

`file -> Cloudinary -> secure_url + public_id -> saved in MongoDB`
- Member photo: stored on the `users` document (`profileImage`, `profileImagePublicId`) and in `image_metadata`.
- Event/banner images: stored in `image_metadata` (`storedName` = URL, `publicId`).
- Replacing or deleting removes the old file from Cloudinary too. If MongoDB fails after an upload, the Cloudinary file is removed.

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
a Google *App Password* (2-Step Verification must be on) and your website address. They are saved in MongoDB
(collection `email_settings`); the password is encrypted with `GDGC_MAIL_SECRET` - set that environment
variable to a long random string before first use. Sent mail is logged in `email_log`.
Templates are plain HTML files in `src/main/resources/email-templates/` (header comment lists the editable fields);
add a file there to add a template. Gmail allows about 500 emails per day.

**Email templates (10):** Welcome, Welcome (classic blue), Verify email (OTP), Reset password, Event invitation, Newsletter,
What's New newsletter, Events newsletter, Member offer, Your own message. Banner images must be public https links.

## Landing page and website links

- `/` serves the public landing page (`static/index.html`). **Core member login** there takes a username and password, checks them against the server and opens `/dashboard.html`.
- The Instagram, LinkedIn, GitHub, WhatsApp, YouTube, X and contact-email links, plus the "Join" and "Register" form links, are stored in MongoDB (collection `site_links`).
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
- Registrations are saved in MongoDB (`event_registrations`) and appear in the dashboard under **Registrations** for Admin, Head, Co-Head and Lead.
  They can be searched, filtered by event and exported as CSV. Only the Admin can delete one.
- API: `POST /public/events/{id}/register` (public), `GET /api/registrations`, `GET /api/registrations/export`, `DELETE /api/registrations/{id}` (Admin).
