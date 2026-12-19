 
<div align="center">

# 🧣 Blanket Run

### Warmth is better shared.

**A community-driven platform that connects volunteers, local organizers, and people in need.**

Making it easier to request essentials, offer support, and coordinate help — all in one place.

<img src="images/volunteer-hub-dark.webp" alt="Blanket Run Volunteer Hub" width="95%">

<br/>

![React](https://img.shields.io/badge/Frontend-React-61DAFB?style=for-the-badge&logo=react&logoColor=black)
![Vite](https://img.shields.io/badge/Build-Vite-646CFF?style=for-the-badge&logo=vite&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Backend-Spring_Boot-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![DynamoDB](https://img.shields.io/badge/Database-Amazon_DynamoDB-4053D6?style=for-the-badge&logo=amazondynamodb&logoColor=white)
![Cognito](https://img.shields.io/badge/Auth-Amazon_Cognito-DD344C?style=for-the-badge&logo=amazonaws&logoColor=white)
![Amplify](https://img.shields.io/badge/Hosting-AWS_Amplify-FF9900?style=for-the-badge&logo=awsamplify&logoColor=white)

<br/>

[About](#-about-the-project) •
[Features](#-key-features) •
[Screenshots](#-screenshots) •
[Tech Stack](#-technology-stack) •
[Architecture](#-system-architecture) •
[Setup](#-getting-started)

</div>

---

## 🌱 About the Project

**Blanket Run** is a community support and resource coordination platform designed to bring people who can help closer to people and organizations that need help.

Local organizers can publish requests for essential resources such as blankets, winter jackets, footwear, and other necessities. Volunteers can discover nearby requests, offer available items, manage their inventory, and communicate with organizers.

The platform provides a location-based community experience with dedicated workflows for two types of users:

- **Volunteers:** Discover requests, contribute resources, and support people in need.
- **Organizers:** Publish resource requirements, coordinate volunteers, and manage community needs.

> One community. Small acts. A big difference.

## ✨ Key Features

### 🗺️ Location-Based Community Map

- Explore community activity through an interactive map.
- View volunteer and organizer locations using distinct map markers.
- Discover nearby requests and available community support.
- Navigate the community through a map-first interface.

### 🤝 Volunteer Hub

- Browse resource requests published by organizers.
- Check requested quantities and remaining requirements.
- Offer help and track contributions.
- Manage personal inventory and submitted offers.

### 📦 Organizer Desk

- Create requests for essential items and resources.
- Specify item names, quantities, and additional details.
- Monitor submitted requests and outstanding requirements.
- Browse nearby inventory to identify available support.

### 💬 Community Messaging

- Communicate with other community members.
- Coordinate resource availability and delivery details.
- Keep request-related conversations organized.

### 🔐 Authentication & Role Management

- User registration and sign-in.
- Separate Volunteer and Organizer experiences.
- Amazon Cognito integration for authentication and identity management.

### 🌓 User Experience

- Responsive, map-focused interface.
- Dark and light themes.
- Dedicated dashboards for different user roles.
- Simple and accessible community interactions.

---

## 🖼️ Screenshots

Explore the main Blanket Run workflows.

### 1. Account Creation

<img src="images/signup-screen.webp" alt="Blanket Run account creation screen" width="90%">

### 2. Volunteer Hub — Discover Community Requests

<img src="images/volunteer-hub-dark.webp" alt="Volunteer hub in dark mode showing nearby community requests" width="90%">

### 3. Organizer Desk — Manage Community Needs

<img src="images/organizer-dashboard.webp" alt="Organizer dashboard showing community requests and map" width="90%">

### 4. Post a Resource Request

<img src="images/organizer-create-request.webp" alt="Organizer interface for posting a resource request" width="90%">

### 5. Community Messaging

<img src="images/community-messaging.webp" alt="Blanket Run community messaging interface" width="90%">

### 6. Volunteer Hub — Light Mode

<img src="images/volunteer-hub-light.webp" alt="Volunteer hub in light mode" width="90%">

---

## 🧰 Technology Stack

| Layer | Technology | Purpose |
|---|---|---|
| Frontend | React, Vite, JavaScript, CSS | User interface and interactions |
| Backend | Java, Spring Boot | REST APIs and business logic |
| Authentication | Amazon Cognito | User authentication and identity management |
| Database | Amazon DynamoDB | NoSQL data storage |
| Cloud Hosting | AWS Amplify | Frontend hosting and deployment |
| Map | MapLibre, Map Tiles | Interactive map and location visualization |
| Version Control | Git, GitHub | Source code management and collaboration |

## 🏗️ System Architecture

Blanket Run follows a frontend-backend architecture with AWS-managed authentication, database, and hosting services.

```mermaid
flowchart TB
    U["👥 Users<br/>Volunteers & Organizers"]

    subgraph AWS["AWS Cloud"]
        AMP["AWS Amplify<br/>Frontend Hosting"]
        AUTH["Amazon Cognito<br/>Authentication"]
        DB[("Amazon DynamoDB<br/>Database")]
    end

    FE["React + Vite<br/>Frontend Application"]
    API["Spring Boot<br/>REST API & Business Logic"]
    MAP["MapLibre<br/>Interactive Community Map"]

    U --> FE
    AMP --> FE
    FE --> AUTH
    FE --> API
    FE --> MAP
    API --> DB

    style U fill:#315b50,color:#fff
    style FE fill:#263b3a,color:#fff
    style API fill:#315b50,color:#fff
    style DB fill:#263b3a,color:#fff
    style AUTH fill:#263b3a,color:#fff
    style AMP fill:#315b50,color:#fff
    style MAP fill:#263b3a,color:#fff
```

### Architecture Overview

- **React + Vite:** Provides the frontend interface and user interactions.
- **Spring Boot:** Handles REST API endpoints, backend operations, and application business logic.
- **Amazon Cognito:** Manages user authentication and identity.
- **Amazon DynamoDB:** Stores application data using a managed NoSQL database.
- **AWS Amplify:** Provides frontend hosting and deployment capabilities.
- **MapLibre:** Powers the interactive community map.

## 📁 Project Structure

```text
Project-Blanket-Run/
│
├── backend/                  # Spring Boot backend
│   └── ...
│
├── frontend/                 # React + Vite application
│   └── ...
│
├── images/                   # README screenshots
│   ├── signup-screen.webp
│   ├── volunteer-hub-dark.webp
│   ├── organizer-dashboard.webp
│   ├── organizer-create-request.webp
│   ├── community-messaging.webp
│   └── volunteer-hub-light.webp
│
├── dist/                     # Build output (if generated)
├── README.md
├── API_DOCUMENTATION.md
├── docker-compose.yml
├── package-lock.json
└── .gitignore
```

## 🚀 Getting Started

Follow these steps to run the project locally.

### Prerequisites

Make sure you have installed:

- [Node.js](https://nodejs.org/)
- [Java JDK](https://www.oracle.com/java/technologies/downloads/)
- [Git](https://git-scm.com/)
- Maven or Gradle, depending on your backend configuration.
- An AWS account with the required services configured.

### 1. Clone the Repository

```bash
git clone <YOUR_REPOSITORY_URL>
cd Project-Blanket-Run
```

### 2. Run the Frontend

Navigate to the frontend directory:

```bash
cd frontend
npm install
npm run dev
```

Open the local URL provided by Vite, usually:

```text
http://localhost:5173
```

### 3. Run the Spring Boot Backend

Open another terminal from the project root:

```bash
cd backend
```

For a Maven project using the Maven Wrapper:

**Windows:**

```powershell
.\mvnw.cmd spring-boot:run
```

**Linux / macOS:**

```bash
./mvnw spring-boot:run
```

If the project does not contain a Maven Wrapper, use:

```bash
mvn spring-boot:run
```

For a Gradle project, use:

```bash
./gradlew bootRun
```

### 4. Configure AWS Services

Configure the following AWS resources before running the complete application:

**Amazon Cognito**
- Configure a Cognito User Pool.
- Set up the required application client.
- Configure authentication settings and application integration.

**Amazon DynamoDB**
- Create the required database tables.
- Configure the AWS region.
- Provide the backend with appropriate IAM permissions.

**AWS Amplify**
- Connect your GitHub repository.
- Configure the frontend build settings.
- Set the necessary environment variables.
- Deploy the frontend application.

> Keep AWS credentials, passwords, and sensitive configuration in environment variables or secure AWS configuration. Never commit private credentials to GitHub.

## 🔒 Security Considerations

- Use Amazon Cognito for secure user authentication.
- Apply least-privilege IAM permissions.
- Validate incoming requests on the Spring Boot backend.
- Enforce authorization for sensitive operations.
- Keep AWS credentials and secrets out of source control.
- Enforce delivery confirmation and expiry rules on the backend.

## 🛣️ Future Improvements

- Real-time location and community activity updates.
- Enhanced request tracking and delivery verification.
- Improved inventory and resource matching.
- Notifications for new requests and offers.
- Expanded community analytics and reporting.
- Improved location-based discovery.

## 🤝 Contributing

Contributions and suggestions are welcome!

1. Fork the repository.
2. Create a feature branch:

   ```bash
   git checkout -b feature/your-feature
   ```

3. Commit your changes:

   ```bash
   git commit -m "Add your feature"
   ```

4. Push your branch:

   ```bash
   git push origin feature/your-feature
   ```

5. Open a Pull Request.

## ❤️ The Purpose

Blanket Run is built around a simple belief:

**Help should be easier to find, easier to offer, and easier to coordinate.**

Every resource shared, every request fulfilled, and every small contribution can make a meaningful difference in someone's community.

<div align="center">

### Made for neighbors, by neighbors. ♡

**Blanket Run — Together, we make communities warmer.**

</div>
