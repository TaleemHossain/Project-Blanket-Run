# React + Vite

This template provides a minimal setup to get React working in Vite with HMR and some ESLint rules.

Currently, two official plugins are available:

- [@vitejs/plugin-react](https://github.com/vitejs/vite-plugin-react/blob/main/packages/plugin-react) uses [Oxc](https://oxc.rs)
- [@vitejs/plugin-react-swc](https://github.com/vitejs/vite-plugin-react/blob/main/packages/plugin-react-swc) uses [SWC](https://swc.rs/)

## React Compiler

The React Compiler is not enabled on this template because of its impact on dev & build performances. To add it, see [this documentation](https://react.dev/learn/react-compiler/installation).

## Expanding the ESLint configuration

If you are developing a production application, we recommend using TypeScript with type-aware lint rules enabled. Check out the [TS template](https://github.com/vitejs/vite/tree/main/packages/create-vite/template-react-ts) for information on how to integrate TypeScript and [`typescript-eslint`](https://typescript-eslint.io) in your project.

# Blanket Run frontend prototype

A React/Vite frontend prototype for the volunteer and organizer workflows. It uses local sample data and browser state so the team can review the experience before connecting the Spring Boot API.

## Add it to your Vite project

Copy `App.jsx` and `style.css` into your project's `src/` directory. The app imports `./style.css` from `App.jsx`.

In `src/main.jsx`, remove the starter stylesheet import (`import './index.css'`) if it is still there, so the starter styles do not override this design. Keep the React mount code as it is.

Run the Vite development server with `npm run dev`.

## Demo interactions

- Use the role menu in the top right or the profile drawer to switch between Volunteer and Organizer views.
- Volunteers can inspect requests, make partial offers, view delivery codes, and add or remove sample inventory.
- Organizers can post sample requests, see nearby inventory, and browse their request list.
- The profile, chat drawer, request detail, and create forms are interactive.

## Backend integration notes

All data currently lives in React state and resets when the page reloads. Before connecting the API, agree with the backend team on request, inventory, offer/delivery, user, and chat data shapes. The delivery confirmation and 24-hour expiry rules must be enforced by the backend; this UI only demonstrates the flow. Map pins are illustrative and do not use real geocoding or location data. Photo selection, authentication, and actual messaging need to be connected to the backend and chosen AWS services.
