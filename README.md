<div align="center">

# 🧣 Blanket Run

### Warmth is better shared.

A community-driven platform that connects volunteers, local organizers, and people in need — making it easier to request essentials, offer support, and coordinate help in one place.

<p>
  <img src="docs/images/volunteer-hub-dark.webp" alt="Blanket Run volunteer hub showing community requests on an interactive map" width="92%">
</p>

<p>
  <img alt="React" src="https://img.shields.io/badge/Frontend-React-61DAFB?style=for-the-badge&logo=react&logoColor=black">
  <img alt="Vite" src="https://img.shields.io/badge/Build-Vite-646CFF?style=for-the-badge&logo=vite&logoColor=white">
  <img alt="Spring Boot" src="https://img.shields.io/badge/Backend-Spring%20Boot-6DB33F?style=for-the-badge&logo=springboot&logoColor=white">
  <img alt="AWS DynamoDB" src="https://img.shields.io/badge/Database-Amazon%20DynamoDB-4053D6?style=for-the-badge&logo=amazondynamodb&logoColor=white">
  <img alt="Amazon Cognito" src="https://img.shields.io/badge/Auth-Amazon%20Cognito-DD344C?style=for-the-badge&logo=amazonaws&logoColor=white">
  <img alt="AWS Amplify" src="https://img.shields.io/badge/Deploy-AWS%20Amplify-FF9900?style=for-the-badge&logo=awsamplify&logoColor=white">
</p>

