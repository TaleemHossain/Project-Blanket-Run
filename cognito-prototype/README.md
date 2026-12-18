# Blanket Run landing and Cognito handoff prototype

This prototype is separate from the existing `App.jsx` and `style.css`. It adds a public landing page and a small preview of what happens when someone chooses sign in or registration. It does not collect credentials or implement authentication.

## Preview with Vite

Copy the `cognito-prototype` folder into the root of your React/Vite project. Start the dev server, then open:

`http://localhost:5173/cognito-prototype/prototype.html`

The existing app entry point and styles do not need to be changed.

## Connect the sign-in buttons later

Set this variable in your project’s `.env.local` after your backend team gives you the public Spring URL:

```env
VITE_AUTH_START_URL=https://your-backend.example.com/oauth2/authorization/cognito
```

Restart Vite after changing the environment file. Both buttons will then navigate to Spring, which starts the Cognito sign-in flow. In the current prototype, clicking a button opens an explanatory handoff preview instead.

The Spring backend must handle the Cognito callback and redirect the user back to the Amplify-hosted app. Keep Cognito client secrets in backend configuration, never in this React code. The app-specific Volunteer/Organizer role still needs to be saved and returned by the backend.
