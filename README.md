# Secure Client-Server Chat Application (ChatLite) 💬🔒
A high-performance, multithreaded chat application built with Java and JavaFX. ChatLite demonstrates advanced network programming concepts, featuring end-to-end encryption, intelligent server-side automation, and seamless UI/UX.

## 🚀 Advanced Engineering & Network Features

* **Robust Network Handling (Watchdog Pattern):** Implemented a custom background thread that sends periodic urgent data pulses (heartbeats) to detect half-open TCP connections (e.g., sudden Wi-Fi drops). Safely closes the client with a "Connection Lost" alert instead of freezing or throwing console exceptions.
* **Graceful Server Shutdown:** Engineered a custom 'KICKED' protocol. When the server stops or an admin kicks a user, it preemptively broadcasts a termination signal. Clients intercept this to display a polite disconnection dialog and safely self-terminate, completely preventing "Zombie" application processes.
* **Smart Chronological Sorting:** Utilizes JavaFX `SortedList` combined with `java.time.LocalDateTime` to automatically force chronological sorting of messages in the UI, ensuring historical accuracy regardless of network delivery delays.
* **Dynamic Relative Timestamps:** Features WhatsApp-style intelligent timestamps. Messages dynamically evaluate their age to display as "Time only" (for today), "Yesterday", or "Full Date & Time" (for older chat history).
* **Stateful UI & Safe Exit:** The application's close request ('X' button) is tightly bound to network teardown methods and custom Dark Mode confirmation dialogs, ensuring clean socket disconnection and immediate removal from the server's active session roster.

## 🛡️ Core Features

* **Advanced Security (AES-128):** All network traffic (messages, commands, credentials) is fully encrypted using Advanced Encryption Standard (AES), ensuring complete protection against packet sniffing and MITM attacks.
* **Smart Server Intelligence:** Includes an integrated ChatBot for automated responses (`/time`, `/date`) and an Auto-Reply system for users with "Busy" or "Away" statuses.
* **Persistent Storage (File I/O):** User credentials and database records are dynamically saved and loaded from a local `users_db.txt` file, ensuring zero data loss upon server restarts.
* **Session & Crash Management:** Robust handling of duplicate logins, preventing system crashes and ensuring stable multithreaded client handling.
* **Premium UI/UX:** Built with JavaFX, featuring a modern dark theme, real-time "Typing..." indicators, auto-emoji conversion, and Windows System Tray notifications for mentions (`@all`, `@user`).
* **Administrator Controls:** Server console allows for user management, live system logging, and exporting chat histories to local text files.

## 🛠️ Technology Stack

* **Language:** Java 21 (Tested on JDK 25)
* **GUI Framework:** JavaFX 21
* **Networking:** Java Sockets (TCP/IP)
* **Cryptography:** `javax.crypto` (AES-128)
* **Build Tool:** Maven

## ⚙️ How to Run (From Source)

1. Clone this repository to your local machine.
2. Open the project in your preferred Java IDE (e.g., IntelliJ IDEA, Eclipse) that supports Java 21 and JavaFX.
3. Ensure Maven dependencies are loaded.
4. **Run the Server:** Locate and run the server's main class file.
5. **Run the Client:** Locate and run the client's main class file.
6. Login using existing credentials (if a database file is present) or create a new user via the Server Console.
