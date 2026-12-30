# Route LMS frontend

Angular site for the Route LMS backend.

## Run

1. In the parent folder, start the backend with `docker compose up -d --build gateway-service`. It listens on `http://localhost:8080`.
2. In this folder, run `npm install` once, then `npm start`, and open `http://localhost:4200`.

`proxy.conf.json` sends `/api` to the backend, so the browser talks to one address.

## Accounts in the `dev` profile

| Role | Email |
|---|---|
| Administrator | `admin@route.test` |
| Instructors | `mona@route.test`, `karim@route.test` |
| Students | `student1@route.test` to `student5@route.test` |

The password is the value of `LMS_SEED_PASSWORD` in the backend `.env`.

## Other commands

- `npm test` runs the unit tests.
- `npm run build` writes the production site to `dist`. Serve it with a web server that sends `/api` to the backend and every unknown path to `index.html`.

## Folders

- `src/app/core`: requests, session, theme, forms and the models generated from the backend DTOs.
- `src/app/shared`: the building blocks every page uses.
- `src/app/pages`: one file for each area of the site.

To run the whole project with Docker, see the main `README.md`. Every request the website sends is described in `docs/FRONTEND_API_CONTRACT.md`.
