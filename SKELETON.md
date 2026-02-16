# Walking Skeleton Plan:

## 1. Objective

To establish the complete data pipeline from the local embedded web server to the remote cloud infrastructure. This proves that the **Raspberry Pi (Manager)** can talk to its **Local Database**, synchronize with the **Remote Spring Boot API**, and persist data in the **Remote Database**.

*Note: For the Walking Skeleton, we are intentionally excluding the C++ Core (Motor/DSP) to focus purely on the full-stack network integration.*

## 2. The Feature: "The Echo Log"

We will implement a minimal "Guestbook" feature.

1. A user accesses the Tuner's local dashboard on their browser.

2. They type a text message (e.g., "Hello Team 11") and click **Send**.

3. The message is saved locally, synced to the cloud, and the cloud returns a confirmation timestamp.

4. The dashboard displays: *"Message Synced to Cloud at [Timestamp]"*.

## 3. Implementation Steps

### Step 1: Database Initialization (Shared Schema)

* **Action:** Create a simple table `skeleton_logs` in `database/init.sql`.

* **Deploy:** Spin up the `docker-compose.prod.yml` on the Remote VM and `embedded/docker-compose.yml` on the Pi.

* **Verification:** Ensure `skeleton_logs` table exists in both MySQL containers.

### Step 2: Remote Backend (Spring Boot)

* **Location:** `/backend`

* **Action:** Create a basic Controller, Service, and Repository.

* **Endpoint:** `POST /api/skeleton/echo`

  * **Input:** JSON `{ "message": "string", "device_id": "string" }`

  * **Logic:** Save to Remote MySQL using Hibernate.

  * **Return:** JSON `{ "status": "saved", "server_time": "timestamp" }`

### Step 3: Embedded Manager (Python/Flask)

* **Location:** `/embedded/manager`

* **Action A (Local DB):** In `db_manager.py`, write a function to `INSERT` the message into the Local MySQL container.

* **Action B (Sync):** In `sync_service.py`, write a function that takes that local message and sends a `POST` request to the Remote Spring Boot IP address.

### Step 4: Frontend (Local Dashboard)

* **Location:** `/embedded/manager/web`

* **Action:** Create a minimal HTML template (`index.html`) with:

  * One Text Input Box.

  * One "Sync" Button.

  * A generic `<div>` to display the result.

* **Logic:** When the button is clicked, the Flask app handles the Local DB insert $\rightarrow$ Remote API call $\rightarrow$ Returns result to HTML.

## 4. Verification Checklist (Success Criteria)

To consider the Walking Skeleton complete, we must demonstrate the following flow in a single demo:

* [ ] **Frontend Interaction:** User types "Skeleton Test 1" on the Pi-hosted web page.

* [ ] **Local Persistence:** We can query the **Pi's Local MySQL** and see "Skeleton Test 1".

* [ ] **Network Transmission:** The Python script successfully receives a `200 OK` from the Spring Boot API.

* [ ] **Remote Persistence:** We can query the **Remote VM's MySQL** and see "Skeleton Test 1".

* [ ] **Round Trip Feedback:** The User's web page updates to say "Success! Saved to Cloud ID #1".

## 5. Why this proves our Architecture

This specific test validates the most complex part of our system: the **Hybrid Connectivity**. By proving the Pi can write locally *and* push to the remote Docker container via Spring Boot, we validate the "Offline-First" strategy before we complicate things with real audio data or motors.