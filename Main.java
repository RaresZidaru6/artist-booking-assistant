import java.io.FileWriter;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Main {

    enum EventType {
        FESTIVAL("Festival / Large Event", 25),
        BRAND_SHOWCASE("Corporate / Brand Event", 20),
        PRIVATE_EVENT("Wedding / Private Party", 15),
        CLUB_NIGHT("Club / Venue Set", 10);

        final String label;
        final int baseWeight;

        EventType(String label, int baseWeight) {
            this.label = label;
            this.baseWeight = baseWeight;
        }
    }

    enum Priority {
        LOW, MEDIUM, HIGH, VIP_PRIORITY
    }

    static class BookingRequest {
        final String id;
        final String sender;
        final String rawMessage;
        final EventType eventType;
        final String city;
        final String dateHint;
        final double numericBudget;
        final String currency;
        final int leadScore;
        final Priority priority;
        final List<String> missingInfo;
        final String suggestedReply;
        final String createdAt;

        BookingRequest(String id, String sender, String rawMessage, EventType eventType,
                       String city, String dateHint, double numericBudget, String currency,
                       int leadScore, Priority priority, List<String> missingInfo,
                       String suggestedReply) {
            this.id = id;
            this.sender = sender;
            this.rawMessage = rawMessage;
            this.eventType = eventType;
            this.city = city;
            this.dateHint = dateHint;
            this.numericBudget = numericBudget;
            this.currency = currency;
            this.leadScore = leadScore;
            this.priority = priority;
            this.missingInfo = missingInfo;
            this.suggestedReply = suggestedReply;
            this.createdAt = Instant.now().toString();
        }

        String formattedBudget() {
            if (numericBudget <= 0) return "Not specified";
            String amountStr = (numericBudget % 1 == 0)
                    ? String.valueOf((long) numericBudget)
                    : String.valueOf(numericBudget);
            return amountStr + (currency.isEmpty() ? "" : " " + currency);
        }

        String toJson() {
            StringBuilder missingJson = new StringBuilder("[");
            for (int i = 0; i < missingInfo.size(); i++) {
                missingJson.append("\"").append(escapeJson(missingInfo.get(i))).append("\"");
                if (i < missingInfo.size() - 1) missingJson.append(", ");
            }
            missingJson.append("]");

            return "{\n" +
                   "  \"id\": \"" + escapeJson(id) + "\",\n" +
                   "  \"sender\": \"" + escapeJson(sender) + "\",\n" +
                   "  \"event_type\": \"" + escapeJson(eventType.label) + "\",\n" +
                   "  \"city\": \"" + escapeJson(city) + "\",\n" +
                   "  \"date_hint\": \"" + escapeJson(dateHint) + "\",\n" +
                   "  \"budget\": \"" + escapeJson(formattedBudget()) + "\",\n" +
                   "  \"lead_score\": " + leadScore + ",\n" +
                   "  \"priority\": \"" + priority.name() + "\",\n" +
                   "  \"missing_info\": " + missingJson + ",\n" +
                   "  \"suggested_reply\": \"" + escapeJson(suggestedReply) + "\",\n" +
                   "  \"created_at\": \"" + createdAt + "\"\n" +
                   "}";
        }

        private static String escapeJson(String s) {
            return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
        }
    }

    static class BookingParserEngine {
        private int seq = 1;

        public BookingRequest analyze(String sender, String message) {
            String lower = message.toLowerCase(Locale.ROOT);
            EventType type = detectEventType(lower);
            String city = detectCity(lower);
            String dateHint = detectDateHint(message);

            double budgetVal = 0;
            String currency = "";
            Matcher m = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*(eur|€|usd|\\$|ron|lei)", Pattern.CASE_INSENSITIVE)
                    .matcher(message);
            if (m.find()) {
                budgetVal = Double.parseDouble(m.group(1).replace(",", "."));
                currency = m.group(2).equals("€") ? "EUR" : (m.group(2).equals("$") ? "USD" : m.group(2).toUpperCase(Locale.ROOT));
            }

            int score = 20 + type.baseWeight;
            if (!"Not specified".equals(city)) score += 10;
            if (!"Not specified".equals(dateHint)) score += 10;

            if (budgetVal >= 5000) {
                score += 35;
            } else if (budgetVal >= 2000) {
                score += 25;
            } else if (budgetVal > 0) {
                score += 10;
            }

            score = Math.min(100, Math.max(0, score));
            Priority priority = mapPriority(score);

            List<String> missing = new ArrayList<>();
            if ("Not specified".equals(city)) missing.add("city/venue");
            if ("Not specified".equals(dateHint)) missing.add("event date");
            if (budgetVal <= 0) missing.add("budget");

            String reply = buildReply(type, city, dateHint, budgetVal, missing);
            String id = String.format("BKG-%03d", seq++);

            return new BookingRequest(id, sender, message, type, city, dateHint,
                    budgetVal, currency, score, priority, missing, reply);
        }

        private EventType detectEventType(String lower) {
            if (containsAny(lower, "festival", "lineup", "stage", "headliner")) {
                return EventType.FESTIVAL;
            }
            if (containsAny(lower, "brand", "corporate", "launch", "company", "sponsor")) {
                return EventType.BRAND_SHOWCASE;
            }
            if (containsAny(lower, "wedding", "nunta", "private", "birthday", "anniversary")) {
                return EventType.PRIVATE_EVENT;
            }
            return EventType.CLUB_NIGHT;
        }

        private String detectCity(String lower) {
            String[] cities = {"bucharest", "bucuresti", "cluj", "timisoara", "iasi", "brasov", "constanta", "craiova", "madrid", "berlin", "london"};
            for (String c : cities) {
                if (lower.contains(c)) {
                    return c.substring(0, 1).toUpperCase(Locale.ROOT) + c.substring(1);
                }
            }
            return "Not specified";
        }

        private String detectDateHint(String message) {
            Matcher dateMatcher = Pattern.compile(
                    "\\b(\\d{1,2}[./-]\\d{1,2}(?:[./-]\\d{2,4})?|(?:january|february|march|april|may|june|july|august|september|october|november|december)\\s+\\d{1,2}(?:st|nd|rd|th)?(?:,?\\s*\\d{4})?|summer\\s+202[67]|next\\s+month|this\\s+weekend)\\b",
                    Pattern.CASE_INSENSITIVE
            ).matcher(message);
            if (dateMatcher.find()) {
                return dateMatcher.group(1);
            }
            return "Not specified";
        }

        private Priority mapPriority(int score) {
            if (score >= 80) return Priority.VIP_PRIORITY;
            if (score >= 60) return Priority.HIGH;
            if (score >= 40) return Priority.MEDIUM;
            return Priority.LOW;
        }

        private String buildReply(EventType type, String city, String dateHint, double budgetVal, List<String> missing) {
            StringBuilder sb = new StringBuilder("Thanks for reaching out about your ");
            sb.append(type.label.toLowerCase(Locale.ROOT));
            if (!"Not specified".equals(city)) {
                sb.append(" in ").append(city);
            }
            if (!"Not specified".equals(dateHint)) {
                sb.append(" for ").append(dateHint);
            }
            if (budgetVal > 0) {
                sb.append(" (noted budget: ").append((budgetVal % 1 == 0) ? (long) budgetVal : budgetVal).append(")");
            }
            sb.append(".");

            if (!missing.isEmpty()) {
                sb.append(" To lock in availability and send a tailored quote, could you confirm: ")
                  .append(String.join(", ", missing))
                  .append("?");
            } else {
                sb.append(" We have all key details and will get back to you shortly with availability and terms.");
            }
            return sb.toString();
        }

        private boolean containsAny(String text, String... keys) {
            for (String k : keys) {
                if (text.contains(k)) return true;
            }
            return false;
        }
    }

    public static void exportJson(List<BookingRequest> list, String filename) {
        StringBuilder sb = new StringBuilder("[\n");
        for (int i = 0; i < list.size(); i++) {
            sb.append(list.get(i).toJson());
            if (i < list.size() - 1) sb.append(",");
            sb.append("\n");
        }
        sb.append("]\n");

        try (FileWriter fw = new FileWriter(filename)) {
            fw.write(sb.toString());
            System.out.println("Saved JSON export to: " + filename);
        } catch (IOException e) {
            System.err.println("Error writing JSON: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        BookingParserEngine engine = new BookingParserEngine();
        List<BookingRequest> requests = new ArrayList<>();

        requests.add(engine.analyze("@festival_ops",
                "Hi! Looking to book a live act for a festival in Bucharest on July 18, 2027. Budget is 6500 EUR."));
        requests.add(engine.analyze("@club_night_ro",
                "Hey, do you have availability for a club set this weekend?"));
        requests.add(engine.analyze("@brand_events",
                "Hello, we need a 45-minute set for a brand launch in Cluj next month, around 2500 USD."));
        requests.add(engine.analyze("@private_host",
                "Hi there! Planning a private party in Brasov on 15.08.2027 with a 1800 EUR budget."));

        requests.sort(Comparator.comparingInt((BookingRequest r) -> r.leadScore).reversed());

        System.out.println("=== ARTIST BOOKING ASSISTANT — PRIORITIZED LEADS ===");
        for (BookingRequest r : requests) {
            System.out.printf("[%s] Score: %d (%s) | %s | City: %s | Date: %s | Budget: %s%n",
                    r.id, r.leadScore, r.priority, r.eventType.label, r.city, r.dateHint, r.formattedBudget());
            System.out.println("   Missing : " + (r.missingInfo.isEmpty() ? "None" : String.join(", ", r.missingInfo)));
            System.out.println("   Reply   : " + r.suggestedReply);
        }

        exportJson(requests, "booking_leads.json");
    }
}