[Overview](#-about-the-project) · [Features](#-key-features) · [Screenshots](#-screenshots) · [Tech Stack](#-technology-stack) · [Architecture](#-system-architecture) · [Getting Started](#-getting-started)

</div>

---

## 🌱 About the Project

**Blanket Run** is a community support and resource coordination platform designed to bring people who can help closer to people and organizations that need help.

Local organizers can publish requests for essential resources such as blankets, winter jackets, and footwear. Volunteers can discover nearby requests, offer available items, manage their inventory, and communicate with organizers through the platform.

The experience is centered around a location-based community map, with separate workflows for **Volunteers** and **Organizers**.

> **Our idea:** One community. Small acts. A big difference.

## ✨ Key Features

### 🗺️ Location-based Community Map
- Explore community activity through an interactive map.
- View volunteer and organizer locations with distinct map markers.
- Find requests and available support around a selected community.

### 🤝 Volunteer Hub
- Browse resource requests posted by organizers.
- Check the requested quantity and remaining need.
- Offer help for a request and keep track of contributions.
- Manage personal inventory and offers.

### 📦 Organizer Desk
- Create requests for items and resources.
- Specify the item, quantity, and optional details.
- Review submitted requests and monitor outstanding needs.
- Browse nearby inventory to identify available support.

### 💬 Community Messaging
- Open conversations with other community members.
- Coordinate item availability and delivery details.
- Keep request-related communication in one place.

### 🔐 Account and Role Management
- Create an account and sign in.
- Choose a Volunteer or Organizer role.
- Use Amazon Cognito as the authentication service.

### 🌓 Interface
- Responsive, map-first interface.
- Dark and light appearance options.
- Dedicated dashboards for each user role.

## 🖼️ Screenshots

A look at the main Blanket Run workflows.

### 1. Create an account

<p align="center">
  <img src="docs/images/signup-screen.webp" alt="Blanket Run account creation screen" width="88%">
</p>

### 2. Volunteer hub — discover requests

<p align="center">
  <img src="docs/images/volunteer-hub-dark.webp" alt="Volunteer hub in dark mode with nearby community requests" width="88%">
</p>

### 3. Organizer desk — manage community needs

<p align="center">
  <img src="docs/images/organizer-dashboard.webp" alt="Organizer dashboard showing requests on the community map" width="88%">
</p>

### 4. Post a resource request

<p align="center">
  <img src="docs/images/organizer-create-request.webp" alt="Organizer form for posting a resource request" width="88%">
</p>

### 5. Community messaging

<p align="center">
  <img src="docs/images/community-messaging.webp" alt="Blanket Run community messaging panel" width="88%">
</p>

### 6. Volunteer hub — light mode

<p align="center">
  <img src="docs/images/volunteer-hub-light.webp" alt="Volunteer hub in light mode" width="88%">
</p>

## 🧰 Technology Stack

| Layer | Technology | Purpose |
|---|---|---|
| Frontend | React, Vite, JavaScript, CSS | User interface and client-side interactions |
| Backend | Java, Spring Boot | REST API and application business logic |
| Authentication | Amazon Cognito | User sign-up, sign-in, and identity management |
| Database | Amazon DynamoDB | Persistent application data |
| Frontend hosting / delivery | AWS Amplify | Frontend build and hosting workflow |
| Map | MapLibre with map tiles | Map display and location-based interface |
| Version control | Git and GitHub | Source code management and collaboration |

## 🏗️ System Architecture

```mermaid
flowchart LR
    U[Volunteer / Organizer] --> FE[React + Vite Frontend]
    FE --> AUTH[Amazon Cognito]
    FE --> API[Spring Boot REST API]
    API --> DB[(Amazon DynamoDB)]
    AMP[AWS Amplify Hosting] --> FE
```

- **React + Vite** provides the web interface.
- **Amazon Cognito** handles user authentication.
- **Spring Boot** contains backend APIs and application logic.
- **Amazon DynamoDB** stores application data.
- **AWS Amplify** supports the frontend hosting and deployment workflow.

## 🚀 Getting Started

### Prerequisites

Make sure you have the following installed:

- Node.js and npm
- Java Development Kit (JDK)
- Maven or Gradle, depending on the backend project
- Git
- An AWS account with the required Cognito and DynamoDB resources configured

### 1. Clone the repository

```bash
git clone <YOUR_REPOSITORY_URL>
cd <YOUR_PROJECT_DIRECTORY>
```

### 2. Run the frontend

Go to the directory containing the frontend `package.json`:

```bash
cd frontend
npm install
npm run dev
```

Open the local URL printed by Vite in your terminal (usually `http://localhost:5173`).

> If your frontend is in the repository root, run the commands there instead of `cd frontend`.

### 3. Run the Spring Boot backend

Open the backend directory and run the application using the build tool configured in that project.

For a Maven project:

```bash
cd backend
./mvnw spring-boot:run
```

On Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

For a Gradle project, use the Gradle wrapper:

```bash
./gradlew bootRun
```

Configure the backend's AWS region and DynamoDB access using environment variables or your application's external configuration. Do not commit AWS credentials, Cognito secrets, or other sensitive values to GitHub.

### 4. Configure AWS services

Before running the complete application, configure the relevant AWS resources:

- **Amazon Cognito:** User Pool, app client, and the authentication settings required by the frontend/backend.
- **Amazon DynamoDB:** Tables and access permissions required by the Spring Boot application.
- **AWS Amplify:** Connect the frontend repository and configure its build settings and environment variables.

Use your actual resource names, regions, and environment variable names in the project configuration. They are intentionally not hard-coded in this README.

## 🔒 Security Notes

- Never push AWS access keys, secret keys, passwords, or private environment files.
- Keep production configuration outside source control.
- Apply least-privilege IAM permissions to application resources.
- Validate and authorize sensitive operations in the backend, not only in the frontend.
- Enforce delivery confirmation and expiry rules on the server side.

## 🛣️ Project Notes

The earlier frontend prototype used local sample data and browser state to demonstrate the volunteer and organizer experience. If that prototype code is still present in the current branch, connect its request, inventory, offer/delivery, user, and chat flows to the Spring Boot APIs before treating the application as fully integrated.

The map markers shown in the prototype screenshots are illustrative. Real geocoding, location permissions, and production map data should be configured as part of the deployed application.

## 🤝 Contributing

Contributions and suggestions are welcome.

1. Fork the repository.
2. Create a feature branch: `git checkout -b feature/your-feature`.
3. Commit your changes: `git commit -m "Add your feature"`.
4. Push the branch: `git push origin feature/your-feature`.
5. Open a Pull Request.

## ❤️ The Purpose

Blanket Run is built around a simple belief: **help should be easier to find, easier to offer, and easier to coordinate.**

Every request fulfilled and every small contribution can make a meaningful difference in someone's community.

<div align="center">

### Made for neighbors, by neighbors. ♡

</div>
