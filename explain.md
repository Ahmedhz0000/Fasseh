# Project Explainer: How Everything Works (Non-Technical Guide)

Welcome to the **Real-Time Meeting Transcription & AI Summary Platform**! 

If you are new to programming or just want to understand the big picture of this project, you are in the right place. This document explains what every folder and file in this codebase does, using simple analogies instead of developer jargon.

---

## 🗺️ The Big Picture

This application is built like a **restaurant**:
1. **The Ears (Python Service):** Acts like a listener sitting next to you, writing down what you say into a microphone, and translating it from sound into words.
2. **The Waiter (The Backend):** Takes those words, saves them in the kitchen log, broadcasts them to everyone in the room, and asks the AI Chef to make a summary when the meeting ends.
3. **The Dining Table (The Frontend):** This is the beautiful visual screen you interact with. It receives the broadcasted words and updates the display in real-time so you see chat bubbles sliding up.

Here is the master folder structure:

```text
📂 Internship Project (Root)
 ├── 📂 backend           --> The "Brain" and "Warehouse" (manages database & rules)
 ├── 📂 frontend          --> The "Face" (the screen/website you see)
 └── 📂 python-service    --> The "Ears" (listens to mic & turns voice into text)
```

---

## 📂 Root Files (Project Settings)

These files configure the project as a whole:

* **[.env.example](file:///c:/Users/Lenovo/Desktop/Internship Project/.env.example):** A template list of settings variables (like database passwords and server URLs). It has empty values, showing you what settings you need to fill in.
* **[.gitignore](file:///c:/Users/Lenovo/Desktop/Internship Project/.gitignore):** A checklist of files that should be kept private on your computer and never uploaded to public servers (like database passwords or temporary cache files).
* **[docker-compose.yml](file:///c:/Users/Lenovo/Desktop/Internship Project/docker-compose.yml):** A **"one-click setup"** recipe file. It tells your computer how to download and launch the database, frontend, and backend all at the same time in the background.
* **[README.md](file:///c:/Users/Lenovo/Desktop/Internship Project/README.md):** The master user manual for developers. It has instructions on how to install, run, and test the entire project.

---

## 📂 1. Python Service (`/python-service`)
**What it does:** This folder is the **"Audio Listener"**. It records your microphone and converts the audio into text using an AI translator.

* **📂 \_\_pycache\_\_ / 📂 venv:** Temporary folders. `venv` is a self-contained "box" where Python libraries are downloaded so they don't mess up your computer's main settings.
* **[requirements.txt](file:///c:/Users/Lenovo/Desktop/Internship Project/python-service/requirements.txt):** The shopping list of Python libraries that the service needs to install (like the speech-recognition AI).
* **[README.md](file:///c:/Users/Lenovo/Desktop/Internship Project/python-service/README.md):** A manual specifically about how to configure your microphone and run the audio recorder.
* **[config.py](file:///c:/Users/Lenovo/Desktop/Internship Project/python-service/config.py):** The control panel. It holds settings like: *How long should each recording chunk be? (default is 3 seconds)* and *Where is the backend server?*.
* **[audio_capture.py](file:///c:/Users/Lenovo/Desktop/Internship Project/python-service/audio_capture.py):** The microphone recorder. It listens to the mic and cuts the audio into small 3-second packets.
* **[transcriber.py](file:///c:/Users/Lenovo/Desktop/Internship Project/python-service/transcriber.py):** The translator. It takes those 3-second audio packets and uses a local AI engine called `faster-whisper` to turn the sounds into written text.
* **[main.py](file:///c:/Users/Lenovo/Desktop/Internship Project/python-service/main.py):** The manager. It starts the recorder, hands the audio packets to the translator, and then immediately sends the resulting text to the backend.

---

## 📂 2. Backend Service (`/backend`)
**What it does:** The **"Brain" & "Warehouse"**. Written in Java using Spring Boot, it receives transcript text, saves it in a database, broadcasts it to the frontend, and generates meeting summaries.

* **[pom.xml](file:///c:/Users/Lenovo/Desktop/Internship%20Project/backend/pom.xml) / [mvnw.cmd](file:///c:/Users/Lenovo/Desktop/Internship%20Project/backend/mvnw.cmd):** Automation build files. They tell Java what software packages to install and how to build the project.
* **[Dockerfile](file:///c:/Users/Lenovo/Desktop/Internship%20Project/backend/Dockerfile):** Instructions for creating a lightweight, virtual container package for the backend.
* **📂 src/main/resources:**
  * **[application.yml](file:///c:/Users/Lenovo/Desktop/Internship%20Project/backend/src/main/resources/application.yml):** The settings file for the backend (defines database passwords, ports, and links to the AI model).
  * **📂 db/migration:** Contains SQL scripts (`V1` to `V4`). These are **database blueprints** that tell the system how to build tables for Users, Meetings, Transcripts, and Summaries.
* **📂 src/main/java/com/transcription:**
  * **[TranscriptionApplication.java](file:///c:/Users/Lenovo/Desktop/Internship%20Project/backend/src/main/java/com/transcription/TranscriptionApplication.java):** The starting gate. Running this file starts the backend server.
  * **📂 config (Configuration):**
    * **[CorsConfig.java](file:///c:/Users/Lenovo/Desktop/Internship%20Project/backend/src/main/java/com/transcription/config/CorsConfig.java):** The security gatekeeper. Allows the frontend website to communicate safely with the backend.
    * **[WebSocketConfig.java](file:///c:/Users/Lenovo/Desktop/Internship%20Project/backend/src/main/java/com/transcription/config/WebSocketConfig.java):** Real-time communications manager. Sets up a two-way "live hotline" (WebSocket) between the backend and frontend.
  * **📂 controllers (The Waiters/Receivers):**
    These files receive web requests (HTTP) from the outside world and return answers.
    * **[AuthController.java](file:///c:/Users/Lenovo/Desktop/Internship%20Project/backend/src/main/java/com/transcription/controllers/AuthController.java):** Receives sign-up and login requests.
    * **[MeetingController.java](file:///c:/Users/Lenovo/Desktop/Internship%20Project/backend/src/main/java/com/transcription/controllers/MeetingController.java):** Receives commands to create, view, or end meetings.
    * **[TranscriptionIngestController.java](file:///c:/Users/Lenovo/Desktop/Internship%20Project/backend/src/main/java/com/transcription/controllers/TranscriptionIngestController.java):** Receives text snippets from the Python listener and sends them along.
  * **📂 dto (Data Forms):**
    These files define standard forms for sending information back and forth (e.g. `LoginRequest` defines what email and password fields the frontend must fill out).
  * **📂 models (Database Items):**
    Blueprints for what information is stored in the database.
    * **[User.java](file:///c:/Users/Lenovo/Desktop/Internship%20Project/backend/src/main/java/com/transcription/models/User.java):** Blueprint of a user account (ID, email, name).
    * **[Meeting.java](file:///c:/Users/Lenovo/Desktop/Internship%20Project/backend/src/main/java/com/transcription/models/Meeting.java):** Blueprint of a meeting (Title, start time, end time, active/completed status).
    * **[TranscriptLine.java](file:///c:/Users/Lenovo/Desktop/Internship%20Project/backend/src/main/java/com/transcription/models/TranscriptLine.java):** Blueprint for a single spoken sentence (the text, speaker name, and confidence score).
    * **[Summary.java](file:///c:/Users/Lenovo/Desktop/Internship%20Project/backend/src/main/java/com/transcription/models/Summary.java):** Blueprint of the AI summary (key decisions, action items, risks).
    * **[Role.java](file:///c:/Users/Lenovo/Desktop/Internship%20Project/backend/src/main/java/com/transcription/models/Role.java):** Blueprint for user access roles (e.g., standard User, Admin).
  * **📂 repositories (The Librarians):**
    These files run behind the scenes to fetch data from or save data to the database (e.g., `UserRepository` finds a user by email).
  * **📂 services (The Workers):**
    This is where all the actual business calculations and work happen.
    * **[AuthService.java](file:///c:/Users/Lenovo/Desktop/Internship%20Project/backend/src/main/java/com/transcription/services/AuthService.java):** Encrypts/hashes passwords, checks logins, and creates secure session tokens.
    * **[MeetingService.java](file:///c:/Users/Lenovo/Desktop/Internship%20Project/backend/src/main/java/com/transcription/services/MeetingService.java):** Manages starting a meeting, ending a meeting, and triggering the AI summary.
    * **[TranscriptService.java](file:///c:/Users/Lenovo/Desktop/Internship%20Project/backend/src/main/java/com/transcription/services/TranscriptService.java):** Appends new transcribed sentences to a meeting.
    * **[SummaryService.java](file:///c:/Users/Lenovo/Desktop/Internship%20Project/backend/src/main/java/com/transcription/services/SummaryService.java):** Sends the compiled meeting text to a local AI assistant (Ollama) to extract key points. If Ollama is offline, it runs a smart keyword search algorithm to generate a simulated summary instead.
    * **[WebSocketBroadcastService.java](file:///c:/Users/Lenovo/Desktop/Internship%20Project/backend/src/main/java/com/transcription/services/WebSocketBroadcastService.java):** Takes newly arrived text and instantly broadcasts it to the frontend.
  * **📂 websocket:**
    * **[WebSocketMessage.java](file:///c:/Users/Lenovo/Desktop/Internship%20Project/backend/src/main/java/com/transcription/websocket/WebSocketMessage.java):** The structure format of the real-time messages sent over the live websocket connection.

---

## 📂 3. Frontend Service (`/frontend`)
**What it does:** The **"Face"**. Built with Angular, this creates the web interface, text bubbles, and dashboards that users click on.

* **[package.json](file:///c:/Users/Lenovo/Desktop/Internship%20Project/frontend/package.json) / [angular.json](file:///c:/Users/Lenovo/Desktop/Internship%20Project/frontend/angular.json):** Configuration files listing required NPM libraries and defining how the Angular web app compiles.
* **[nginx.conf](file:///c:/Users/Lenovo/Desktop/Internship%20Project/frontend/nginx.conf) / [Dockerfile](file:///c:/Users/Lenovo/Desktop/Internship%20Project/frontend/Dockerfile):** Configurations to package the website into a web server container.
* **📂 src/app/:**
  * **[app.component.ts](file:///c:/Users/Lenovo/Desktop/Internship%20Project/frontend/src/app/app.component.ts) / `.html` / `.css`:** The layout template wrapper of the site (defines the header, background theme, and footer).
  * **[app.routes.ts](file:///c:/Users/Lenovo/Desktop/Internship%20Project/frontend/src/app/app.routes.ts):** The directory map of page links (tells the browser what screen to load when you go to `/login`, `/history`, or `/live`).
  * **📂 guards:**
    * **[auth.guard.ts](file:///c:/Users/Lenovo/Desktop/Internship%20Project/frontend/src/app/guards/auth.guard.ts):** The security check. Blocks unlogged users from seeing historical meetings or live transcriptions.
  * **📂 models:**
    * Defines TypeScript data types that match the database definitions (like what data fields exist in a `Meeting`).
  * **📂 services (Data Connectors):**
    These files send data requests to the backend server.
    * **[auth.service.ts](file:///c:/Users/Lenovo/Desktop/Internship%20Project/frontend/src/app/services/auth.service.ts):** Connects to the backend auth endpoints for logging in.
    * **[meeting.service.ts](file:///c:/Users/Lenovo/Desktop/Internship%20Project/frontend/src/app/services/meeting.service.ts):** Gets meeting logs, starts/ends meetings, and gets summaries.
    * **[websocket.service.ts](file:///c:/Users/Lenovo/Desktop/Internship%20Project/frontend/src/app/services/websocket.service.ts):** Listens to the live websocket channel broadcasted by the backend.
  * **📂 pages (Webpage Screens):**
    Each folder contains `.html` (layout), `.css` (styling/colors), and `.ts` (behavior/buttons) files:
    * **📂 login / 📂 register:** Login and user registration screens.
    * **📂 meeting-history:** A dashboard table listing all your past meetings.
    * **📂 meeting-details:** Shows the transcripts and the structured AI-generated summaries (key decisions, actions, risks) for a completed meeting.
    * **📂 live-transcription:** The active recording screen. It has buttons to record and shows incoming text chunks sliding up in neat dialogue boxes in real-time.
