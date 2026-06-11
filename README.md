# Real-Time Meeting Transcription & AI Summary Platform

A premium, modern web application for real-time speech transcription, live dialogue display, and AI-powered post-meeting intelligence (summaries, action items, risks, and next steps).

---

## 📐 Architecture & How It Works

The platform consists of three core microservices working in harmony:

```
+----------------------------------------------------------------------------+
|                                HOST MACHINE                                |
|                                                                            |
|   +--------------------------+               +-------------------------+   |
|   |  Python Speech Service   |               |     Ollama Service      |   |
|   |  (Captures Desktop Mic)  |               |  (Local AI Summarizer)  |   |
|   +------------+-------------+               +------------+------------+   |
|                |                                          ^                |
|         Audio  | HTTP POST                                | REST API       |
|        Capture | (Transcription Chunks)                   | (JSON prompt)  |
|                v                                          v                |
|   +-------------------------------------------------------+------------+   |
|   |                   Spring Boot Backend (Port 8080)                  |   |
|   |  - Manages meetings, transcripts, and summaries in PostgreSQL/H2    |   |
|   |  - Acts as WebSocket Server to broadcast incoming text             |   |
|   +------------+-------------------------------------------------------+   |
|                |                                                           |
|                | WebSockets (STOMP)                                        |
|                | (Live broadcast)                                          |
|                v                                                           |
|   +--------------------------------------------------------------------+   |
|   |                     Angular Frontend (Port 4200)                   |   |
|   |  - Displays live dialogue bubbles dynamically                      |   |
|   |  - Features dark/light mode toggle with futuristic cyberpunk theme |   |
|   +--------------------------------------------------------------------+   |
+----------------------------------------------------------------------------+
```

### The Live Transcription Pipeline
1. **Audio Capture & Recognition**: The **Python speech service** runs natively on the host machine to access the physical microphone. It captures audio chunks and transcribes them in real-time using `faster-whisper`.
2. **Data Ingestion**: The Python service packages the transcribed text (with confidence score, timestamp, speaker, and language) and sends an HTTP POST request to the Spring Boot backend (`/api/ingest/transcript`).
3. **Database & Broadcast**: The Spring Boot backend persists the transcript chunk to the database and immediately broadcasts it to the active WebSocket channel.
4. **Reactive Frontend Display**: The Angular frontend subscribes to the meeting's WebSocket topic. The moment a chunk is broadcasted, it renders in real-time as a styled dialogue bubble.
5. **AI Summarization**: When the user ends the meeting, Spring Boot pings the local **Ollama** service (pulling the `llama3` model) to analyze the complete transcript and generate a structured JSON summary (including action items, decisions, and risks). If Ollama is offline, a smart keyword-based fallback system generates a simulated summary for continuous testing.

---

## 🛠️ Quick Start — Native Local Development

This is the recommended setup for active development. It uses an **in-memory H2 database** (no PostgreSQL install required) and allows direct debugging of all services.

