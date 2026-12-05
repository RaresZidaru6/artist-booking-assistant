# Artist Booking Assistant (Java Prototype)

A lightweight Java utility that parses incoming artist booking inquiries, extracts key event details (event type, city, date hint, budget), calculates a lead priority score, flags missing information, drafts a response, and exports structured data to `booking_leads.json`.

## How It Works
- **Event & Entity Extraction:** Identifies the event type (`FESTIVAL`, `BRAND_SHOWCASE`, `PRIVATE_EVENT`, `CLUB_NIGHT`), city, date hint, and budget/currency from raw inquiry messages.
- **Lead Prioritization:** Scores inquiries from `0` to `100` based on event weight, budget size, and provided details, mapping them to `LOW`, `MEDIUM`, `HIGH`, or `VIP_PRIORITY`.
- **Missing Info & Reply Drafts:** Detects missing fields (`city/venue`, `event date`, `budget`) and generates a tailored follow-up or confirmation reply.
- **JSON Export:** Sorts leads by priority score and writes the results to `booking_leads.json`.

## AI & API Keys Note
This prototype runs **offline using deterministic rules and regular expressions** in Java, with **no external AI calls or API keys** included. It is designed as a clean baseline that can later be extended with an LLM API (loaded via environment variables such as `System.getenv(...)`, never hardcoded or committed to Git).

## Run Locally
```bash
javac Main.java
java Main