### 1. Prerequisites
Ensure you have the following installed on your host machine:
*   [Java 17 JDK](https://adoptium.net/temurin/releases/?version=17)
*   [Node.js (v18 or v20)](https://nodejs.org/) & npm
*   [Python 3.10+](https://www.python.org/)
*   A working microphone connected to your PC
*   *(Optional)* [Ollama](https://ollama.com/) for local AI summary generation

---

### 2. Startup Steps

#### Step A: Run the Spring Boot Backend
1. Open a terminal and navigate to the `backend` directory:
   ```powershell
   cd backend
   ```
2. Run the Spring Boot application using the Maven wrapper:
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```
   *(On macOS/Linux, run `./mvnw spring-boot:run`)*
3. The server will start on **`http://localhost:8080`**.
4. You can access the in-memory H2 Database Console at **`http://localhost:8080/h2-console`** (JDBC URL: `jdbc:h2:mem:transcriptiondb`, username: `sa`, password: `password`).

#### Step B: Run the Angular Frontend
1. Open a new terminal and navigate to the `frontend` directory:
   ```powershell
   cd frontend
   ```
2. Install the node packages:
   ```powershell
   npm install
   ```
3. Start the Angular development server:
   ```powershell
   npm run dev
   ```
4. Open your browser to **`http://localhost:4200`** to view the application.

#### Step C: Run the Python Speech Service (Microphone Capture)
> [!IMPORTANT]
> Because Windows Docker containers cannot easily access host microphone hardware, the Python speech service **must be run natively** on your host system.

1. Open a new terminal and navigate to the `python-service` directory:
   ```powershell
   cd python-service
   ```
2. Create and activate a Python virtual environment:
   ```powershell
   python -m venv venv
   .\venv\Scripts\Activate.ps1
   ```
   *(On macOS/Linux, run `source venv/bin/activate`)*
3. Install the required Python dependencies:
   ```powershell
   pip install -r requirements.txt
   ```
4. Verify your microphone is detected:
   ```powershell
   python -c "import sounddevice; print(sounddevice.query_devices())"
   ```
5. Start the speech capturing script:
   ```powershell
   python main.py
   ```
   *(On the first launch, it will download the Faster-Whisper base model weights, which is ~150MB).*

#### Step D: Run Ollama (Optional — Fallback Simulator Active)
1. Install [Ollama](https://ollama.com/) and run the service.
2. In your terminal, pull the Llama 3 model:
   ```powershell
   ollama pull llama3
   ```
3. If Ollama is running, the backend will use it to generate summaries. If Ollama is not running, the backend will automatically use its **smart keyword-based fallback system** to simulate summaries based on topics spoken during the meeting (so you can test without running Ollama).

---

## 🐳 Running with Docker Compose

To spin up the entire multi-service stack with a persistent **PostgreSQL** database:

1. Make sure Docker Desktop is running.
2. Open a terminal in the project root directory and run:
   ```powershell
   docker-compose up -d --build
   ```
3. This spins up three services:
   *   **PostgreSQL Database** on port `5432`
   *   **Spring Boot Backend** on port `8080` (running migrations V1 to V4 automatically via Flyway)
   *   **Angular Frontend** on port `80` (served via Nginx, which proxies `/api` and `/ws` to the backend)
4. Open **`http://localhost`** in your browser.
5. **Note**: You must still run the **Python Speech Service** natively on your host machine to feed audio transcriptions to the backend. It will communicate with the Docker containers through port `8080`.

To stop the containers and preserve database volumes:
```powershell
docker-compose down
```
To stop the containers and wipe the database:
```powershell
docker-compose down -v
```

---

## 🎙️ Testing the Recording Pipeline

Now that everything is running, follow this sequence to test transcription:

1. Open the website (**`http://localhost:4200`** or **`http://localhost`** if Docker is used) and log in or register.
2. Navigate to **Live Transcription** from the dashboard.
3. Click the **Start Recording** button.
   *   *This opens the WebSocket connection to the backend and changes the status indicator to "Connecting" -> "Live".*
4. In your terminal running the Python service (`python main.py`), you should see logs showing that it has connected to the backend.
5. **Start talking into your microphone**.
6. Every 3 seconds, the Python service will output a transcribed chunk in the console and send it to the backend.
7. You will see dialogue bubbles immediately sliding up on the website in real-time!
8. Click **Stop Recording** to pause the feed and hold the current transcript.
9. Click **End Session** to finalize the meeting.
   *   *This will compile the transcript and call Ollama (or fallback) to generate your summary.*
   *   *You will be redirected to the Meeting Details page, displaying the structured AI summary, decisions, action items, risks, and next steps.*

---

## 🎨 Futuristic Cyberpunk Theme

The application features a fully responsive, state-of-the-art **cyberpunk/sci-fi glassmorphism design** with:
*   Harmonious electric cyan (`#06B6D4`) and neon violet (`#8B5CF6`) gradients.
*   Glassmorphic frost panels (`backdrop-filter`) with glowing border highlights.
*   **Theme Toggle**: Easily switch between **Dark Mode** (default) and **Light Mode** using the sun/moon icon in the navigation header.
*   Persistent theme settings stored in the browser's `localStorage`.
#   F a s s e h  
 